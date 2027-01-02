package com.example.sync

import kotlin.math.max

/**
 * Parsing for the plain-text LAN sync wire protocol.
 *
 * Kept separate from [LanSyncController] (which owns sockets) so the command grammar, clamping and
 * rejection rules can be unit-tested on the JVM without opening a port.
 *
 * This parses only playback commands; `PAIR <code>` and `STATE` are handled directly by
 * [LanSyncController] before reaching this parser.
 *
 * ```
 * PLAY | PAUSE | TOGGLE | NEXT | PREV | PREVIOUS | SHUFFLE | REPEAT | SEEK <ms>
 * ```
 */
object SyncProtocol {

    /** Upper bound for a remote seek: 24 hours. Anything larger is clamped, not trusted. */
    const val MAX_SEEK_MS = 86_400_000L

    /** Longest command line accepted; anything longer is treated as an unknown command. */
    private const val MAX_COMMAND_LENGTH = 64

    fun parse(raw: String): SyncCommand {
        val command = raw.trim()
        if (command.isEmpty() || command.length > MAX_COMMAND_LENGTH) return SyncCommand.Unknown
        return when {
            command.equals("PLAY", ignoreCase = true) -> SyncCommand.Play
            command.equals("PAUSE", ignoreCase = true) -> SyncCommand.Pause
            command.equals("TOGGLE", ignoreCase = true) -> SyncCommand.Toggle
            command.equals("NEXT", ignoreCase = true) -> SyncCommand.Next
            command.equals("PREV", ignoreCase = true) ||
                command.equals("PREVIOUS", ignoreCase = true) -> SyncCommand.Previous
            command.equals("SHUFFLE", ignoreCase = true) -> SyncCommand.Shuffle
            command.equals("REPEAT", ignoreCase = true) -> SyncCommand.Repeat
            isSeek(command) -> {
                // "SEEK" must be followed by whitespace, so "SEEKING" is not a seek.
                val value = command.substring(4).trim().toLongOrNull() ?: return SyncCommand.Unknown
                SyncCommand.Seek(value.coerceIn(0L, MAX_SEEK_MS))
            }
            else -> SyncCommand.Unknown
        }
    }

    private fun isSeek(command: String): Boolean =
        command.length in 5..MAX_COMMAND_LENGTH &&
            command.regionMatches(0, "SEEK", 0, 4, ignoreCase = true) &&
            command[4].isWhitespace()

    /**
     * Human-readable description used for the sync dialog's status line.
     */
    fun describe(command: SyncCommand): String = when (command) {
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

    /**
     * Clamps a remote seek to the track duration when it is known, otherwise to [MAX_SEEK_MS].
     */
    fun clampSeek(positionMs: Long, durationMs: Long): Long {
        val ceiling = if (durationMs > 0L) durationMs else MAX_SEEK_MS
        return positionMs.coerceIn(0L, max(0L, ceiling))
    }

    /**
     * Extracts the code from a `PAIR <code>` frame. Returns null unless the line is exactly the
     * `PAIR` verb followed by whitespace and a code — so look-alikes such as `PAIRING` or a
     * tab-separated `PAIR\t1234` are rejected rather than silently treated as a wrong guess, and
     * `PAIRING <code>` cannot reach the comparator at all.
     */
    fun pairingCodeFrom(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.length < 5 || !trimmed.regionMatches(0, "PAIR", 0, 4, ignoreCase = true)) return null
        if (!trimmed[4].isWhitespace()) return null
        val code = trimmed.substring(5).trim()
        return code.takeIf { it.isNotEmpty() }
    }

    /**
     * Constant-time comparison for the pairing code, so a wrong guess cannot be timed.
     */
    fun pairingMatches(supplied: String, expected: String): Boolean {
        if (expected.isEmpty() || supplied.length != expected.length) return false
        var diff = 0
        for (i in supplied.indices) {
            diff = diff or (supplied[i].code xor expected[i].code)
        }
        return diff == 0
    }
}
