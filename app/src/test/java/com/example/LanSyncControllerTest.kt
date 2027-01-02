package com.example

import com.example.sync.LanSyncController
import com.example.sync.SyncCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * JVM regression tests for the LAN sync server's pairing rules, driven over a real socket.
 *
 * These lock in the invariants documented in SECURITY.md that the protocol tests cannot cover:
 * unpaired peers get neither state nor commands, the pairing code never travels *to* a client, and
 * stopping the server actually releases the socket. The controller takes its bind addresses as a
 * constructor argument precisely so this can run on loopback without a Wi-Fi interface.
 */
class LanSyncControllerTest {

    private lateinit var scope: CoroutineScope
    private lateinit var controller: LanSyncController

    /**
     * Deliberately free of any 4-digit run, so "the frame contains the pairing code" is an exact
     * test rather than one that can collide with a position value by chance.
     */
    private val snapshot = """{"title":"Test Song","positionMs":1,"durationMs":2}"""

    private val commands = java.util.concurrent.ConcurrentLinkedQueue<SyncCommand>()
    private var commandLatch = CountDownLatch(1)

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        commands.clear()
        commandLatch = CountDownLatch(1)
        controller = LanSyncController(scope, bindAddresses = { listOf(LOOPBACK) }).apply {
            stateSnapshotProvider = { snapshot }
            commandHandler = { command ->
                commands.add(command)
                commandLatch.countDown()
            }
        }
        val state = controller.start()
        check(state.isRunning) { "server did not start: ${state.error}" }
    }

    @After
    fun tearDown() {
        runCatching { controller.stop() }
        runCatching { scope.cancel() }
    }

    private class Line(val socket: Socket) : java.io.Closeable {
        private val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))

        /** One frame, or null if the client stays silent past the read timeout. */
        fun read(): String? = runCatching { reader.readLine() }.getOrNull()

        fun write(line: String) {
            val out = socket.getOutputStream()
            out.write((line + "\n").toByteArray(StandardCharsets.UTF_8))
            out.flush()
        }

        override fun close() {
            runCatching { socket.close() }
        }
    }

    private fun connect(): Line {
        val socket = Socket().apply {
            connect(java.net.InetSocketAddress(LOOPBACK, controller.state.value.port), CONNECT_TIMEOUT_MS)
            soTimeout = READ_TIMEOUT_MS
            tcpNoDelay = true
        }
        return Line(socket)
    }

    /** Reads frames until one contains [marker]; null once the stream ends or stalls. */
    private fun Line.readUntil(marker: String): String? {
        repeat(8) {
            val frame = read() ?: return null
            if (frame.contains(marker)) return frame
        }
        return null
    }

    private fun awaitConnected(expected: Int) {
        val deadline = System.currentTimeMillis() + CONNECT_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline && controller.state.value.clients < expected) {
            Thread.sleep(10L)
        }
        assertEquals("server did not register the client", expected, controller.state.value.clients)
    }

    /** Completes the handshake and returns the code that worked. */
    private fun pair(client: Line): String {
        val code = controller.state.value.pairCode
        assertTrue("pairing code should be 4 digits, was '$code'", code.matches(Regex("\\d{4}")))
        client.write("PAIR $code")
        assertNotNull("expected a paired ack for the correct code", client.readUntil("\"type\":\"paired\""))
        return code
    }

    @Test
    fun unpairedClientReceivesNeitherStateNorCommands() {
        val client = connect()
        client.use {
            assertTrue("expected a hello frame", client.read().orEmpty().contains("\"type\":\"hello\""))
            awaitConnected(1)

            controller.broadcast()
            // The snapshot used to be pushed to every socket, so an unpaired peer only had to
            // connect and read one frame to obtain the pairing code.
            assertNull("unpaired client was sent a state frame", client.read())

            client.write("NEXT")
            val denied = client.read().orEmpty()
            assertTrue("unpaired command was accepted: $denied", denied.contains("pair first"))
            assertFalse("unpaired command reached the player", commandLatch.await(300, TimeUnit.MILLISECONDS))
        }
    }

    @Test
    fun pairedClientGetsStateWithoutThePairingCode() {
        val client = connect()
        client.use {
            client.read() // hello
            val code = pair(client)

            controller.broadcast()
            val frame = client.readUntil("\"type\":\"state\"")
            assertNotNull("paired client never received the broadcast", frame)
            assertTrue("broadcast did not carry the snapshot: $frame", frame!!.contains("Test Song"))
            assertFalse("the pairing code was sent to the client: $frame", frame.contains(code))
        }
    }

    @Test
    fun wrongPairingCodeIsRejectedAndCanBeRetried() {
        val client = connect()
        client.use {
            client.read() // hello
            val code = controller.state.value.pairCode
            client.write("PAIR ${if (code.startsWith("1")) "2222" else "1111"}")
            val reply = client.read().orEmpty()
            assertTrue("a wrong code was accepted: $reply", reply.contains("\"ok\":false"))
            assertFalse("a wrong code reached the player", commandLatch.await(300, TimeUnit.MILLISECONDS))

            pair(client)
            client.write("STATE")
            val frame = client.readUntil("\"type\":\"state\"")
            assertNotNull("STATE should work once paired", frame)
            assertTrue("STATE should only be answered after pairing: $frame", frame!!.contains("Test Song"))
        }
    }

    @Test
    fun malformedPairLinesAreNotTreatedAsPairing() {
        val client = connect()
        client.use {
            client.read() // hello
            // "PAIRING" used to reach the comparator as a code-less PAIR attempt; a
            // whitespace-less verb must not be parsed at all.
            client.write("PAIRING")
            val reply = client.read().orEmpty()
            assertTrue("malformed pair frame was not rejected: $reply", reply.contains("\"ok\":false"))
            assertFalse(reply.contains("\"type\":\"paired\""))

            client.write("PAIR\t${controller.state.value.pairCode}")
            assertNotNull("tab-separated code should still pair", client.readUntil("\"type\":\"paired\""))
        }
    }

    @Test
    fun unknownCommandsAreNotAcknowledgedAsSuccess() {
        val client = connect()
        client.use {
            client.read() // hello
            pair(client)
            client.write("PLAY NOW")
            val reply = client.read().orEmpty()
            assertTrue("unknown command reported success: $reply", reply.contains("\"ok\":false"))
            assertTrue(
                "unknown command error message missing: $reply",
                reply.contains("unknown command"),
            )
            assertFalse("an unknown command reached the player", commandLatch.await(300, TimeUnit.MILLISECONDS))
        }
    }

    @Test
    fun acceptedCommandReachesTheHandler() {
        val client = connect()
        client.use {
            client.read() // hello
            pair(client)
            client.write("SEEK 1500")
            assertNotNull("expected an ack for SEEK", client.readUntil("\"type\":\"ack\""))
            assertTrue("the player was never driven", commandLatch.await(3, TimeUnit.SECONDS))
            assertEquals(listOf<SyncCommand>(SyncCommand.Seek(1500L)), commands.toList())
        }
    }

    @Test
    fun stoppingTheServerReleasesTheListeningSocket() {
        val port = controller.state.value.port
        assertTrue(controller.state.value.isRunning)

        controller.stop()

        assertFalse(controller.state.value.isRunning)
        assertEquals("stop() must clear the pairing session", "", controller.state.value.pairCode)
        // The listening socket has to be gone: a leaked ServerSocket kept the port answering
        // connections after the user pressed "Stop server".
        val reopen = runCatching {
            Socket().apply {
                connect(java.net.InetSocketAddress(LOOPBACK, port), 500)
                close()
            }
        }
        assertTrue("port $port still accepted a connection after stop()", reopen.isFailure)

        // A fresh session starts over with a new code.
        val restarted = controller.start()
        assertTrue("restart failed: ${restarted.error}", restarted.isRunning)
        assertTrue(restarted.pairCode.matches(Regex("\\d{4}")))
    }

    @Test
    fun broadcastBeforeAnyPairingSkipsSnapshotConstruction() {
        // Guards the cheap exit path: nothing connected means no provider call.
        var calls = 0
        controller.stateSnapshotProvider = { calls++; snapshot }
        controller.broadcast()
        assertEquals(0, calls)
        connect().use {
            it.read() // hello
            awaitConnected(1)
            controller.broadcast()
            assertEquals("unpaired client must not trigger a snapshot build", 0, calls)
        }
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val CONNECT_TIMEOUT_MS = 3_000
        const val READ_TIMEOUT_MS = 1_500
    }
}
