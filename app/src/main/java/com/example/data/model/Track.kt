package com.example.data.model

import androidx.compose.runtime.Immutable

enum class AudioSource(val label: String, val badge: String, val isFullLength: Boolean) {
    AUDIUS("Audius Open", "AUDIUS", true),
    ITUNES("iTunes Catalog", "AAC", false),
    DEEZER("Deezer Public", "DEEZER", false),
    RADIO("Radio Browser", "LIVE", true),
    ARCHIVE("Internet Archive", "ARCHIVE", true),
    LOCAL("Local Audio", "LOCAL", true),
    IMPORTED("Matched Import", "SYNC", false),
}

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artworkUrl: String = "",
    val streamUrl: String = "",
    val durationMs: Long = 0L,
    val source: AudioSource = AudioSource.ITUNES,
    val codec: String = "AAC",
    val bitrateKbps: Int = 256,
    val genre: String = "",
    val isLiked: Boolean = false,
    val localPath: String? = null,
    val externalUrl: String = "",
) {
    val isOfflineAvailable: Boolean
        get() = !localPath.isNullOrBlank() || source == AudioSource.LOCAL

    val displayQuality: String
        get() = when {
            !localPath.isNullOrBlank() -> "OFFLINE • $codec"
            source == AudioSource.LOCAL -> "LOCAL • $codec"
            source == AudioSource.RADIO -> if (bitrateKbps > 0) "LIVE • ${bitrateKbps}k $codec" else "LIVE • $codec"
            source == AudioSource.ARCHIVE -> "ARCHIVE • $codec"
            source == AudioSource.AUDIUS -> "FULL • MP3"
            source == AudioSource.DEEZER -> "DEEZER • MP3"
            else -> "STREAM • ${bitrateKbps}k"
        }
}

@Immutable
data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val origin: String = "Ghost Music",
    val artworkUrl: String = "",
    val trackCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val sourceUrl: String = "",
)

@Immutable
data class HistoryItem(
    val track: Track,
    val playedAt: Long,
    val playCount: Int,
)

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
)

@Immutable
data class LyricsResult(
    val trackId: String,
    val provider: String,
    val isSynced: Boolean,
    val lines: List<LyricLine> = emptyList(),
    val plainText: String = "",
)

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class EqPreset(val displayName: String, val bandFactors: List<Float>, val bassBoost: Int) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f), 0),
    BLOOD_BASS("Blood Bass", listOf(0.8f, 0.45f, -0.1f, 0.15f, 0.3f), 750),
    RUST_WARMTH("Rust Warmth", listOf(0.35f, 0.55f, 0.2f, -0.15f, -0.2f), 400),
    VOCAL("Vocal Edge", listOf(-0.2f, 0.1f, 0.65f, 0.5f, 0.1f), 150),
    METAL("Heavy Rust", listOf(0.6f, 0.25f, -0.25f, 0.45f, 0.7f), 600),
    LATE_NIGHT("Night Ghost", listOf(0.3f, 0.15f, 0.05f, -0.15f, -0.35f), 300),
    ELECTRONIC("Dark Synth", listOf(0.7f, 0.35f, 0.0f, 0.3f, 0.6f), 650),
}

enum class SleepTimerOption(val label: String, val minutes: Int) {
    OFF("Off", 0),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_TRACK("End of track", -1),
}

@Immutable
data class SourcePlugin(
    val id: String,
    val name: String,
    val originProject: String,
    val description: String,
    val enabled: Boolean,
    val priority: Int,
    val audioOnly: Boolean = true,
    val repoUrl: String = "",
    val zeroApiKey: Boolean = true,
)

@Immutable
data class SourceHealth(
    val id: String,
    val latencyMs: Long = -1L,
    val isOnline: Boolean = false,
    val isChecking: Boolean = false,
)

@Immutable
data class ListeningStats(
    val totalPlays: Int = 0,
    val topArtist: String = "—",
    val likedCount: Int = 0,
    val offlineCount: Int = 0,
    val fullLengthCount: Int = 0,
)

@Immutable
data class RankedTrack(
    val track: Track,
    val playCount: Int = 0,
    val weeklyPlayCount: Int = 0,
    val affinityScore: Int = 0,
    val isLiked: Boolean = false,
)

@Immutable
data class ListeningInsights(
    val totalPlays: Int = 0,
    val weeklyPlays: Int = 0,
    val uniqueTracksCount: Int = 0,
    val estimatedListenMinutes: Int = 0,
    val likedCount: Int = 0,
    val likeRatioPercent: Int = 0,
    val favoriteSong: RankedTrack? = null,
    val bestSongOfWeek: RankedTrack? = null,
    val mostRepeatedSong: RankedTrack? = null,
    val topRepeatedTracks: List<RankedTrack> = emptyList(),
    val likedTracks: List<Track> = emptyList(),
)

@Immutable
data class LibraryAlbum(
    val key: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val tracks: List<Track>,
    val primarySource: AudioSource,
)

@Immutable
data class LibraryArtist(
    val key: String,
    val name: String,
    val artworkUrl: String,
    val tracks: List<Track>,
    val albumCount: Int,
)

enum class LibrarySort(val label: String) {
    DEFAULT("Default"),
    TITLE("Title A–Z"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DURATION("Duration"),
}

enum class NavTab(val route: String) {
    HOME("home"),
    SEARCH("search"),
    RADIO("radio"),
    LIBRARY("library"),
    PROFILE("profile"),
}

enum class LibraryFilter(val label: String) {
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    LIKED("Liked"),
    OFFLINE("Offline"),
    HISTORY("History"),
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    AUDIUS("Audius Full"),
    DEEZER("Deezer"),
    RADIO("Live Radio"),
    ARCHIVE("Archive"),
    ITUNES("iTunes"),
    LOCAL("Local"),
}

enum class PlayerPanel {
    ARTWORK, LYRICS, QUEUE, AUDIO_ENGINE
}

@Immutable
data class BrowseGenre(
    val name: String,
    val query: String,
    val accentHex: Long,
)

@Immutable
data class ImportStatus(
    val isImporting: Boolean = false,
    val message: String = "",
    val matchedCount: Int = 0,
    val totalCount: Int = 0,
    val createdPlaylistName: String? = null,
    val error: String? = null,
)

@Immutable
data class UserProfile(
    val displayName: String = "Ghost Listener",
    val handle: String = "@gostmusic",
    val bio: String = "Audio-only purist • Blood & Rust",
    val avatarUri: String = "",
    val avatarBadgeIndex: Int = 0,
    val categories: List<String> = listOf("Rap", "Desi Hip-Hop"),
    val favoriteSingers: List<String> = listOf("Honey Singh"),
    val languages: List<String> = listOf("Punjabi", "Hindi"),
    val autoTuneHome: Boolean = true,
    val includeExplicit: Boolean = true,
    val preferFullLength: Boolean = true,
) {
    val tasteSummaryBadge: String
        get() {
            val parts = mutableListOf<String>()
            languages.firstOrNull()?.let { parts.add(it.uppercase()) }
            categories.firstOrNull()?.let { parts.add(it.uppercase()) }
            return if (parts.isEmpty()) "OPEN TASTE" else parts.joinToString(" • ")
        }
}

object ProfilePresets {
    val categories = listOf(
        "Rap",
        "Desi Hip-Hop",
        "Hip-Hop",
        "Phonk",
        "Punjabi Beats",
        "Dark Synth",
        "Metal & Rust",
        "Rock",
        "Pop",
        "Lo-Fi",
        "EDM",
        "Electronic",
        "R&B",
        "Indie",
        "Ambient",
        "Classical",
        "Romantic",
        "Workout",
    )

    val singers = listOf(
        "Honey Singh",
        "Sidhu Moose Wala",
        "Karan Aujla",
        "Diljit Dosanjh",
        "AP Dhillon",
        "Badshah",
        "Raftaar",
        "DIVINE",
        "KR\$NA",
        "Arijit Singh",
        "Shubh",
        "Imran Khan",
        "Eminem",
        "Drake",
        "The Weeknd",
        "Travis Scott",
        "Kendrick Lamar",
        "Daft Punk",
        "Carpenter Brut",
        "Linkin Park",
    )

    val languages = listOf(
        "Punjabi",
        "Hindi",
        "English",
        "Haryanvi",
        "Urdu",
        "Tamil",
        "Telugu",
        "Bengali",
        "Bhojpuri",
        "Marathi",
        "Spanish",
        "Japanese",
        "Korean",
        "Instrumental",
    )
}

/**
 * The accent ramps the app can be tinted with.
 *
 * The first entry is BitChord's own red, carried over exactly, so an app that
 * has never been touched in Settings looks like the thing it was ported from.
 * The rest are the same ramp in other hues, on the app's black-and-white
 * canvas.
 *
 * The constant *names* are persisted by name in the settings store, so they
 * are kept as they were even where the label has moved on.
 */
enum class ThemePreset(val label: String, val primaryHex: Long, val secondaryHex: Long, val glowHex: Long) {
    GHOST_RED("Ghost Red", 0xFFFA2D48, 0xFFFA2D48, 0xFFFF5C73),
    BLOOD_RUST("Blood & Rust", 0xFFE5193B, 0xFFC85A32, 0xFFFF4D67),
    CRIMSON_NOIR("Crimson Noir", 0xFFD91E36, 0xFF8C2D42, 0xFFFF5C73),
    OXIDIZED_COPPER("Oxidized Copper", 0xFFD45D2A, 0xFF9E6B43, 0xFFFF8F66),
    OBSIDIAN_GHOST("Obsidian Ghost", 0xFFE03A52, 0xFF9B8793, 0xFFFF7A8C),
}

enum class SourcePriority(val label: String) {
    BALANCED("Balanced"),
    AUDIUS_FIRST("Audius Full First"),
    DEEZER_FIRST("Deezer First"),
    ITUNES_FIRST("iTunes First"),
}

@Immutable
data class AudioOutputRoute(
    val label: String = "Device Output",
    val detail: String = "PCM • Audio-Only",
    val isExternal: Boolean = false,
)

@Immutable
data class PendingScrobble(
    val title: String,
    val artist: String,
    val album: String = "",
    val listenedAtSec: Long = System.currentTimeMillis() / 1000L,
)

