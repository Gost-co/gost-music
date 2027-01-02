package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.EqPreset
import com.example.data.model.PendingScrobble
import com.example.data.model.SourcePriority
import com.example.data.model.ThemePreset
import com.example.data.model.UserProfile
import com.example.data.remote.UrlSafety
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.gostDataStore: DataStore<Preferences> by preferencesDataStore(name = "gost_music_prefs")

@Immutable
data class AudioSettings(
    val crossfadeSeconds: Int = 3,
    val gaplessEnabled: Boolean = true,
    val automixEnabled: Boolean = false,
    val skipSilenceEnabled: Boolean = false,
    val endlessRadioEnabled: Boolean = true,
    val karaokeModeEnabled: Boolean = false,
    val normalizationEnabled: Boolean = false,
    val prefetchNextEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val eqPreset: EqPreset = EqPreset.BLOOD_BASS,
    val eqBands: List<Float> = EqPreset.BLOOD_BASS.bandFactors,
    val bassBoostStrength: Int = EqPreset.BLOOD_BASS.bassBoost,
    val lyricsOffsetMs: Long = 0L,
    val lyricsFontScale: Float = 1.0f,
    val audiusEnabled: Boolean = true,
    val itunesEnabled: Boolean = true,
    val deezerEnabled: Boolean = true,
    val radioBrowserEnabled: Boolean = true,
    val archiveEnabled: Boolean = true,
    val youtubeMusicEnabled: Boolean = true,
    val lrclibEnabled: Boolean = true,
    val sourcePriority: SourcePriority = SourcePriority.BALANCED,
    val themePreset: ThemePreset = ThemePreset.GHOST_RED,
    // --- Liquid glass & motion, as carried over from BitChord ---
    /** The floating glass surfaces: nav bar, mini player, sheets. */
    val liquidGlassEnabled: Boolean = true,
    /** The travelling glass selection pill's lens refraction. */
    val glassPerformance: Boolean = false,
    /** Turns the sampled blur off and fills glass surfaces solid. */
    val reduceDynamicBlur: Boolean = false,
    /** Strips the springs out of the pill's travel and the screen transitions. */
    val reduceAnimation: Boolean = false,
    val listenBrainzToken: String = "",
    val listenBrainzEnabled: Boolean = false,
    val lastFmApiKey: String = "",
    val lastFmUsername: String = "",
    val lastFmEnabled: Boolean = false,
    val resonanceServerUrl: String = "",
    val resonanceToken: String = "",
    val resonanceEnabled: Boolean = false,
    val connectedYtUrl: String = "",
    val connectedSpotifyUrl: String = "",
    val pendingScrobbles: List<PendingScrobble> = emptyList(),
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val CROSSFADE = intPreferencesKey("crossfade_seconds")
        val GAPLESS = booleanPreferencesKey("gapless_enabled")
        val AUTOMIX = booleanPreferencesKey("automix_enabled")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence_enabled")
        val ENDLESS_RADIO = booleanPreferencesKey("endless_radio_enabled")
        val SPEED = floatPreferencesKey("playback_speed")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val LYRICS_OFFSET = intPreferencesKey("lyrics_offset_ms")
        val LYRICS_SCALE = floatPreferencesKey("lyrics_font_scale")
        val AUDIUS_ENABLED = booleanPreferencesKey("audius_enabled")
        val ITUNES_ENABLED = booleanPreferencesKey("itunes_enabled")
        val DEEZER_ENABLED = booleanPreferencesKey("deezer_enabled")
        val RADIO_BROWSER_ENABLED = booleanPreferencesKey("radio_browser_enabled")
        val ARCHIVE_ENABLED = booleanPreferencesKey("archive_enabled")
        val LRCLIB_ENABLED = booleanPreferencesKey("lrclib_enabled")
        val LB_TOKEN = stringPreferencesKey("listenbrainz_token")
        val LB_ENABLED = booleanPreferencesKey("listenbrainz_enabled")
        val KARAOKE = booleanPreferencesKey("karaoke_mode_enabled")
        val NORMALIZATION = booleanPreferencesKey("normalization_enabled")
        val PREFETCH_NEXT = booleanPreferencesKey("prefetch_next_enabled")
        val YT_MUSIC_ENABLED = booleanPreferencesKey("yt_music_enabled")
        val SOURCE_PRIORITY = stringPreferencesKey("source_priority")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val LIQUID_GLASS = booleanPreferencesKey("liquid_glass_enabled")
        val GLASS_PERFORMANCE = booleanPreferencesKey("glass_performance")
        val REDUCE_DYNAMIC_BLUR = booleanPreferencesKey("reduce_dynamic_blur")
        val REDUCE_ANIMATION = booleanPreferencesKey("reduce_animation")
        val LASTFM_KEY = stringPreferencesKey("lastfm_api_key")
        val LASTFM_USER = stringPreferencesKey("lastfm_username")
        val LASTFM_ENABLED = booleanPreferencesKey("lastfm_enabled")
        val RESONANCE_URL = stringPreferencesKey("resonance_server_url")
        val RESONANCE_TOKEN = stringPreferencesKey("resonance_token")
        val RESONANCE_ENABLED = booleanPreferencesKey("resonance_enabled")
        val CONNECTED_YT = stringPreferencesKey("connected_yt_url")
        val CONNECTED_SPOTIFY = stringPreferencesKey("connected_spotify_url")
        val PENDING_SCROBBLES = stringPreferencesKey("pending_scrobbles_json")

        // User Profile & Music Taste keys
        val PROFILE_NAME = stringPreferencesKey("profile_display_name")
        val PROFILE_HANDLE = stringPreferencesKey("profile_handle")
        val PROFILE_BIO = stringPreferencesKey("profile_bio")
        val PROFILE_AVATAR_URI = stringPreferencesKey("profile_avatar_uri")
        val PROFILE_AVATAR_BADGE = intPreferencesKey("profile_avatar_badge")
        val PROFILE_CATEGORIES = stringPreferencesKey("profile_categories")
        val PROFILE_SINGERS = stringPreferencesKey("profile_singers")
        val PROFILE_LANGUAGES = stringPreferencesKey("profile_languages")
        val PROFILE_AUTO_TUNE = booleanPreferencesKey("profile_auto_tune")
        val PROFILE_EXPLICIT = booleanPreferencesKey("profile_explicit")
        val PROFILE_FULL_LEN = booleanPreferencesKey("profile_prefer_full_len")
    }

    private fun decodeList(raw: String?, fallback: List<String>): List<String> {
        if (raw == null) return fallback
        if (raw.isBlank()) return emptyList()
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) {
            val parsed = runCatching {
                val arr = JSONArray(trimmed)
                buildList {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotBlank()) add(v)
                    }
                }.distinct()
            }.getOrNull()
            if (parsed != null) return parsed
        }
        // Backward-compatible read for legacy "||"-joined preferences
        return raw.split("||").map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }

    private fun encodeList(items: List<String>): String {
        val arr = JSONArray()
        items.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeScrobbles(raw: String?): List<PendingScrobble> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        PendingScrobble(
                            title = o.optString("title"),
                            artist = o.optString("artist"),
                            album = o.optString("album"),
                            listenedAtSec = o.optLong("ts"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeScrobbles(list: List<PendingScrobble>): String {
        val arr = JSONArray()
        list.takeLast(50).forEach { s ->
            arr.put(JSONObject().apply {
                put("title", s.title)
                put("artist", s.artist)
                put("album", s.album)
                put("ts", s.listenedAtSec)
            })
        }
        return arr.toString()
    }

    val settingsFlow: Flow<AudioSettings> = context.gostDataStore.data.map { prefs ->
        val presetName = prefs[Keys.EQ_PRESET] ?: EqPreset.BLOOD_BASS.name
        val preset = runCatching { EqPreset.valueOf(presetName) }.getOrDefault(EqPreset.BLOOD_BASS)
        val rawBands = prefs[Keys.EQ_BANDS]
        val bands = rawBands
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: preset.bandFactors
        val priority = runCatching {
            SourcePriority.valueOf(prefs[Keys.SOURCE_PRIORITY] ?: SourcePriority.BALANCED.name)
        }.getOrDefault(SourcePriority.BALANCED)
        val theme = runCatching {
            ThemePreset.valueOf(prefs[Keys.THEME_PRESET] ?: ThemePreset.GHOST_RED.name)
        }.getOrDefault(ThemePreset.GHOST_RED)

        AudioSettings(
            crossfadeSeconds = prefs[Keys.CROSSFADE] ?: 3,
            gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
            automixEnabled = prefs[Keys.AUTOMIX] ?: false,
            skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
            endlessRadioEnabled = prefs[Keys.ENDLESS_RADIO] ?: true,
            karaokeModeEnabled = prefs[Keys.KARAOKE] ?: false,
            normalizationEnabled = prefs[Keys.NORMALIZATION] ?: false,
            prefetchNextEnabled = prefs[Keys.PREFETCH_NEXT] ?: true,
            playbackSpeed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            eqPreset = preset,
            eqBands = bands,
            bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: preset.bassBoost).coerceIn(0, 1000),
            lyricsOffsetMs = (prefs[Keys.LYRICS_OFFSET] ?: 0).toLong(),
            lyricsFontScale = (prefs[Keys.LYRICS_SCALE] ?: 1.0f).coerceIn(0.8f, 1.5f),
            audiusEnabled = prefs[Keys.AUDIUS_ENABLED] ?: true,
            itunesEnabled = prefs[Keys.ITUNES_ENABLED] ?: true,
            deezerEnabled = prefs[Keys.DEEZER_ENABLED] ?: true,
            radioBrowserEnabled = prefs[Keys.RADIO_BROWSER_ENABLED] ?: true,
            archiveEnabled = prefs[Keys.ARCHIVE_ENABLED] ?: true,
            youtubeMusicEnabled = prefs[Keys.YT_MUSIC_ENABLED] ?: true,
            lrclibEnabled = prefs[Keys.LRCLIB_ENABLED] ?: true,
            sourcePriority = priority,
            themePreset = theme,
            liquidGlassEnabled = prefs[Keys.LIQUID_GLASS] ?: true,
            glassPerformance = prefs[Keys.GLASS_PERFORMANCE] ?: false,
            reduceDynamicBlur = prefs[Keys.REDUCE_DYNAMIC_BLUR] ?: false,
            reduceAnimation = prefs[Keys.REDUCE_ANIMATION] ?: false,
            listenBrainzToken = prefs[Keys.LB_TOKEN] ?: "",
            listenBrainzEnabled = prefs[Keys.LB_ENABLED] ?: false,
            lastFmApiKey = prefs[Keys.LASTFM_KEY] ?: "",
            lastFmUsername = prefs[Keys.LASTFM_USER] ?: "",
            lastFmEnabled = prefs[Keys.LASTFM_ENABLED] ?: false,
            resonanceServerUrl = prefs[Keys.RESONANCE_URL] ?: "",
            resonanceToken = prefs[Keys.RESONANCE_TOKEN] ?: "",
            resonanceEnabled = prefs[Keys.RESONANCE_ENABLED] ?: false,
            connectedYtUrl = prefs[Keys.CONNECTED_YT] ?: "",
            connectedSpotifyUrl = prefs[Keys.CONNECTED_SPOTIFY] ?: "",
            pendingScrobbles = decodeScrobbles(prefs[Keys.PENDING_SCROBBLES]),
        )
    }

    val profileFlow: Flow<UserProfile> = context.gostDataStore.data.map { prefs ->
        val defaults = UserProfile()
        UserProfile(
            displayName = prefs[Keys.PROFILE_NAME] ?: defaults.displayName,
            handle = prefs[Keys.PROFILE_HANDLE] ?: defaults.handle,
            bio = prefs[Keys.PROFILE_BIO] ?: defaults.bio,
            avatarUri = prefs[Keys.PROFILE_AVATAR_URI] ?: "",
            avatarBadgeIndex = prefs[Keys.PROFILE_AVATAR_BADGE] ?: 0,
            categories = decodeList(prefs[Keys.PROFILE_CATEGORIES], defaults.categories),
            favoriteSingers = decodeList(prefs[Keys.PROFILE_SINGERS], defaults.favoriteSingers),
            languages = decodeList(prefs[Keys.PROFILE_LANGUAGES], defaults.languages),
            autoTuneHome = prefs[Keys.PROFILE_AUTO_TUNE] ?: defaults.autoTuneHome,
            includeExplicit = prefs[Keys.PROFILE_EXPLICIT] ?: defaults.includeExplicit,
            preferFullLength = prefs[Keys.PROFILE_FULL_LEN] ?: defaults.preferFullLength,
        )
    }

    suspend fun updateCrossfade(seconds: Int) = context.gostDataStore.edit { it[Keys.CROSSFADE] = seconds.coerceIn(0, 12) }
    suspend fun updateGapless(enabled: Boolean) = context.gostDataStore.edit { it[Keys.GAPLESS] = enabled }
    suspend fun updateAutomix(enabled: Boolean) = context.gostDataStore.edit { it[Keys.AUTOMIX] = enabled }
    suspend fun updateSkipSilence(enabled: Boolean) = context.gostDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    suspend fun updateEndlessRadio(enabled: Boolean) = context.gostDataStore.edit { it[Keys.ENDLESS_RADIO] = enabled }
    suspend fun updateSpeed(speed: Float) = context.gostDataStore.edit { it[Keys.SPEED] = speed.coerceIn(0.5f, 2.0f) }

    suspend fun updateEqPreset(preset: EqPreset) = context.gostDataStore.edit {
        it[Keys.EQ_PRESET] = preset.name
        it[Keys.EQ_BANDS] = preset.bandFactors.joinToString(",")
        it[Keys.BASS_BOOST] = preset.bassBoost
    }

    suspend fun updateEqBand(index: Int, factor: Float, currentBands: List<Float>) {
        val next = currentBands.toMutableList()
        if (index in next.indices) {
            next[index] = factor.coerceIn(-1f, 1f)
            context.gostDataStore.edit { it[Keys.EQ_BANDS] = next.joinToString(",") }
        }
    }

    suspend fun updateBassBoost(strength: Int) = context.gostDataStore.edit { it[Keys.BASS_BOOST] = strength.coerceIn(0, 1000) }
    suspend fun updateLyricsOffset(offsetMs: Long) = context.gostDataStore.edit { it[Keys.LYRICS_OFFSET] = offsetMs.coerceIn(-10000L, 10000L).toInt() }
    suspend fun updateLyricsFontScale(scale: Float) = context.gostDataStore.edit { it[Keys.LYRICS_SCALE] = scale.coerceIn(0.8f, 1.5f) }

    suspend fun updateSourceEnabled(sourceId: String, enabled: Boolean) = context.gostDataStore.edit {
        when (sourceId) {
            "audius" -> it[Keys.AUDIUS_ENABLED] = enabled
            "itunes" -> it[Keys.ITUNES_ENABLED] = enabled
            "deezer" -> it[Keys.DEEZER_ENABLED] = enabled
            "radio_browser" -> it[Keys.RADIO_BROWSER_ENABLED] = enabled
            "archive" -> it[Keys.ARCHIVE_ENABLED] = enabled
            "youtube_music" -> it[Keys.YT_MUSIC_ENABLED] = enabled
            "lrclib" -> it[Keys.LRCLIB_ENABLED] = enabled
        }
    }

    suspend fun updateKaraoke(enabled: Boolean) = context.gostDataStore.edit { it[Keys.KARAOKE] = enabled }
    suspend fun updateNormalization(enabled: Boolean) = context.gostDataStore.edit { it[Keys.NORMALIZATION] = enabled }
    suspend fun updatePrefetchNext(enabled: Boolean) = context.gostDataStore.edit { it[Keys.PREFETCH_NEXT] = enabled }
    suspend fun updateSourcePriority(priority: SourcePriority) = context.gostDataStore.edit { it[Keys.SOURCE_PRIORITY] = priority.name }
    suspend fun updateThemePreset(preset: ThemePreset) = context.gostDataStore.edit { it[Keys.THEME_PRESET] = preset.name }

    suspend fun updateLiquidGlassEnabled(enabled: Boolean) = context.gostDataStore.edit { it[Keys.LIQUID_GLASS] = enabled }
    suspend fun updateGlassPerformance(enabled: Boolean) = context.gostDataStore.edit { it[Keys.GLASS_PERFORMANCE] = enabled }
    suspend fun updateReduceDynamicBlur(enabled: Boolean) = context.gostDataStore.edit { it[Keys.REDUCE_DYNAMIC_BLUR] = enabled }
    suspend fun updateReduceAnimation(enabled: Boolean) = context.gostDataStore.edit { it[Keys.REDUCE_ANIMATION] = enabled }

    suspend fun updateListenBrainz(token: String, enabled: Boolean) = context.gostDataStore.edit {
        val clean = UrlSafety.stripLineBreaks(token)
        it[Keys.LB_TOKEN] = clean
        it[Keys.LB_ENABLED] = enabled && clean.isNotBlank()
    }

    suspend fun updateLastFm(apiKey: String, username: String, enabled: Boolean) = context.gostDataStore.edit {
        val cleanKey = UrlSafety.stripLineBreaks(apiKey)
        it[Keys.LASTFM_KEY] = cleanKey
        it[Keys.LASTFM_USER] = UrlSafety.stripLineBreaks(username)
        it[Keys.LASTFM_ENABLED] = enabled && cleanKey.isNotBlank()
    }

    suspend fun updateResonance(url: String, token: String, enabled: Boolean) = context.gostDataStore.edit {
        val cleanUrl = UrlSafety.stripLineBreaks(url).trimEnd('/')
        it[Keys.RESONANCE_URL] = cleanUrl
        it[Keys.RESONANCE_TOKEN] = UrlSafety.stripLineBreaks(token)
        it[Keys.RESONANCE_ENABLED] = enabled && UrlSafety.isValidPublicHttpsSyntax(cleanUrl)
    }

    suspend fun updateConnectedYtUrl(url: String) = context.gostDataStore.edit { it[Keys.CONNECTED_YT] = UrlSafety.stripLineBreaks(url) }
    suspend fun updateConnectedSpotifyUrl(url: String) = context.gostDataStore.edit { it[Keys.CONNECTED_SPOTIFY] = UrlSafety.stripLineBreaks(url) }

    suspend fun enqueuePendingScrobble(scrobble: PendingScrobble) = context.gostDataStore.edit { prefs ->
        val current = decodeScrobbles(prefs[Keys.PENDING_SCROBBLES])
        prefs[Keys.PENDING_SCROBBLES] = encodeScrobbles(current + scrobble)
    }

    suspend fun replacePendingScrobbles(remaining: List<PendingScrobble>) = context.gostDataStore.edit { prefs ->
        prefs[Keys.PENDING_SCROBBLES] = encodeScrobbles(remaining)
    }

    suspend fun updateProfileMeta(name: String, handle: String, bio: String) = context.gostDataStore.edit {
        it[Keys.PROFILE_NAME] = name.trim().ifBlank { "Ghost Listener" }
        it[Keys.PROFILE_HANDLE] = handle.trim().ifBlank { "@gostmusic" }
        it[Keys.PROFILE_BIO] = bio.trim()
    }

    suspend fun updateProfileAvatar(uri: String) = context.gostDataStore.edit {
        val clean = uri.trim()
        it[Keys.PROFILE_AVATAR_URI] = if (clean.isBlank() || UrlSafety.isSafeAvatarUri(clean)) clean else ""
    }

    suspend fun updateProfileBadge(index: Int) = context.gostDataStore.edit {
        it[Keys.PROFILE_AVATAR_BADGE] = index
    }

    suspend fun updateProfileCategories(items: List<String>) = context.gostDataStore.edit {
        it[Keys.PROFILE_CATEGORIES] = encodeList(items)
    }

    suspend fun updateProfileSingers(items: List<String>) = context.gostDataStore.edit {
        it[Keys.PROFILE_SINGERS] = encodeList(items)
    }

    suspend fun updateProfileLanguages(items: List<String>) = context.gostDataStore.edit {
        it[Keys.PROFILE_LANGUAGES] = encodeList(items)
    }

    suspend fun updateProfileAutoTune(enabled: Boolean) = context.gostDataStore.edit { it[Keys.PROFILE_AUTO_TUNE] = enabled }
    suspend fun updateProfileExplicit(enabled: Boolean) = context.gostDataStore.edit { it[Keys.PROFILE_EXPLICIT] = enabled }
    suspend fun updateProfilePreferFullLength(enabled: Boolean) = context.gostDataStore.edit { it[Keys.PROFILE_FULL_LEN] = enabled }

    suspend fun resetProfile() = context.gostDataStore.edit {
        val d = UserProfile()
        it[Keys.PROFILE_NAME] = d.displayName
        it[Keys.PROFILE_HANDLE] = d.handle
        it[Keys.PROFILE_BIO] = d.bio
        it[Keys.PROFILE_AVATAR_URI] = ""
        it[Keys.PROFILE_AVATAR_BADGE] = 0
        it[Keys.PROFILE_CATEGORIES] = encodeList(d.categories)
        it[Keys.PROFILE_SINGERS] = encodeList(d.favoriteSingers)
        it[Keys.PROFILE_LANGUAGES] = encodeList(d.languages)
        it[Keys.PROFILE_AUTO_TUNE] = d.autoTuneHome
        it[Keys.PROFILE_EXPLICIT] = d.includeExplicit
        it[Keys.PROFILE_FULL_LEN] = d.preferFullLength
    }
}
