package com.example

import com.example.data.model.AudioSource
import com.example.data.model.HistoryItem
import com.example.data.model.Track
import com.example.data.model.UserProfile
import com.example.recommend.LocalRecommender
import com.example.ui.screens.trackCountLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the on-device recommendation engine: ordering, determinism, dedupe and the empty-pool
 * edge cases. These run on the JVM in CI — no Android runtime, no network.
 */
class LocalRecommenderTest {

    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun track(
        id: String,
        title: String = "Song $id",
        artist: String = "Artist $id",
        album: String = "Album",
        genre: String = "",
        liked: Boolean = false,
        local: Boolean = false,
        streamUrl: String = "https://example.com/audio/$id.mp3",
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        streamUrl = streamUrl,
        durationMs = 200_000L,
        source = if (local) AudioSource.LOCAL else AudioSource.AUDIUS,
        genre = genre,
        isLiked = liked,
        localPath = if (local) "/storage/music/$id.mp3" else null,
    )

    private fun history(track: Track, playedAt: Long, playCount: Int = 1) =
        HistoryItem(track = track, playedAt = playedAt, playCount = playCount)

    private val profile = UserProfile()

    @Test
    fun topPicksPutExplicitSignalsFirst() {
        val favourite = track("fav", liked = true)
        val offlineOnly = track("off", local = true)
        val playedOften = track("played")
        val untouched = track("idle")

        val picks = LocalRecommender.topPicks(
            history = listOf(history(playedOften, now - day, playCount = 4)),
            likedTracks = listOf(favourite),
            offlineTracks = listOf(offlineOnly),
            profile = profile,
            extraPool = listOf(untouched),
        )

        // likes (55) > recent heavy plays (28 + 26) > offline-only (30) > untouched
        assertEquals(listOf("fav", "played", "off", "idle"), picks.map { it.id })
    }

    @Test
    fun topPicksAreDeterministic() {
        val pool = (1..12).map { track("t$it") }
        val first = LocalRecommender.topPicks(
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = pool,
        ).map { it.id }

        val second = LocalRecommender.topPicks(
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = pool,
        ).map { it.id }

        assertEquals(first, second)
        assertEquals(pool.size, first.size)
    }

    @Test
    fun recentHistoryIsDedupedAndNewestFirst() {
        val older = track("older")
        val newer = track("newer")

        val recents = LocalRecommender.recents(
            listOf(
                history(older, now - 5 * day, playCount = 3),
                history(newer, now - day, playCount = 1),
                history(older, now - 2 * day, playCount = 1),
            )
        ).map { it.id }

        assertEquals(listOf("newer", "older"), recents)
    }

    @Test
    fun moodMixPrefersMatchingTracks() {
        val sleepy = track("sleepy", genre = "ambient", title = "Soft night")
        val loud = track("loud", genre = "edm", title = "Club hype")

        val mix = LocalRecommender.mixFor(
            moodId = "sleep",
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = listOf(loud, sleepy),
        )

        assertEquals("sleepy", mix.first().id)
    }

    @Test
    fun unknownMoodReturnsNothingInsteadOfCrashing() {
        val mix = LocalRecommender.mixFor(
            moodId = "does-not-exist",
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = listOf(track("a")),
        )
        assertTrue(mix.isEmpty())
    }

    @Test
    fun feedReportsWhenThereIsNothingLocal() {
        val empty = LocalRecommender.feed(
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = emptyList(),
        )
        assertFalse(empty.hasLocalData)
        assertTrue(empty.topPicks.isEmpty())
        assertTrue(empty.recents.isEmpty())
        assertTrue(empty.mixes.isEmpty())
        assertEquals(LocalRecommender.MOODS.size, empty.moods.size)
    }

    @Test
    fun feedSelectsMoodTracksOnlyForAValidMood() {
        val pool = listOf(track("a", genre = "ambient"), track("b", genre = "edm"))

        val noMood = LocalRecommender.feed(
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = pool,
            selectedMoodId = null,
        )
        assertTrue(noMood.selectedMoodTracks.isEmpty())

        val withMood = LocalRecommender.feed(
            history = emptyList(),
            likedTracks = emptyList(),
            offlineTracks = emptyList(),
            profile = profile,
            extraPool = pool,
            selectedMoodId = "sleep",
        )
        assertTrue(withMood.selectedMoodTracks.isNotEmpty())
    }

    @Test
    fun tracksWithoutAnyPlayableLocationAreIgnored() {
        val broken = track("broken", streamUrl = "")
        val playable = track("playable")
        val picks = LocalRecommender.topPicks(
            history = emptyList(),
            likedTracks = listOf(broken, playable),
            offlineTracks = emptyList(),
            profile = profile,
        )
        assertEquals(listOf("playable"), picks.map { it.id })
    }

    @Test
    fun trackCountLabelUsesTheSingularForOne() {
        assertEquals("1 song", trackCountLabel(1))
        assertEquals("2 songs", trackCountLabel(2))
        assertEquals("0 songs", trackCountLabel(0))
        assertEquals("1 play", trackCountLabel(1, "play", "plays"))
    }
}
