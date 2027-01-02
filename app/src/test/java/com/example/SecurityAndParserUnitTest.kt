package com.example

import com.example.data.model.AudioSource
import com.example.data.model.Track
import com.example.data.remote.UrlSafety
import com.example.data.repository.PlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class SecurityAndParserUnitTest {

    @Test
    fun urlSafety_blocksUnsafeSchemesAndLocalHosts() {
        val blocked = listOf(
            "",
            "http://example.com/audio.mp3",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "https://user:pass@example.com/stream",
            "https://localhost/api",
            "https://sub.localhost/api",
            "https://printer.local/api",
            "https://metadata.internal/latest",
            "https://127.0.0.1/status",
            "https://0.0.0.0/",
            "https://169.254.169.254/latest/meta-data/",
            "https://10.0.0.5/api",
            "https://172.16.0.1/api",
            "https://192.168.1.25/api",
            "https://100.64.0.1/api",
            "https://[::1]/api",
            "https://[fc00::1]/api",
            "https://[fe80::1]/api",
            "https://example.com/a\r\nX-Injected: 1",
        )
        blocked.forEach { url ->
            assertFalse("Expected blocked: $url", UrlSafety.isValidPublicHttpsSyntax(url))
        }
    }

    @Test
    fun urlSafety_checksResolvedDnsAddresses() {
        val publicIp = arrayOf(InetAddress.getByAddress(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34.toByte())))
        val loopbackIp = arrayOf(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)))
        val metaIp = arrayOf(InetAddress.getByAddress(byteArrayOf(169.toByte(), 254.toByte(), 169.toByte(), 254.toByte())))
        val v4MappedLoopback = arrayOf(
            InetAddress.getByAddress(byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xFF.toByte(), 0xFF.toByte(), 127, 0, 0, 1))
        )

        assertTrue(UrlSafety.isPublicHttpsUrl("https://radio.example.com/live") { publicIp })
        assertFalse(UrlSafety.isPublicHttpsUrl("https://rebind.example.com/live") { loopbackIp })
        assertFalse(UrlSafety.isPublicHttpsUrl("https://meta.example.com/live") { metaIp })
        assertFalse(UrlSafety.isPublicHttpsUrl("https://mapped.example.com/live") { v4MappedLoopback })
        assertFalse(UrlSafety.isPublicHttpsUrl("http://radio.example.com/live") { publicIp })
    }

    @Test
    fun urlSafety_validatesAvatarsAndIdentifiers() {
        assertTrue(UrlSafety.isSafeAvatarUri("content://media/picker/123"))
        assertTrue(UrlSafety.isSafeAvatarUri("https://cdn.example.com/avatar.jpg"))
        // The app copies picked photos into filesDir/avatars/avatar_<ts>.jpg because photo-picker
        // URIs only carry a temporary grant; that exact shape is allowed, nothing else file://.
        assertTrue(UrlSafety.isSafeAvatarUri("file:///data/user/0/com.a/files/avatars/avatar_1717000000.jpg"))
        assertFalse(UrlSafety.isSafeAvatarUri("file:///data/user/0/com.a/files/avatars/../../shared_prefs/x"))
        assertFalse(UrlSafety.isSafeAvatarUri("file:///data/user/0/com.a/files/offline_audio/avatar_1.jpg"))
        assertFalse(UrlSafety.isSafeAvatarUri("file:///data/user/0/secret"))
        assertFalse(UrlSafety.isSafeAvatarUri("http://cdn.example.com/avatar.jpg"))
        assertFalse(UrlSafety.isSafeAvatarUri("content://media/1\r\nfoo"))

        assertNotNull(UrlSafety.sanitizeArchiveIdentifier("GratefulDead-1977_05_08"))
        assertNull(UrlSafety.sanitizeArchiveIdentifier("../etc/passwd"))
        assertNull(UrlSafety.sanitizeArchiveIdentifier("foo..bar"))
        assertNull(UrlSafety.sanitizeArchiveIdentifier("bad/id"))

        assertEquals("abc def", UrlSafety.stripLineBreaks("abc\r\ndef\u0000"))
    }

    @Test
    fun playlistParser_parsesCsvJsonM3uAndPlainLines() {
        val csv = """
            "Track Name","Artist Name(s)"
            "Midnight, City","M83"
            "Nightcall","Kavinsky"
        """.trimIndent()
        val csvTracks = PlaylistParser.parseTrackQueries(csv, "export.csv")
        assertEquals(listOf("Midnight, City" to "M83", "Nightcall" to "Kavinsky"), csvTracks)

        val plain = """
            # comment
            1. 
            2. Daft Punk - Voyager
            3. Genesis by Justice
        """.trimIndent()
        val plainTracks = PlaylistParser.parseTrackQueries(plain)
        assertEquals(listOf("Voyager" to "Daft Punk", "Genesis" to "Justice"), plainTracks)
    }

    @Test
    fun playlistParser_splitsOnUppercaseSeparators() {
        // The separator was located with ignoreCase = true but then cut with the case-sensitive
        // substringBefore/After, so a capitalised separator left the whole line as the title with
        // an empty artist ("Genesis BY Justice" -> ("Genesis BY Justice", "")).
        // " - " and " — " follow the "Artist - Title" convention, " by " the "Title by Artist" one.
        val upper = "Genesis BY Justice\nSilencio - Adele\nOdesa — Ah! Nana"
        val tracks = PlaylistParser.parseTrackQueries(upper)
        assertEquals(
            listOf("Genesis" to "Justice", "Adele" to "Silencio", "Ah! Nana" to "Odesa"),
            tracks,
        )
    }

    @Test
    fun playlistParser_prefersExactArtistColumnOverAlbumArtist() {
        val csv = """
            "Album Artist","Track Name","Artist"
            "Various","Fastcar","Blood On The Slax"
        """.trimIndent()
        val tracks = PlaylistParser.parseTrackQueries(csv, "library.csv")
        // "Album Artist" matched first before, importing the compilation credit instead of the
        // performer actually chosen for the track.
        assertEquals(listOf("Fastcar" to "Blood On The Slax"), tracks)
    }

    @Test
    fun playlistParser_sanitizesM3uExportAgainstLineAndSchemeInjection() {
        val hostile = Track(
            id = "t1",
            title = "Song\r\n#EXTINF:1,Evil - Track",
            artist = "Artist\nBad",
            streamUrl = "http://insecure.example/a.mp3",
            externalUrl = "javascript:alert(1)\r\nhttps://evil.test",
            durationMs = 120_000L,
            source = AudioSource.AUDIUS,
        )
        val m3u = PlaylistParser.exportToM3u("Mix\r\n#EXT-X-KEY:BAD", listOf(hostile))
        val lines = m3u.lines().filter { it.isNotBlank() }

        assertEquals("#EXTM3U", lines[0])
        assertTrue(lines[1].startsWith("#PLAYLIST:Mix "))
        assertTrue(lines[2].startsWith("#EXTINF:120,"))
        assertFalse(lines[3].contains("javascript:"))
        assertFalse(lines[3].contains("http://"))
        assertFalse("Unexpected injected header line in $m3u", lines.any { it.startsWith("#EXT-X-KEY") })
        assertEquals(4, lines.size)
    }

    @Test
    fun playlistParser_m3uExportRejectsPrivateAndMalformedHttpsUrls() {
        // The exporter used to accept anything starting with "https://", which put loopback and
        // credential-bearing URLs - and any host a hostile provider chose - into exported files.
        val track = Track(
            id = "t2",
            title = "Song",
            artist = "Artist",
            streamUrl = "https://127.0.0.1:9999/a.mp3",
            externalUrl = "https://user:pass@cdn.example.com/x",
            durationMs = 60_000L,
            source = AudioSource.RADIO,
        )
        val m3u = PlaylistParser.exportToM3u("Mix", listOf(track))
        val location = m3u.lines().filter { it.isNotBlank() }.last()

        assertFalse("loopback URL exported: $m3u", location.contains("127.0.0.1"))
        assertFalse("credentials exported: $m3u", location.contains("user:pass@"))
        assertEquals("Artist - Song", location)
    }

    @Test
    fun trackDisplayQuality_reflectsSourceLabels() {
        val radio = Track(id = "r1", title = "FM", artist = "US", source = AudioSource.RADIO, codec = "AAC", bitrateKbps = 128)
        val archive = Track(id = "a1", title = "Live", artist = "Band", source = AudioSource.ARCHIVE, codec = "MP3", bitrateKbps = 192)
        val audius = Track(id = "d1", title = "Synth", artist = "DJ", source = AudioSource.AUDIUS, codec = "MP3", bitrateKbps = 320)
        val deezer = Track(id = "z1", title = "Chart", artist = "Band", source = AudioSource.DEEZER, codec = "MP3", bitrateKbps = 128)

        assertEquals("LIVE • 128k AAC", radio.displayQuality)
        assertEquals("ARCHIVE • MP3", archive.displayQuality)
        assertEquals("FULL • MP3", audius.displayQuality)
        assertEquals("DEEZER • MP3", deezer.displayQuality)
    }
}
