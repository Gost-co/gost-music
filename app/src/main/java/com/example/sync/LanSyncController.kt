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
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.Locale
import kotlin.random.Random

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
    val endpoint: String
        get() = addresses.firstOrNull()?.let { "http://$it:$port" } ?: ""
}

/**
 * Zero-cloud "Listen together" / "Connect to PC" sync.
 *
 * The phone becomes a tiny LAN server (no API keys, no accounts, no internet): any desktop
 * or web client on the same Wi-Fi can read the current playback state and drive the player.
 * The wire protocol is intentionally plain so a PC companion — including BitChord-style
 * remote clients such as https://github.com/Bntagaaa/BitChord-Android-Connect — can be
 * pointed at it without a bespoke SDK:
 *
 * ```
 * PAIR <code>          -> {"ok":true,"type":"paired"}
 * STATE                -> {"ok":true,"type":"state","data":{...}}   (requires pairing)
 * PLAY | PAUSE | TOGGLE| NEXT | PREV | SHUFFLE | REPEAT | SEEK <ms> (requires pairing)
 * ```
 *
 * Security posture: advertises only this device's private IPv4 addresses, rejects commands
 * until the client sends the per-session 4-digit pairing code, never writes to disk, and the
 * server is off by default.
 */
class LanSyncController(private val scope: CoroutineScope) : Closeable {

    private val _state = MutableStateFlow(LanSyncState())
    val state: StateFlow<LanSyncState> = _state.asStateFlow()

    /** Supplies the JSON snapshot pushed to clients (set by the ViewModel). */
    var stateSnapshotProvider: () -> String = { "{}" }

    /** Receives validated remote commands (set by the ViewModel). */
    var commandHandler: (SyncCommand) -> Unit = {}

    private var serverJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private val clients: MutableList<Socket> = Collections.synchronizedList(mutableListOf())

    /** Current per-session pairing code, rotated if too many wrong guesses arrive. */
    @Volatile
    private var pairCode: String = ""

    /** Failed `PAIR` attempts across all connections in this session. */
    private val failedPairAttempts = java.util.concurrent.atomic.AtomicInteger(0)

    @Synchronized
    fun start(): LanSyncState {
        if (_state.value.isRunning) return _state.value
        val code = newPairCode()
        val socket = try {
            ServerSocket(0).apply { reuseAddress = true }
        } catch (t: Throwable) {
            _state.value = _state.value.copy(error = t.message ?: "Could not open a local port")
            return _state.value
        }
        serverSocket = socket
        val port = socket.localPort
        pairCode = code
        failedPairAttempts.set(0)
        _state.value = LanSyncState(
            isRunning = true,
            port = port,
            addresses = localAddresses(),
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
        _state.value = LanSyncState(isRunning = false, port = DEFAULT_PORT)
    }

    /** Pushes the current playback snapshot to every paired client. Blocking: call off the main thread. */
    fun broadcast() {
        if (!_state.value.isRunning) return
        // Nothing connected: skip building the snapshot JSON entirely.
        if (clients.isEmpty()) return
        val payload = runCatching { stateSnapshotProvider() }.getOrElse { "{}" }
        val line = "{\"ok\":true,\"type\":\"state\",\"data\":$payload}\n"
        synchronized(clients) {
            clients.removeAll { socket -> !writeLine(socket, line) }
            _state.update { it.copy(clients = clients.size) }
        }
    }

    override fun close() = stop()

    private fun newPairCode(): String =
        String.format(Locale.US, "%04d", Random.nextInt(1000, 10000))

    /**
     * Writes a single protocol frame. The socket monitor guards the write because a background
     * broadcast and a request/response reply can otherwise interleave and corrupt the JSON.
     */
    private fun writeLine(socket: Socket, line: String): Boolean = runCatching {
        synchronized(socket) {
            val out = socket.getOutputStream()
            out.write(line.toByteArray())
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
                    val supplied = trimmed.substringAfter(' ', "").trim()
                    if (SyncProtocol.pairingMatches(supplied, pairCode)) {
                        paired = true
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
                    // The handler drives the player, so it is dispatched to the caller's main scope.
                    scope.launch { commandHandler(command) }
                    _state.update { it.copy(lastEvent = describe(command)) }
                    "{\"ok\":true,\"type\":\"ack\",\"command\":\"${trimmed.take(24).replace("\"", "")}\"}\n"
                }
            }
            if (!writeLine(client, reply)) break
            // Stop accepting guesses from this connection once it is clearly brute-forcing.
            if (!paired && failedHere >= MAX_PAIR_ATTEMPTS_PER_CLIENT) break
        }
        runCatching { client.close() }
        synchronized(clients) {
            clients.remove(client)
            _state.update { it.copy(clients = clients.size) }
        }
    }

    private fun parseCommand(raw: String): SyncCommand = SyncProtocol.parse(raw)

    private fun describe(command: SyncCommand): String = SyncProtocol.describe(command)

    companion object {
        const val DEFAULT_PORT = 48700

        /** Idle client sockets are dropped after this long instead of leaking a thread. */
        private const val CLIENT_IDLE_TIMEOUT_MS = 120_000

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
