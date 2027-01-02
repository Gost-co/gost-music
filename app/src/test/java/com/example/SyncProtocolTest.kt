package com.example

import com.example.sync.SyncCommand
import com.example.sync.SyncProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM tests for the LAN sync wire protocol: command grammar, seek clamping and pairing rules.
 *
 * These cover the hardening added after review: `SEEK` had to be exact (not a prefix match), remote
 * seeks are clamped to 24 hours, and the pairing comparison is length-safe and constant time.
 */
class SyncProtocolTest {

    @Test
    fun parsesTransportCommandsCaseInsensitively() {
        assertEquals(SyncCommand.Play, SyncProtocol.parse("PLAY"))
        assertEquals(SyncCommand.Play, SyncProtocol.parse("play"))
        assertEquals(SyncCommand.Pause, SyncProtocol.parse(" Pause "))
        assertEquals(SyncCommand.Toggle, SyncProtocol.parse("TOGGLE"))
        assertEquals(SyncCommand.Next, SyncProtocol.parse("next"))
        assertEquals(SyncCommand.Previous, SyncProtocol.parse("PREV"))
        assertEquals(SyncCommand.Previous, SyncProtocol.parse("previous"))
        assertEquals(SyncCommand.Shuffle, SyncProtocol.parse("SHUFFLE"))
        assertEquals(SyncCommand.Repeat, SyncProtocol.parse("repeat"))
    }

    @Test
    fun unknownAndOverlongCommandsAreIgnored() {
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse(""))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("   "))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("DROP TABLE tracks"))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("PLAY NOW"))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("A".repeat(80)))
    }

    @Test
    fun seekRequiresAnExactVerbAndNumericArgument() {
        assertEquals(SyncCommand.Seek(90_000L), SyncProtocol.parse("SEEK 90000"))
        assertEquals(SyncCommand.Seek(90_000L), SyncProtocol.parse("seek 90000"))
        // Prefix matches used to be accepted - "SEEKING 5" is not a seek.
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("SEEKING 5"))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("SEEK"))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("SEEK abc"))
        assertEquals(SyncCommand.Unknown, SyncProtocol.parse("SEEK 1 2"))
    }

    @Test
    fun seekIsClampedIntoTheAllowedWindow() {
        assertEquals(SyncCommand.Seek(0L), SyncProtocol.parse("SEEK -5000"))
        assertEquals(SyncCommand.Seek(SyncProtocol.MAX_SEEK_MS), SyncProtocol.parse("SEEK 999999999999"))
    }

    @Test
    fun clampSeekPrefersTheTrackDuration() {
        assertEquals(30_000L, SyncProtocol.clampSeek(60_000L, 30_000L))
        assertEquals(0L, SyncProtocol.clampSeek(-10L, 30_000L))
        assertEquals(15_000L, SyncProtocol.clampSeek(15_000L, 0L))
        assertEquals(SyncProtocol.MAX_SEEK_MS, SyncProtocol.clampSeek(Long.MAX_VALUE, 0L))
    }

    @Test
    fun pairingComparisonRejectsWrongCodesAndEmptyInput() {
        assertTrue(SyncProtocol.pairingMatches("1234", "1234"))
        assertFalse(SyncProtocol.pairingMatches("1235", "1234"))
        assertFalse(SyncProtocol.pairingMatches("", "1234"))
        assertFalse(SyncProtocol.pairingMatches("123", "1234"))
        assertFalse(SyncProtocol.pairingMatches("1234", ""))
        assertFalse(SyncProtocol.pairingMatches("12345", "1234"))
    }

    @Test
    fun pairingCodeIsExtractedOnlyFromAnExactVerb() {
        assertEquals("1234", SyncProtocol.pairingCodeFrom("PAIR 1234"))
        assertEquals("1234", SyncProtocol.pairingCodeFrom("pair 1234"))
        assertEquals("1234", SyncProtocol.pairingCodeFrom("pair\t1234"))
        assertEquals("1234", SyncProtocol.pairingCodeFrom("  PAIR  1234  "))
        // A prefix match sent "PAIRING" (and anything else starting with PAIR) to the comparator
        // as a failed guess instead of rejecting the frame as malformed.
        assertNull(SyncProtocol.pairingCodeFrom("PAIRING"))
        assertNull(SyncProtocol.pairingCodeFrom("PAIRS 1234"))
        assertNull(SyncProtocol.pairingCodeFrom("PAIR"))
        assertNull(SyncProtocol.pairingCodeFrom("PAIR    "))
    }

    @Test
    fun commandsHaveHumanReadableDescriptions() {
        assertEquals("Remote play/pause", SyncProtocol.describe(SyncCommand.Toggle))
        assertEquals("Remote seek", SyncProtocol.describe(SyncCommand.Seek(1L)))
        assertEquals("Ignored remote command", SyncProtocol.describe(SyncCommand.Unknown))
    }
}
