package com.example.recommend

import androidx.compose.runtime.Immutable
import com.example.data.model.HistoryItem
import com.example.data.model.Track
import com.example.data.model.UserProfile
import kotlin.math.abs

/**
 * A mood / activity bucket used by the BitChord-style "Find Your Mood" tiles and by the
 * Radio tab. Moods are matched **locally** — keyword matching over the metadata the app
 * already has plus the listener's own taste profile. No recommendation API is involved.
 */
@Immutable
data class Mood(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val accentHex: Long,
    /** Short human hint shown under the tile, e.g. "Slow & warm". */
    val hint: String,
)

@Immutable
data class MoodMix(
    val mood: Mood,
    val tracks: List<Track>,
)

/**
 * Everything the home / radio screens need, derived on-device from local data only:
 * play history, likes, offline tracks and the taste profile. Nothing here performs
 * network I/O — the ViewModel computes it on `Dispatchers.Default`.
 */
@Immutable
data class RecommendationFeed(
    val topPicks: List<Track> = emptyList(),
    val recents: List<Track> = emptyList(),
    val moods: List<Mood> = LocalRecommender.MOODS,
    val mixes: List<MoodMix> = emptyList(),
    val selectedMoodId: String? = null,
    val selectedMoodTracks: List<Track> = emptyList(),
    val hasLocalData: Boolean = false,
)

/**
 * Deterministic, offline recommendation engine.
 *
 * Ranking blends explicit signals (likes, offline copies, play counts, recency) with the
 * user's taste profile (categories, favourite singers, languages). Ties break on a stable
 * hash so the same library always produces the same order — no shuffling surprises, and
 * the result is identical on every device.
 */
object LocalRecommender {

    val MOODS: List<Mood> = listOf(
        Mood(
            id = "relax",
            label = "Relax",
            keywords = listOf("lofi", "lo-fi", "chill", "ambient", "soft", "acoustic", "piano", "sleep", "slowed", "peaceful"),
            accentHex = 0xFF3BA4F0,
            hint = "Soft & slow",
        ),
        Mood(
            id = "energize",
            label = "Energize",
            keywords = listOf("edm", "electro", "dance", "hype", "bass", "club", "remix", "party", "boost"),
            accentHex = 0xFF19C37D,
            hint = "Loud & fast",
        ),
        Mood(
            id = "party",
            label = "Party",
            keywords = listOf("party", "dance", "club", "bollywood dance", "punjabi", "bhangra", "remix"),
            accentHex = 0xFFB14CF0,
            hint = "Crowd pleasers",
        ),
        Mood(
            id = "workout",
            label = "Workout",
            keywords = listOf("hip-hop", "rap", "trap", "drill", "metal", "rock", "hard", "gym", "hustle"),
            accentHex = 0xFFE57449,
            hint = "High tempo",
        ),
        Mood(
            id = "feel-good",
            label = "Feel good",
            keywords = listOf("pop", "indie", "sunshine", "happy", "feel good", "summer", "love"),
            accentHex = 0xFFF5B325,
            hint = "Bright & upbeat",
        ),
        Mood(
            id = "commute",
            label = "Commute",
            keywords = listOf("pop", "rap", "desi hip-hop", "playlist", "radio", "hits"),
            accentHex = 0xFFB99A4B,
            hint = "For the road",
        ),
        Mood(
            id = "romance",
            label = "Romance",
            keywords = listOf("romance", "love", "ballad", "ghazal", "soul", "r&b", "slow"),
            accentHex = 0xFFD7263D,
            hint = "Warm & close",
        ),
        Mood(
            id = "sad",
            label = "Sad",
            keywords = listOf("sad", "melancholy", "cry", "broken", "lonely", "blues", "acoustic"),
            accentHex = 0xFF6E7B8B,
            hint = "Quiet hours",
        ),
        Mood(
            id = "focus",
            label = "Focus",
            keywords = listOf("instrumental", "classical", "carnatic", "piano", "lo-fi", "ambient", "study", "focus"),
            accentHex = 0xFF4A90D9,
            hint = "Deep work",
        ),
        Mood(
            id = "sleep",
            label = "Sleep",
            keywords = listOf("sleep", "ambient", "classical", "soft", "piano", "night", "slowed"),
            accentHex = 0xFF5B5BD6,
            hint = "Wind down",
        ),
    )

    /**
     * Personal "Top Picks" — weighted by explicit intent, then taste profile, then recency.
     */
    fun topPicks(
        history: List<HistoryItem>,
        likedTracks: List<Track>,
        offlineTracks: List<Track>,
        profile: UserProfile,
        extraPool: List<Track> = emptyList(),
        limit: Int = 12,
    ): List<Track> {
        val pool = buildPool(history, likedTracks, offlineTracks, extraPool)
        if (pool.isEmpty()) return emptyList()

        val likedIds = likedTracks.mapTo(HashSet()) { it.id }
        val offlineIds = offlineTracks.mapTo(HashSet()) { it.id }
        val playCounts = history.associate { it.track.id to it.playCount }
        val lastPlayed = history.associate { it.track.id to it.playedAt }
        val now = System.currentTimeMillis()

        return pool
            .map { track -> track to affinity(track, likedIds, offlineIds, playCounts, lastPlayed, profile, now) }
            .sortedWith(
                compareByDescending<Pair<Track, Int>> { it.second }
                    .thenBy { stableHash(it.first.id) }
            )
            .map { it.first }
            .distinctBy { it.id }
            .take(limit)
    }

    /** Recently played tracks, de-duplicated, newest first. */
    fun recents(history: List<HistoryItem>, limit: Int = 8): List<Track> =
        history.sortedByDescending { it.playedAt }
            .map { it.track }
            .distinctBy { it.id }
            .take(limit)

    /** Tracks that fit one mood, still ordered by personal affinity. */
    fun mixFor(
        moodId: String,
        history: List<HistoryItem>,
        likedTracks: List<Track>,
        offlineTracks: List<Track>,
        profile: UserProfile,
        extraPool: List<Track> = emptyList(),
        limit: Int = 24,
    ): List<Track> {
        val mood = MOODS.firstOrNull { it.id == moodId } ?: return emptyList()
        val pool = buildPool(history, likedTracks, offlineTracks, extraPool)
        if (pool.isEmpty()) return emptyList()

        val likedIds = likedTracks.mapTo(HashSet()) { it.id }
        val offlineIds = offlineTracks.mapTo(HashSet()) { it.id }
        val playCounts = history.associate { it.track.id to it.playCount }
        val lastPlayed = history.associate { it.track.id to it.playedAt }
        val now = System.currentTimeMillis()

        return pool
            .map { track ->
                val score = affinity(track, likedIds, offlineIds, playCounts, lastPlayed, profile, now) +
                    moodScore(track, mood)
                track to score
            }
            .sortedWith(
                compareByDescending<Pair<Track, Int>> { it.second }
                    .thenBy { stableHash(it.first.id) }
            )
            .map { it.first }
            .distinctBy { it.id }
            .take(limit)
    }

    /** All mood mixes, for the Radio tab. */
    fun mixes(
        history: List<HistoryItem>,
        likedTracks: List<Track>,
        offlineTracks: List<Track>,
        profile: UserProfile,
        extraPool: List<Track> = emptyList(),
        perMood: Int = 12,
    ): List<MoodMix> = MOODS.map { mood ->
        MoodMix(
            mood = mood,
            tracks = mixFor(
                moodId = mood.id,
                history = history,
                likedTracks = likedTracks,
                offlineTracks = offlineTracks,
                profile = profile,
                extraPool = extraPool,
                limit = perMood,
            ),
        )
    }.filter { it.tracks.isNotEmpty() }

    /** Builds the whole feed in one pass for the home screen. */
    fun feed(
        history: List<HistoryItem>,
        likedTracks: List<Track>,
        offlineTracks: List<Track>,
        profile: UserProfile,
        extraPool: List<Track> = emptyList(),
        selectedMoodId: String? = null,
    ): RecommendationFeed {
        val pool = buildPool(history, likedTracks, offlineTracks, extraPool)
        val hasLocal = history.isNotEmpty() || likedTracks.isNotEmpty() || offlineTracks.isNotEmpty()
        return RecommendationFeed(
            topPicks = topPicks(history, likedTracks, offlineTracks, profile, extraPool),
            recents = recents(history),
            moods = MOODS,
            mixes = mixes(history, likedTracks, offlineTracks, profile, extraPool),
            selectedMoodId = selectedMoodId,
            selectedMoodTracks = if (selectedMoodId == null) {
                emptyList()
            } else {
                mixFor(selectedMoodId, history, likedTracks, offlineTracks, profile, extraPool)
            },
            hasLocalData = hasLocal && pool.isNotEmpty(),
        )
    }

    // ------------------------------------------------------------------------------------

    private fun buildPool(
        history: List<HistoryItem>,
        likedTracks: List<Track>,
        offlineTracks: List<Track>,
        extraPool: List<Track>,
    ): List<Track> {
        val seen = LinkedHashMap<String, Track>()
        fun add(track: Track?) {
            if (track == null || track.id.isBlank()) return
            if (track.streamUrl.isBlank() && track.localPath.isNullOrBlank()) return
            seen.putIfAbsent(track.id, track)
        }
        likedTracks.forEach(::add)
        offlineTracks.forEach(::add)
        history.forEach { add(it.track) }
        extraPool.forEach(::add)
        return seen.values.toList()
    }

    private fun affinity(
        track: Track,
        likedIds: Set<String>,
        offlineIds: Set<String>,
        playCounts: Map<String, Int>,
        lastPlayed: Map<String, Long>,
        profile: UserProfile,
        now: Long,
    ): Int {
        var score = 0
        if (track.id in likedIds || track.isLiked) score += 55
        if (track.id in offlineIds || track.isOfflineAvailable) score += 30
        score += (playCounts[track.id] ?: 0) * 7

        val playedAt = lastPlayed[track.id]
        if (playedAt != null) {
            val days = ((now - playedAt) / 86_400_000L).toInt().coerceAtLeast(0)
            score += when {
                days <= 1 -> 26
                days <= 7 -> 16
                days <= 30 -> 8
                else -> 2
            }
        }

        val artist = track.artist.lowercase()
        val haystack = "${track.title} ${track.artist} ${track.album} ${track.genre}".lowercase()
        if (profile.favoriteSingers.any { it.isNotBlank() && artist.contains(it.lowercase()) }) score += 24
        if (profile.categories.any { it.isNotBlank() && haystack.contains(it.lowercase()) }) score += 18
        if (profile.languages.any { it.isNotBlank() && haystack.contains(it.lowercase()) }) score += 10
        if (track.source.isFullLength) score += 4
        return score
    }

    private fun moodScore(track: Track, mood: Mood): Int {
        if (track.genre.isNotBlank() && track.genre.equals(mood.label, ignoreCase = true)) return 40
        val haystack = "${track.title} ${track.artist} ${track.album} ${track.genre}".lowercase()
        var score = 0
        mood.keywords.forEach { keyword ->
            if (keyword.isNotBlank() && haystack.contains(keyword)) score += 14
        }
        // Stable pseudo-variety so each mood surfaces a slightly different slice of the library.
        score += (stableHash("${track.id}:${mood.id}") and 0x7) * 2
        return score
    }

    /** Platform-independent stable hash (Kotlin's String.hashCode is stable by contract). */
    fun stableHash(value: String): Int = abs(value.hashCode())
}
