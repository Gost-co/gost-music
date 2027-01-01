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

    @Synchronized
    fun start(): LanSyncState {
        if (_state.value.isRunning) return _state.value
        val code = String.format(Locale.US, "%04d", Random.nextInt(1000, 9999))
        val socket = try {
            ServerSocket(0).apply { reuseAddress = true }
        } catch (t: Throwable) {
            _state.value = _state.value.copy(error = t.message ?: "Could not open a local port")
            return _state.value
        }
        serverSocket = socket
        val port = socket.localPort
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
                clients.add(client)
                _state.update { it.copy(clients = clients.size, lastEvent = "Client connected") }
                launch(Dispatchers.IO) { handleClient(client, code) }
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
        synchronized(clients) {
            clients.forEach { runCatching { it.close() } }
            clients.clear()
        }
        _state.value = LanSyncState(isRunning = false, port = DEFAULT_PORT)
    }

    /** Pushes the current playback snapshot to every paired client. */
    fun broadcast() {
        if (!_state.value.isRunning) return
        val payload = runCatching { stateSnapshotProvider() }.getOrElse { "{}" }
        val line = "{\"ok\":true,\"type\":\"state\",\"data\":$payload}\n"
        synchronized(clients) {
            clients.removeAll { socket ->
                val ok = runCatching {
                    socket.getOutputStream().write(line.toByteArray())
                    socket.getOutputStream().flush()
                }.isSuccess
                !ok
            }
            _state.update { it.copy(clients = clients.size) }
        }
    }

    override fun close() = stop()

    private fun handleClient(client: Socket, code: String) {
        val reader = runCatching { BufferedReader(InputStreamReader(client.getInputStream())) }.getOrNull()
        if (reader == null) {
            runCatching { client.close() }
            return
        }
        var paired = false
        runCatching { client.getOutputStream().write("{\"ok\":true,\"type\":\"hello\",\"data\":{\"app\":\"gost-music\",\"protocol\":1}}\n".toByteArray()) }
        while (scope.isActive) {
            val line = runCatching { reader.readLine() }.getOrNull() ?: break
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val reply: String = when {
                trimmed.startsWith("PAIR", ignoreCase = true) -> {
                    val supplied = trimmed.substringAfter(' ', "").trim()
                    paired = supplied == code
                    if (paired) {
                        "{\"ok\":true,\"type\":\"paired\"}\n"
                    } else {
                        "{\"ok\":false,\"type\":\"error\",\"message\":\"bad pairing code\"}\n"
                    }
                }
                !paired ->
                    "{\"ok\":false,\"type\":\"error\",\"message\":\"pair first\"}\n"
                trimmed.equals("STATE", ignoreCase = true) ->
                    "{\"ok\":true,\"type\":\"state\",\"data\":${runCatching { stateSnapshotProvider() }.getOrElse { "{}" }}}\n"
                else -> {
                    val command = parseCommand(trimmed)
                    commandHandler(command)
                    _state.update { it.copy(lastEvent = describe(command)) }
                    "{\"ok\":true,\"type\":\"ack\",\"command\":\"${trimmed.take(24).replace("\"", "")}\"}\n"
                }
            }
            val wrote = runCatching {
                client.getOutputStream().write(reply.toByteArray())
                client.getOutputStream().flush()
            }.isSuccess
            if (!wrote) break
        }
        runCatching { client.close() }
        synchronized(clients) {
            clients.remove(client)
            _state.update { it.copy(clients = clients.size) }
        }
    }

    private fun parseCommand(raw: String): SyncCommand = when {
        raw.equals("PLAY", ignoreCase = true) -> SyncCommand.Play
        raw.equals("PAUSE", ignoreCase = true) -> SyncCommand.Pause
        raw.equals("TOGGLE", ignoreCase = true) -> SyncCommand.Toggle
        raw.equals("NEXT", ignoreCase = true) -> SyncCommand.Next
        raw.equals("PREV", ignoreCase = true) || raw.equals("PREVIOUS", ignoreCase = true) -> SyncCommand.Previous
        raw.equals("SHUFFLE", ignoreCase = true) -> SyncCommand.Shuffle
        raw.equals("REPEAT", ignoreCase = true) -> SyncCommand.Repeat
        raw.startsWith("SEEK", ignoreCase = true) -> {
            val value = raw.substringAfter(' ', "").trim().toLongOrNull()
            if (value == null) SyncCommand.Unknown else SyncCommand.Seek(value.coerceAtLeast(0L))
        }
        else -> SyncCommand.Unknown
    }

    private fun describe(command: SyncCommand): String = when (command) {
        SyncCommand.Play -> "Remote play"
        SyncCommand.Pause -> "Remote pause"
        SyncCommand.Toggle -> "Remote play/pause"
        SyncCommand.Next -> "Remote next"
        SyncCommand.Previous -> "Remote previous"
        SyncCommand.Shuffle -> "Remote shuffle"
        SyncCommand.Repeat -> "Remote repeat"
        is SyncCommand.Seek -> "Remote seek"
        SyncCommand.Unknown -> "Ignored remote command"
    }

    companion object {
        const val DEFAULT_PORT = 48700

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
