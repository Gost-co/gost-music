package com.example.sync

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.Collections
import java.util.Locale

/**
 * Playback commands understood by the local sync server.
 */
sealed class SyncCommand {
    data object Play : SyncCommand()
    data object Pause : SyncCommand()
    data object Toggle : SyncCommand()
    data object Next : SyncCommand()
    data object Previous : SyncCommand()
    data object Shuffle : SyncCommand()
    data object Repeat : SyncCommand()
    data class Seek(val positionMs: Long) : SyncCommand()
    data object Unknown : SyncCommand()
}

@Immutable
data class LanSyncState(
    val isRunning: Boolean = false,
    val port: Int = LanSyncController.DEFAULT_PORT,
    val addresses: List<String> = emptyList(),
    val pairCode: String = "",
    val clients: Int = 0,
    val lastEvent: String = "",
    val error: String? = null,
) {
    /** Raw TCP host:port for the newline-delimited JSON protocol (not an HTTP URL). */
    val endpoint: String
        get() = addresses.firstOrNull()?.let { "$it:$port" } ?: ""
}

/**
 * Zero-cloud "Listen together" / "Connect to PC" sync.
 *
 * The phone becomes a tiny LAN server (no API keys, no accounts, no internet): a desktop client on
 * the same Wi-Fi can read the current playback state and drive the player. The wire protocol is
 * newline-delimited JSON over a **raw TCP socket** — deliberately not HTTP, so a browser page needs
 * a local bridge to talk to it. It stays plain enough that a PC companion — including BitChord-style
 * remote clients such as https://github.com/Bntagaaa/BitChord-Android-Connect — can be pointed at it
 * without a bespoke SDK:
 *
 * ```
 * (server greets)       {"ok":true,"type":"hello","data":{"app":"gost-music","protocol":1}}
 * PAIR <code>           {"ok":true,"type":"paired"}
 * STATE                 {"ok":true,"type":"state","data":{...}}    (paired only)
 * PLAY | PAUSE | TOGGLE | NEXT | PREV | SHUFFLE | REPEAT | SEEK <ms> (paired only)
 * ```
 *
 * Anything else answers `{"ok":false,"type":"error","message":"pair first"}` before pairing or
 * `"unknown command"` after it, and `{"ok":true,"type":"ack",...}` on an accepted command. The
 * server also pushes the same `type":"state"` frame to every *paired* client about every 1.5 s.
 *
 * Security posture: binds only to this device's private IPv4 address, accepts at most
 * eight peers, rejects commands and state broadcasts until the client sends the
 * per-session 4-digit pairing code (which is never sent *to* a client), rotates the code after
 * sustained guessing, never writes to disk, and is off by default.
 */
class LanSyncController(
    private val scope: CoroutineScope,
    /**
     * Addresses to bind/advertise. Defaults to this device's private IPv4 addresses so the
     * server is never reachable from outside the LAN; injectable so the pairing rules can be
     * exercised on loopback in JVM tests.
     */
    private val bindAddresses: () -> List<String> = { localAddresses() },
) : Closeable {

    private val _state = MutableStateFlow(LanSyncState())
    val state: StateFlow<LanSyncState> = _state.asStateFlow()

    /** Supplies the JSON snapshot pushed to clients (set by the ViewModel). */
    var stateSnapshotProvider: () -> String = { "{}" }

    /** Receives validated remote commands (set by the ViewModel). */
    var commandHandler: (SyncCommand) -> Unit = {}

    private var serverJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private val clients: MutableList<Socket> = Collections.synchronizedList(mutableListOf())
    private val pairedClients: MutableSet<Socket> = Collections.synchronizedSet(mutableSetOf())
    private val secureRandom = SecureRandom()

    /** Current per-session pairing code, rotated if too many wrong guesses arrive. */
    @Volatile
    private var pairCode: String = ""

    /** Failed `PAIR` attempts across all connections in this session. */
    private val failedPairAttempts = java.util.concurrent.atomic.AtomicInteger(0)

    @Synchronized
    fun start(): LanSyncState {
        if (_state.value.isRunning) return _state.value
        val addresses = bindAddresses()
        if (addresses.isEmpty()) {
            _state.value = _state.value.copy(error = "No Wi-Fi / LAN address found — connect to a network first")
            return _state.value
        }
        val code = newPairCode()
        // Bind is explicit rather than using the ServerSocket(port, backlog, addr) constructor:
        // SO_REUSEADDR only takes effect if it is set *before* bind(), and the convenience
        // constructor binds immediately. The port is still ephemeral (0) - the pairing code, not a
        // fixed port, is what identifies a session.
        val socket = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(InetAddress.getByName(addresses.first()), 0), BACKLOG)
            }
        } catch (t: Throwable) {
            _state.value = _state.value.copy(error = t.message ?: "Could not open a local port")
            return _state.value
        }
        serverSocket = socket
        val port = socket.localPort
        pairCode = code
        failedPairAttempts.set(0)
        pairedClients.clear()
        _state.value = LanSyncState(
            isRunning = true,
            port = port,
            addresses = addresses,
            pairCode = code,
            clients = 0,
            lastEvent = "Waiting for a client on your Wi-Fi",
        )
        serverJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val client = try {
                    socket.accept()
                } catch (t: Throwable) {
                    break
                }
                // Bound the fan-out: every client costs a read thread, and each broadcast writes
                // to every socket, so an unbounded number of peers can stall the real listeners.
                if (clients.size >= MAX_CLIENTS) {
                    writeLine(client, "{\"ok\":false,\"type\":\"error\",\"message\":\"server full\"}\n")
                    runCatching { client.close() }
                    continue
                }
                // A client that opens a socket and then goes silent must not hold a thread forever.
                runCatching { client.soTimeout = CLIENT_IDLE_TIMEOUT_MS }
                runCatching { client.tcpNoDelay = true }
                clients.add(client)
                _state.update { it.copy(clients = clients.size, lastEvent = "Client connected") }
                launch(Dispatchers.IO) { handleClient(client) }
            }
        }
        return _state.value
    }

    @Synchronized
    fun stop() {
        serverJob?.cancel()
        serverJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        pairCode = ""
        failedPairAttempts.set(0)
        synchronized(clients) {
            clients.forEach { runCatching { it.close() } }
            clients.clear()
        }
        pairedClients.clear()
        _state.value = LanSyncState(isRunning = false, port = DEFAULT_PORT)
    }

    /**
     * Pushes the current playback snapshot to paired clients only. Blocking: call off the main
     * thread. The client list is only held while copying, never while writing — a peer that stops
     * reading must not be able to stall [stop] (which runs on the main thread) behind a socket write.
     */
    fun broadcast() {
        if (!_state.value.isRunning) return
        val targets = synchronized(pairedClients) { pairedClients.toList() }
        if (targets.isEmpty()) return
        val payload = runCatching { stateSnapshotProvider() }.getOrElse { "{}" }
        val line = "{\"ok\":true,\"type\":\"state\",\"data\":$payload}\n"
        val dead = targets.filterNot { writeLine(it, line) }
        if (dead.isEmpty()) return
        dead.forEach { runCatching { it.close() } }
        synchronized(clients) {
            clients.removeAll(dead.toSet())
            _state.update { it.copy(clients = clients.size) }
        }
        synchronized(pairedClients) { pairedClients.removeAll(dead.toSet()) }
    }

    override fun close() = stop()

    private fun newPairCode(): String =
        String.format(Locale.US, "%04d", secureRandom.nextInt(9000) + 1000)

    /**
     * Writes a single protocol frame. The socket monitor guards the write because a background
     * broadcast and a request/response reply can otherwise interleave and corrupt the JSON.
     *
     * A peer that stops reading can block here; that is why no session lock is held while writing
     * (see [broadcast]) — `stop()` closes the sockets from the main thread and unblocks it.
     */
    private fun writeLine(socket: Socket, line: String): Boolean = runCatching {
        synchronized(socket) {
            val out = socket.getOutputStream()
            out.write(line.toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }.isSuccess

    /** Generates a fresh code after sustained guessing so a brute-force attempt has to restart. */
    private fun rotatePairCode() {
        val fresh = newPairCode()
        pairCode = fresh
        failedPairAttempts.set(0)
        _state.update {
            it.copy(
                pairCode = fresh,
                lastEvent = "Too many wrong codes — a new pairing code was generated",
            )
        }
    }

    private fun handleClient(client: Socket) {
        val reader = runCatching { BufferedReader(InputStreamReader(client.getInputStream())) }.getOrNull()
        if (reader == null) {
            runCatching { client.close() }
            return
        }
        var paired = false
        var failedHere = 0
        writeLine(client, "{\"ok\":true,\"type\":\"hello\",\"data\":{\"app\":\"gost-music\",\"protocol\":1}}\n")
        while (scope.isActive) {
            val line = runCatching { reader.readLine() }.getOrNull() ?: break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val reply: String = when {
                trimmed.startsWith("PAIR", ignoreCase = true) -> {
                    val supplied = SyncProtocol.pairingCodeFrom(trimmed)
                    if (supplied != null && SyncProtocol.pairingMatches(supplied, pairCode)) {
                        paired = true
                        pairedClients.add(client)
                        failedHere = 0
                        "{\"ok\":true,\"type\":\"paired\"}\n"
                    } else {
                        failedHere++
                        if (failedPairAttempts.incrementAndGet() >= MAX_TOTAL_PAIR_FAILURES) {
                            rotatePairCode()
                        }
                        "{\"ok\":false,\"type\":\"error\",\"message\":\"bad pairing code\"}\n"
                    }
                }
                !paired ->
                    "{\"ok\":false,\"type\":\"error\",\"message\":\"pair first\"}\n"
                trimmed.equals("STATE", ignoreCase = true) ->
                    "{\"ok\":true,\"type\":\"state\",\"data\":${runCatching { stateSnapshotProvider() }.getOrElse { "{}" }}}\n"
                else -> {
                    val command = parseCommand(trimmed)
                    if (command == SyncCommand.Unknown) {
                        "{\"ok\":false,\"type\":\"error\",\"message\":\"unknown command\"}\n"
                    } else {
                        // The handler drives the player, so it is dispatched to the caller's main scope.
                        scope.launch { commandHandler(command) }
                        _state.update { it.copy(lastEvent = describe(command)) }
                        "{\"ok\":true,\"type\":\"ack\",\"command\":\"${trimmed.take(24).replace("\"", "")}\"}\n"
                    }
                }
            }
            if (!writeLine(client, reply)) break
            // Stop accepting guesses from this connection once it is clearly brute-forcing.
            if (!paired && failedHere >= MAX_PAIR_ATTEMPTS_PER_CLIENT) break
        }
        runCatching { client.close() }
        synchronized(clients) {
            clients.remove(client)
            pairedClients.remove(client)
            _state.update { it.copy(clients = clients.size) }
        }
    }

    private fun parseCommand(raw: String): SyncCommand = SyncProtocol.parse(raw)

    private fun describe(command: SyncCommand): String = SyncProtocol.describe(command)

    companion object {
        const val DEFAULT_PORT = 48700

        /** Idle client sockets are dropped after this long instead of leaking a thread. */
        private const val CLIENT_IDLE_TIMEOUT_MS = 120_000

        /** Maximum simultaneous LAN clients (each costs a read thread + a broadcast write). */
        private const val MAX_CLIENTS = 8

        /** Accepted-connection queue depth while the accept loop is busy handling a client. */
        private const val BACKLOG = 16

        /** Wrong pairing codes tolerated on one connection before it is dropped. */
        private const val MAX_PAIR_ATTEMPTS_PER_CLIENT = 5

        /** Wrong pairing codes tolerated across the session before the code is rotated. */
        private const val MAX_TOTAL_PAIR_FAILURES = 20

        /** Private IPv4 addresses other devices on the same network can reach. */
        fun localAddresses(): List<String> {
            val found = mutableListOf<String>()
            runCatching {
                NetworkInterface.getNetworkInterfaces().toList().forEach { iface ->
                    if (!iface.isUp || iface.isLoopback) return@forEach
                    iface.inetAddresses.toList().forEach { address ->
                        if (address is Inet4Address && address.isSiteLocalAddress) {
                            address.hostAddress?.let { found.add(it) }
                        }
                    }
                }
            }
            return found.distinct()
        }
    }
}
