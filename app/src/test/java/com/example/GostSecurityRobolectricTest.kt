package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.GostDatabase
import com.example.data.local.HistoryEntity
import com.example.data.local.PlayEventEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackEntity
import com.example.data.model.AudioSource
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.data.remote.MultiSourceClient
import com.example.data.repository.MusicRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GostSecurityRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: GostDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var repo: MusicRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GostDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(context)
        repo = MusicRepository(
            context = context,
            dao = db.gostDao(),
            prefs = prefs,
            client = MultiSourceClient(cacheDir = null),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun preferences_preservesListItemsWithDelimiterAndSanitizesCredentials() = runBlocking {
        prefs.updateProfileCategories(listOf("Rock||Jazz", "Ambient"))
        prefs.updateListenBrainz("tok\r\nInjected", true)
        prefs.updateResonance("http://127.0.0.1:8080", "secret\nline", true)
        prefs.updateProfileAvatar("file:///data/private/secret.png")

        val profile = prefs.profileFlow.first()
        val settings = prefs.settingsFlow.first()

        assertEquals(listOf("Rock||Jazz", "Ambient"), profile.categories)
        assertEquals("", profile.avatarUri)
        assertFalse(settings.listenBrainzToken.contains("\n"))
        assertFalse(settings.listenBrainzToken.contains("\r"))
        assertFalse(settings.resonanceEnabled)
        assertFalse(settings.resonanceToken.contains("\n"))
    }

    @Test
    fun removeOfflineCopy_refusesToDeleteOutsideOfflineAudioDir() = runBlocking {
        val canary = File(context.filesDir, "canary_keep.txt").apply {
            writeText("must survive")
        }
        try {
            val crafted = Track(
                id = "t_escape",
                title = "Crafted",
                artist = "Test",
                source = AudioSource.AUDIUS,
                localPath = canary.absolutePath,
            )
            db.gostDao().upsertTrack(TrackEntity.fromDomain(crafted))

            val updated = repo.removeOfflineCopy(crafted)

            assertTrue("Canary outside offline_audio must not be deleted", canary.exists())
            assertNull(updated.localPath)
        } finally {
            canary.delete()
        }
    }

    @Test
    fun downloadTrackOffline_rejectsHttpAndLoopbackTargets() = runBlocking {
        val httpTrack = Track(
            id = "http_1",
            title = "Insecure",
            artist = "Test",
            streamUrl = "http://example.com/a.mp3",
            source = AudioSource.AUDIUS,
        )
        val loopbackTrack = Track(
            id = "loop_1",
            title = "Local",
            artist = "Test",
            streamUrl = "https://127.0.0.1/internal",
            source = AudioSource.AUDIUS,
        )

        assertTrue(repo.downloadTrackOffline(httpTrack).isFailure)
        assertTrue(repo.downloadTrackOffline(loopbackTrack).isFailure)
    }

    @Test
    fun replaceTrackInPlaylist_preservesLikedAndOfflineFlags() = runBlocking {
        val dao = db.gostDao()
        val plId = "pl_test"
        dao.insertPlaylist(PlaylistEntity(id = plId, name = "Mix", description = "", origin = "Gost", artworkUrl = ""))

        val original = Track(id = "old_1", title = "Old", artist = "A", source = AudioSource.AUDIUS)
        val replacementStored = Track(
            id = "new_1",
            title = "New",
            artist = "A",
            source = AudioSource.ITUNES,
            isLiked = true,
            localPath = "/offline/new_1.m4a",
        )
        dao.upsertTrack(TrackEntity.fromDomain(replacementStored))
        repo.addTrackToPlaylist(plId, original)

        val incomingUnflagged = replacementStored.copy(isLiked = false, localPath = null)
        repo.replaceTrackInPlaylist(plId, oldTrackId = "old_1", newTrack = incomingUnflagged)

        val tracks = dao.getPlaylistTracksOnce(plId)
        assertEquals(1, tracks.size)
        assertEquals("new_1", tracks[0].id)
        assertTrue(tracks[0].isLiked)
        assertEquals("/offline/new_1.m4a", tracks[0].localPath)
    }

    @Test
    fun weeklyPlayCounts_countsOnlyEventsWithinWindow() = runBlocking {
        val dao = db.gostDao()
        val now = 1_700_000_000_000L
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        dao.insertPlayEvent(PlayEventEntity(trackId = "t1", playedAt = now - 1000L))
        dao.insertPlayEvent(PlayEventEntity(trackId = "t1", playedAt = now - 5000L))
        dao.insertPlayEvent(PlayEventEntity(trackId = "t1", playedAt = now - sevenDaysMs - 10_000L))

        val weeklyMap = repo.observeWeeklyPlayCounts(now - sevenDaysMs).first()
        val total = repo.observeWeeklyPlayTotal(now - sevenDaysMs).first()

        assertEquals(2, weeklyMap["t1"])
        assertEquals(2, total)
    }

    @Test
    fun renamePlaylist_updatesMetaWithoutDroppingTracksOrSourceUrl() = runBlocking {
        val dao = db.gostDao()
        val plId = "pl_rename"
        dao.insertPlaylist(
            PlaylistEntity(
                id = plId,
                name = "Original",
                description = "Old desc",
                origin = "Deezer",
                artworkUrl = "",
                sourceUrl = "https://www.deezer.com/playlist/12345",
            )
        )
        val track = Track(id = "dz_1", title = "Song", artist = "Artist", album = "LP", source = AudioSource.DEEZER)
        repo.addTrackToPlaylist(plId, track)

        repo.renamePlaylist(plId, "  Renamed Mix  ", "  Updated desc  ")

        val playlist = repo.playlistsFlow.first().first { it.id == plId }
        val tracks = dao.getPlaylistTracksOnce(plId)
        assertEquals("Renamed Mix", playlist.name)
        assertEquals("Updated desc", playlist.description)
        assertEquals("https://www.deezer.com/playlist/12345", playlist.sourceUrl)
        assertEquals(1, tracks.size)
        assertEquals("dz_1", tracks[0].id)
    }

    @Test
    fun duplicatePlaylist_clonesTracksIntoIndependentLocalPlaylist() = runBlocking {
        val dao = db.gostDao()
        val plId = "pl_src"
        dao.insertPlaylist(
            PlaylistEntity(
                id = plId,
                name = "Night Drive",
                description = "Late vibes",
                origin = "Deezer",
                artworkUrl = "https://cdn-images.dzcdn.net/cover.jpg",
                sourceUrl = "https://www.deezer.com/playlist/999",
            )
        )
        val t1 = Track(id = "t_1", title = "A", artist = "X", album = "Alb", source = AudioSource.DEEZER)
        val t2 = Track(id = "t_2", title = "B", artist = "Y", album = "Alb", source = AudioSource.AUDIUS)
        repo.addTrackToPlaylist(plId, t1)
        repo.addTrackToPlaylist(plId, t2)

        val copy = repo.duplicatePlaylist(
            Playlist(
                id = plId,
                name = "Night Drive",
                description = "Late vibes",
                origin = "Deezer",
                artworkUrl = "https://cdn-images.dzcdn.net/cover.jpg",
                trackCount = 2,
                sourceUrl = "https://www.deezer.com/playlist/999",
            )
        )

        val copiedTracks = dao.getPlaylistTracksOnce(copy.id)
        val storedCopy = repo.playlistsFlow.first().first { it.id == copy.id }
        assertEquals("Night Drive (Copy)", storedCopy.name)
        assertEquals("Ghost Music", storedCopy.origin)
        assertEquals("", storedCopy.sourceUrl)
        assertEquals(2, copiedTracks.size)
        assertEquals(listOf("t_1", "t_2"), copiedTracks.map { it.id })
    }

    @Test
    fun clearHistory_removesAllHistoryRows() = runBlocking {
        val dao = db.gostDao()
        val track = Track(id = "h_1", title = "Echo", artist = "Band", source = AudioSource.DEEZER)
        dao.upsertTrack(TrackEntity.fromDomain(track))
        dao.upsertHistory(HistoryEntity(trackId = "h_1", playedAt = 1_700_000_000_000L, playCount = 4))
        assertEquals(1, repo.historyFlow.first().size)

        repo.clearHistory()

        assertTrue(repo.historyFlow.first().isEmpty())
    }

    @Test
    fun allTracksFlowAndDeezerToggle_workEndToEnd() = runBlocking {
        val dao = db.gostDao()
        val track = Track(id = "all_1", title = "Pulse", artist = "Artist", album = "Album", source = AudioSource.DEEZER)
        dao.upsertTrack(TrackEntity.fromDomain(track))

        val all = repo.allTracksFlow.first()
        assertEquals(1, all.size)
        assertEquals("Album", all[0].album)
        assertEquals(AudioSource.DEEZER, all[0].source)

        assertTrue(prefs.settingsFlow.first().deezerEnabled)
        repo.updateSourceEnabled("deezer", false)
        assertFalse(prefs.settingsFlow.first().deezerEnabled)
        repo.updateSourceEnabled("deezer", true)
        assertTrue(prefs.settingsFlow.first().deezerEnabled)
    }
}
