package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.AudioSettings
import com.example.data.local.GostDao
import com.example.data.local.HistoryEntity
import com.example.data.local.PlayEventEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackEntity
import com.example.data.local.WeeklyTrackCount
import com.example.data.model.AudioSource
import com.example.data.model.HistoryItem
import com.example.data.model.ImportStatus
import com.example.data.model.LyricsResult
import com.example.data.model.PendingScrobble
import com.example.data.model.Playlist
import com.example.data.model.SourceHealth
import com.example.data.model.SourcePriority
import com.example.data.model.ThemePreset
import com.example.data.model.Track
import com.example.data.model.UserProfile
import com.example.data.remote.MultiSourceClient
import com.example.data.remote.UrlSafety
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.util.UUID

class MusicRepository(
    private val context: Context,
    private val dao: GostDao,
    private val prefs: PreferencesRepository,
    private val client: MultiSourceClient,
) {
    private val downloadDir: File by lazy {
        File(context.filesDir, "offline_audio").apply { mkdirs() }
    }

    private val avatarDir: File by lazy {
        File(context.filesDir, "avatars").apply { mkdirs() }
    }

    val settingsFlow: Flow<AudioSettings> = prefs.settingsFlow
    val profileFlow: Flow<UserProfile> = prefs.profileFlow

    val likedTracksFlow: Flow<List<Track>> = dao.observeLikedTracks().map { list -> list.map { it.toDomain() } }
    val likedIdsFlow: Flow<Set<String>> = dao.observeLikedIds().map { it.toSet() }
    val offlineTracksFlow: Flow<List<Track>> = dao.observeOfflineTracks().map { list -> list.map { it.toDomain() } }
    val localTracksFlow: Flow<List<Track>> = dao.observeLocalTracks().map { list -> list.map { it.toDomain() } }
    val allTracksFlow: Flow<List<Track>> = dao.observeAllTracks().map { list -> list.map { it.toDomain() } }
    val playlistsFlow: Flow<List<Playlist>> = dao.observePlaylists().map { list -> list.map { it.toDomain() } }
    val historyFlow: Flow<List<HistoryItem>> = dao.observeHistory().map { list -> list.map { it.toDomain() } }
    val totalScrobblesFlow: Flow<Int> = dao.observeTotalScrobbles()

    fun observeWeeklyPlayCounts(sinceMs: Long): Flow<Map<String, Int>> =
        dao.observeWeeklyPlayCounts(sinceMs).map { rows: List<WeeklyTrackCount> ->
            rows.associate { it.trackId to it.weeklyPlays }
        }

    fun observeWeeklyPlayTotal(sinceMs: Long): Flow<Int> =
        dao.observeWeeklyPlayTotal(sinceMs)

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        dao.observePlaylistTracks(playlistId).map { list -> list.map { it.toDomain() } }

    suspend fun loadHomeFeeds(settings: AudioSettings): Pair<List<Track>, List<Track>> = coroutineScope {
        val audiusDeferred = async {
            if (settings.audiusEnabled) client.fetchAudiusTrending(16) else emptyList()
        }
        val itunesDeferred = async {
            if (settings.itunesEnabled) client.fetchItunesTrending(16) else emptyList()
        }
        val audius = audiusDeferred.await()
        val itunes = itunesDeferred.await()
        mergeLocalFlags(audius) to mergeLocalFlags(itunes)
    }

    suspend fun loadLiveRadioStations(settings: AudioSettings): List<Track> {
        if (!settings.radioBrowserEnabled) return emptyList()
        return mergeLocalFlags(client.fetchRadioTopStations(14))
    }

    suspend fun loadDeezerCharts(settings: AudioSettings): List<Track> {
        if (!settings.deezerEnabled) return emptyList()
        return mergeLocalFlags(client.fetchDeezerChart(16))
    }

    suspend fun fetchArtistTopTracks(artistName: String, settings: AudioSettings): List<Track> = coroutineScope {
        val audiusDef = async { if (settings.audiusEnabled) client.searchAudius(artistName, 8) else emptyList() }
        val deezerDef = async { if (settings.deezerEnabled) client.fetchDeezerArtistTopTracks(artistName, 12) else emptyList() }
        val itunesDef = async { if (settings.itunesEnabled) client.searchItunes(artistName, 10) else emptyList() }
        mergeLocalFlags((audiusDef.await() + deezerDef.await() + itunesDef.await()).distinctBy { it.id })
    }

    suspend fun searchTracks(
        query: String,
        settings: AudioSettings,
        includeAudius: Boolean,
        includeItunes: Boolean,
        includeDeezer: Boolean = false,
        includeRadio: Boolean = false,
        includeArchive: Boolean = false,
    ): List<Track> = coroutineScope {
        val clean = query.trim()
        if (clean.isBlank()) return@coroutineScope emptyList()
        val audiusDeferred = async {
            if (includeAudius && settings.audiusEnabled) client.searchAudius(clean, 15) else emptyList()
        }
        val deezerDeferred = async {
            if (includeDeezer && settings.deezerEnabled) client.searchDeezer(clean, 15) else emptyList()
        }
        val itunesDeferred = async {
            if (includeItunes && settings.itunesEnabled) client.searchItunes(clean, 20) else emptyList()
        }
        val radioDeferred = async {
            if (includeRadio && settings.radioBrowserEnabled) client.searchRadioStations(clean, 12) else emptyList()
        }
        val archiveDeferred = async {
            if (includeArchive && settings.archiveEnabled) client.searchArchiveAudio(clean, 6) else emptyList()
        }
        val audiusList = audiusDeferred.await()
        val deezerList = deezerDeferred.await()
        val itunesList = itunesDeferred.await()
        val radioList = radioDeferred.await()
        val archiveList = archiveDeferred.await()
        val combined = when (settings.sourcePriority) {
            SourcePriority.ITUNES_FIRST -> itunesList + deezerList + audiusList + archiveList + radioList
            SourcePriority.DEEZER_FIRST -> deezerList + audiusList + itunesList + archiveList + radioList
            SourcePriority.AUDIUS_FIRST -> audiusList + archiveList + deezerList + itunesList + radioList
            SourcePriority.BALANCED -> audiusList + deezerList + itunesList + archiveList + radioList
        }
        mergeLocalFlags(combined)
    }

    suspend fun findAlternateSources(track: Track): List<Track> =
        mergeLocalFlags(client.findAlternateAudioSources(track))

    suspend fun pingAllSources(): Map<String, SourceHealth> = coroutineScope {
        val ids = listOf("audius", "deezer", "radio_browser", "archive", "itunes", "youtube_music", "lrclib", "local")
        ids.map { id -> async { client.pingSource(id) } }.awaitAll().associateBy { it.id }
    }

    suspend fun pingResonanceServer(url: String): SourceHealth = client.pingCustomEndpoint(url)
    suspend fun testLastFm(apiKey: String, username: String): Boolean = client.testLastFmApiKey(apiKey, username)
    suspend fun prefetchTrackStream(track: Track) {
        if (track.source == AudioSource.RADIO) return
        if (track.streamUrl.startsWith("https://") && !track.isOfflineAvailable) {
            client.prefetchStreamHeader(track.streamUrl)
        }
    }

    suspend fun findRadioRecommendations(seed: Track, settings: AudioSettings): List<Track> = coroutineScope {
        val query = seed.genre.ifBlank { seed.artist }.ifBlank { "dark synth" }
        val audiusDef = async { if (settings.audiusEnabled) client.searchAudius(query, 8) else emptyList() }
        val deezerDef = async { if (settings.deezerEnabled) client.searchDeezer(seed.artist.ifBlank { query }, 6) else emptyList() }
        val itunesDef = async { if (settings.itunesEnabled) client.searchItunes(seed.artist.ifBlank { query }, 8) else emptyList() }
        val combined = (audiusDef.await() + deezerDef.await() + itunesDef.await())
            .filterNot { it.id == seed.id }
            .distinctBy { it.id }
            .take(12)
        mergeLocalFlags(combined)
    }

    suspend fun fetchPersonalizedFeed(
        profile: UserProfile,
        settings: AudioSettings,
    ): List<Track> = coroutineScope {
        val rawQueries = buildList {
            profile.favoriteSingers.take(2).forEach { singer ->
                if (singer.isNotBlank()) add(singer.trim())
            }
            val lang0 = profile.languages.firstOrNull().orEmpty().trim()
            val cat0 = profile.categories.firstOrNull().orEmpty().trim()
            val combo1 = listOf(lang0, cat0).filter { it.isNotBlank() }.joinToString(" ")
            if (combo1.isNotBlank()) add(combo1)

            val lang1 = (profile.languages.getOrNull(1) ?: lang0).trim()
            val cat1 = (profile.categories.getOrNull(1) ?: cat0).trim()
            val combo2 = listOf(lang1, cat1).filter { it.isNotBlank() }.joinToString(" ")
            if (combo2.isNotBlank()) add(combo2)

            if (isEmpty()) add("trending music")
        }.distinct().take(4)

        val deferredResults = rawQueries.map { q ->
            async {
                val audiusDeferred = async {
                    if (settings.audiusEnabled) client.searchAudius(q, 6) else emptyList()
                }
                val itunesDeferred = async {
                    if (settings.itunesEnabled) client.searchItunes(q, 8) else emptyList()
                }
                val audius = audiusDeferred.await()
                val itunes = itunesDeferred.await()
                if (profile.preferFullLength) audius + itunes else itunes + audius
            }
        }

        val combined = deferredResults.awaitAll().flatten()
            .distinctBy { it.id }
            .filter { track ->
                if (profile.includeExplicit) {
                    true
                } else {
                    val lower = "${track.title} ${track.album}".lowercase()
                    !lower.contains("explicit") && !lower.contains("[e]")
                }
            }

        val ordered = if (profile.preferFullLength) {
            combined.sortedByDescending { it.source.isFullLength }
        } else {
            combined
        }

        mergeLocalFlags(ordered.take(20))
    }

    suspend fun fetchLyrics(track: Track, settings: AudioSettings, forceRefresh: Boolean = false): LyricsResult {
        if (!settings.lrclibEnabled) {
            return LyricsResult(track.id, "Disabled", false)
        }
        return client.fetchLyrics(track, forceRefresh = forceRefresh)
    }

    suspend fun toggleLike(track: Track): Track {
        val existing = dao.getTrackById(track.id)
        val nextLiked = !(existing?.isLiked ?: track.isLiked)
        val updated = track.copy(isLiked = nextLiked, localPath = existing?.localPath ?: track.localPath)
        dao.upsertTrack(TrackEntity.fromDomain(updated))
        return updated
    }

    /**
     * Runs on [Dispatchers.IO]: besides the Room writes it can issue up to 51 blocking HTTP POSTs
     * (one scrobble plus a pending-queue flush), and callers such as `GostViewModel.onTrackStarted`
     * invoke it straight from `viewModelScope`, which is the main dispatcher.
     */
    suspend fun recordPlay(track: Track, settings: AudioSettings) {
        withContext(Dispatchers.IO) {
            val existing = dao.getTrackById(track.id)
            val merged = track.copy(
                isLiked = existing?.isLiked ?: track.isLiked,
                localPath = existing?.localPath ?: track.localPath,
            )
            dao.upsertTrack(TrackEntity.fromDomain(merged))
            val hist = dao.getHistoryEntry(track.id)
            val now = System.currentTimeMillis()
            dao.upsertHistory(
                HistoryEntity(
                    trackId = track.id,
                    playedAt = now,
                    playCount = (hist?.playCount ?: 0) + 1,
                )
            )
            dao.insertPlayEvent(
                PlayEventEntity(
                    trackId = track.id,
                    playedAt = now,
                )
            )
            if (settings.listenBrainzEnabled && settings.listenBrainzToken.isNotBlank()) {
                val ok = client.submitListenBrainzScrobble(settings.listenBrainzToken, merged)
                if (!ok) {
                    prefs.enqueuePendingScrobble(
                        PendingScrobble(
                            title = merged.title,
                            artist = merged.artist,
                            album = merged.album,
                        )
                    )
                } else if (settings.pendingScrobbles.isNotEmpty()) {
                    flushPendingScrobbles(settings)
                }
            }
        }
    }

    suspend fun flushPendingScrobbles(settings: AudioSettings): Int {
        if (!settings.listenBrainzEnabled || settings.listenBrainzToken.isBlank()) return 0
        val pending = settings.pendingScrobbles
        if (pending.isEmpty()) return 0
        // Each retry is a blocking HTTP POST, and the queue holds up to 50 entries.
        return withContext(Dispatchers.IO) {
            val remaining = mutableListOf<PendingScrobble>()
            var sent = 0
            for (item in pending) {
                val ok = client.submitListenBrainzRaw(
                    token = settings.listenBrainzToken,
                    artist = item.artist,
                    title = item.title,
                    album = item.album,
                    listenedAtSec = item.listenedAtSec,
                )
                if (ok) sent++ else remaining.add(item)
            }
            prefs.replacePendingScrobbles(remaining)
            sent
        }
    }

    private fun isInsideDownloadDir(path: String): Boolean {
        return runCatching {
            val base = downloadDir.canonicalPath + File.separator
            File(path).canonicalPath.startsWith(base)
        }.getOrDefault(false)
    }

    suspend fun downloadTrackOffline(track: Track): Result<Track> = withContext(Dispatchers.IO) {
        if (track.source == AudioSource.LOCAL) return@withContext Result.success(track)
        if (track.source == AudioSource.RADIO) {
            return@withContext Result.failure(IllegalStateException("Live radio streams cannot be saved offline"))
        }
        val initialUrl = track.streamUrl.trim()
        if (!UrlSafety.isPublicHttpsUrl(initialUrl)) {
            return@withContext Result.failure(IllegalStateException("Audio URL must be a public HTTPS stream"))
        }

        val ext = if (track.codec.equals("MP3", ignoreCase = true)) "mp3" else "m4a"
        val safeBase = track.id.replace(Regex("[^A-Za-z0-9_]"), "_").take(80).ifBlank { "track" }
        val file = File(downloadDir, "$safeBase.$ext")
        val tempFile = File(downloadDir, "$safeBase.$ext.part")
        if (!isInsideDownloadDir(file.path) || !isInsideDownloadDir(tempFile.path)) {
            return@withContext Result.failure(IllegalStateException("Invalid offline destination path"))
        }

        val maxBytes = 50L * 1024L * 1024L
        val noRedirectClient = client.httpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        runCatching {
            var currentUrl = initialUrl
            var response: okhttp3.Response? = null
            for (hop in 0..3) {
                if (!UrlSafety.isPublicHttpsUrl(currentUrl)) {
                    error("Redirect target is not a public HTTPS address")
                }
                val request = Request.Builder()
                    .url(currentUrl)
                    .header("User-Agent", "GostMusic/1.1")
                    .build()
                val resp = noRedirectClient.newCall(request).execute()
                if (resp.isRedirect) {
                    val location = resp.header("Location").orEmpty()
                    val resolved = resp.request.url.resolve(location)?.toString().orEmpty()
                    resp.close()
                    if (resolved.isBlank()) error("Invalid audio redirect")
                    currentUrl = resolved
                    continue
                }
                response = resp
                break
            }
            val finalResp = response ?: error("Too many audio redirects")
            finalResp.use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty audio response")
                if (body.contentLength() > maxBytes) error("Audio file exceeds 50 MB offline limit")
                tempFile.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) error("Audio file exceeds 50 MB offline limit")
                            out.write(buffer, 0, read)
                        }
                    }
                }
            }
            if (file.exists()) file.delete()
            if (!tempFile.renameTo(file)) {
                tempFile.copyTo(file, overwrite = true)
                tempFile.delete()
            }
            val existing = dao.getTrackById(track.id)
            val saved = track.copy(
                localPath = file.absolutePath,
                isLiked = existing?.isLiked ?: track.isLiked,
            )
            dao.upsertTrack(TrackEntity.fromDomain(saved))
            saved
        }.onFailure {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun removeOfflineCopy(track: Track): Track = withContext(Dispatchers.IO) {
        if (track.source != AudioSource.LOCAL && !track.localPath.isNullOrBlank()) {
            if (isInsideDownloadDir(track.localPath)) {
                runCatching { File(track.localPath).delete() }
            }
            dao.updateLocalPath(track.id, null)
        }
        track.copy(localPath = if (track.source == AudioSource.LOCAL) track.localPath else null)
    }

    fun getOfflineCacheSizeBytes(): Long =
        downloadDir.listFiles()?.sumOf { it.length() } ?: 0L

    suspend fun clearOfflineCache() = withContext(Dispatchers.IO) {
        downloadDir.listFiles()?.forEach { runCatching { it.delete() } }
        dao.clearAllDownloadedPaths()
    }

    suspend fun createPlaylist(name: String, description: String = "", origin: String = "Gost Music"): Playlist {
        val entity = PlaylistEntity(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "Untitled Mix" },
            description = description.trim(),
            origin = origin,
            artworkUrl = "",
            sourceUrl = "",
        )
        dao.insertPlaylist(entity)
        return Playlist(entity.id, entity.name, entity.description, entity.origin, entity.artworkUrl, 0, entity.createdAt, "")
    }

    suspend fun renamePlaylist(playlistId: String, name: String, description: String) {
        val cleanName = name.trim().ifBlank { return }
        dao.updatePlaylistMeta(playlistId, cleanName, description.trim())
    }

    suspend fun duplicatePlaylist(playlist: Playlist): Playlist {
        val newId = "pl_${UUID.randomUUID().toString().take(8)}"
        val newName = "${playlist.name} (Copy)"
        val entity = PlaylistEntity(
            id = newId,
            name = newName,
            description = playlist.description,
            origin = "Gost Music",
            artworkUrl = playlist.artworkUrl,
            sourceUrl = "",
        )
        dao.insertPlaylist(entity)
        val existingTracks = dao.getPlaylistTracksOnce(playlist.id)
        if (existingTracks.isNotEmpty()) {
            dao.replacePlaylistTracks(newId, existingTracks)
        }
        return Playlist(entity.id, entity.name, entity.description, entity.origin, entity.artworkUrl, existingTracks.size, entity.createdAt, "")
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylistWithTracks(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        val existing = dao.getTrackById(track.id)
        val merged = track.copy(
            isLiked = existing?.isLiked ?: track.isLiked,
            localPath = existing?.localPath ?: track.localPath,
        )
        dao.upsertTrack(TrackEntity.fromDomain(merged))
        val pos = dao.nextPlaylistPosition(playlistId)
        dao.insertPlaylistTrack(PlaylistTrackCrossRef(playlistId, track.id, pos))
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun replaceTrackInPlaylist(playlistId: String, oldTrackId: String, newTrack: Track) {
        val current = dao.getPlaylistTracksOnce(playlistId).map { it.toDomain() }
        val mergedNew = mergeLocalFlags(listOf(newTrack)).first()
        val updated = current.map { if (it.id == oldTrackId) mergedNew else it }
        dao.replacePlaylistTracks(playlistId, updated.map { TrackEntity.fromDomain(it) })
    }

    /**
     * Swaps a track for another source's variant in *every* playlist that references it. Switching
     * source only for the open playlist used to leave the broken/unavailable track behind in the
     * user's other playlists.
     */
    suspend fun replaceTrackInAllPlaylists(oldTrackId: String, newTrack: Track): Int {
        val playlistIds = dao.getPlaylistIdsContaining(oldTrackId)
        playlistIds.forEach { replaceTrackInPlaylist(it, oldTrackId, newTrack) }
        return playlistIds.size
    }

    suspend fun exportPlaylistJson(playlist: Playlist): String {
        val tracks = dao.getPlaylistTracksOnce(playlist.id).map { it.toDomain() }
        return PlaylistParser.exportToJson(playlist.name, tracks)
    }

    suspend fun exportPlaylistM3u(playlist: Playlist): String {
        val tracks = dao.getPlaylistTracksOnce(playlist.id).map { it.toDomain() }
        return PlaylistParser.exportToM3u(playlist.name, tracks)
    }

    suspend fun exportLibraryBackupJson(
        playlists: List<Playlist>,
        likedTracks: List<Track>,
    ): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "Gost Music")
        root.put("exportedAt", System.currentTimeMillis())
        val likedArr = JSONArray()
        likedTracks.forEach { t ->
            likedArr.put(JSONObject().apply {
                put("title", t.title)
                put("artist", t.artist)
                put("album", t.album)
                put("source", t.source.name)
            })
        }
        root.put("liked", likedArr)
        val plArr = JSONArray()
        playlists.forEach { pl ->
            val tracks = dao.getPlaylistTracksOnce(pl.id).map { it.toDomain() }
            val tArr = JSONArray()
            tracks.forEach { t ->
                tArr.put(JSONObject().apply {
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("source", t.source.name)
                })
            }
            plArr.put(JSONObject().apply {
                put("name", pl.name)
                put("origin", pl.origin)
                put("sourceUrl", pl.sourceUrl)
                put("tracks", tArr)
            })
        }
        root.put("playlists", plArr)
        root.toString(2)
    }

    suspend fun importLocalAudioUris(uris: List<Uri>): List<Track> = withContext(Dispatchers.IO) {
        val imported = mutableListOf<Track>()
        for (uri in uris) {
            if (!uri.scheme.equals("content", ignoreCase = true)) continue
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val retriever = MediaMetadataRetriever()
            val (title, artist, album, durationMs) = runCatching {
                retriever.setDataSource(context, uri)
                val t = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }
                    ?: getFileName(uri).substringBeforeLast('.')
                val a = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }
                    ?: "Local Artist"
                val al = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                listOf(t, a, al, d.toString())
            }.getOrDefault(listOf(getFileName(uri).substringBeforeLast('.'), "Local Artist", "", "0"))
            runCatching { retriever.release() }

            val ext = getFileName(uri).substringAfterLast('.', "AUDIO").uppercase().take(4)
            val track = Track(
                id = "local_${uri.toString().hashCode().toUInt()}",
                title = title,
                artist = artist,
                album = album,
                streamUrl = uri.toString(),
                localPath = uri.toString(),
                durationMs = durationMs.toLongOrNull() ?: 0L,
                source = AudioSource.LOCAL,
                codec = ext,
                bitrateKbps = 0,
            )
            dao.upsertTrack(TrackEntity.fromDomain(track))
            imported.add(track)
        }
        imported
    }

    suspend fun importFromSpotifyUrl(
        url: String,
        customName: String,
        settings: AudioSettings,
        onProgress: (ImportStatus) -> Unit,
    ) {
        onProgress(ImportStatus(isImporting = true, message = "Reading Spotify playlist metadata..."))
        val (fetchedName, pairs) = client.fetchSpotifyPublicPlaylist(url)
        if (pairs.isEmpty()) {
            onProgress(
                ImportStatus(
                    error = "Could not load tracks from that link. Make sure the playlist is public, or import its Exportify CSV / track list instead."
                )
            )
            return
        }
        val playlistName = customName.trim().ifBlank { fetchedName.ifBlank { "Spotify Import" } }
        matchAndSavePlaylist(
            existingPlaylistId = null,
            name = playlistName,
            origin = "Spotify",
            sourceUrl = url.trim(),
            pairs = pairs,
            settings = settings,
            onProgress = onProgress,
        )
    }

    suspend fun importFromYouTubeUrl(
        url: String,
        customName: String,
        settings: AudioSettings,
        onProgress: (ImportStatus) -> Unit,
    ) {
        onProgress(ImportStatus(isImporting = true, message = "Reading YouTube Music playlist metadata..."))
        val (fetchedName, pairs) = client.fetchYouTubePublicPlaylist(url)
        if (pairs.isEmpty()) {
            onProgress(
                ImportStatus(
                    error = "Could not load tracks from that YouTube link. Make sure the playlist is public, or import its CSV/M3U track list."
                )
            )
            return
        }
        prefs.updateConnectedYtUrl(url)
        val playlistName = customName.trim().ifBlank { fetchedName.ifBlank { "YouTube Music Import" } }
        matchAndSavePlaylist(
            existingPlaylistId = null,
            name = playlistName,
            origin = "YouTube Music",
            sourceUrl = url.trim(),
            pairs = pairs,
            settings = settings,
            onProgress = onProgress,
        )
    }

    suspend fun importFromDeezerUrl(
        url: String,
        customName: String,
        settings: AudioSettings,
        onProgress: (ImportStatus) -> Unit,
    ) {
        onProgress(ImportStatus(isImporting = true, message = "Reading Deezer public playlist/album..."))
        val (fetchedName, pairs) = client.fetchDeezerPublicCollection(url)
        if (pairs.isEmpty()) {
            onProgress(
                ImportStatus(
                    error = "Could not load tracks from that Deezer link. Make sure it's a public playlist or album URL."
                )
            )
            return
        }
        val playlistName = customName.trim().ifBlank { fetchedName.ifBlank { "Deezer Import" } }
        matchAndSavePlaylist(
            existingPlaylistId = null,
            name = playlistName,
            origin = "Deezer",
            sourceUrl = url.trim(),
            pairs = pairs,
            settings = settings,
            onProgress = onProgress,
        )
    }

    suspend fun resyncSpotifyPlaylist(
        playlist: Playlist,
        settings: AudioSettings,
        onProgress: (ImportStatus) -> Unit,
    ): Boolean {
        if (playlist.sourceUrl.isBlank()) return false
        val isYt = playlist.sourceUrl.contains("youtube", ignoreCase = true) ||
            playlist.sourceUrl.contains("youtu.be", ignoreCase = true) ||
            playlist.origin.contains("YouTube", ignoreCase = true)
        val isDeezer = playlist.sourceUrl.contains("deezer.com", ignoreCase = true) ||
            playlist.origin.equals("Deezer", ignoreCase = true)
        val label = when {
            isYt -> "YouTube Music"
            isDeezer -> "Deezer"
            else -> "Spotify"
        }
        onProgress(ImportStatus(isImporting = true, message = "Re-syncing \"${playlist.name}\" from $label..."))
        val (_, pairs) = when {
            isYt -> client.fetchYouTubePublicPlaylist(playlist.sourceUrl)
            isDeezer -> client.fetchDeezerPublicCollection(playlist.sourceUrl)
            else -> client.fetchSpotifyPublicPlaylist(playlist.sourceUrl)
        }
        if (pairs.isEmpty()) {
            onProgress(ImportStatus(error = "Could not refresh playlist from $label link."))
            return false
        }
        matchAndSavePlaylist(
            existingPlaylistId = playlist.id,
            name = playlist.name,
            origin = label,
            sourceUrl = playlist.sourceUrl,
            pairs = pairs,
            settings = settings,
            onProgress = onProgress,
        )
        return true
    }

    suspend fun importFromRawContent(
        rawContent: String,
        fileNameHint: String,
        customName: String,
        settings: AudioSettings,
        onProgress: (ImportStatus) -> Unit,
    ) {
        onProgress(ImportStatus(isImporting = true, message = "Parsing track list..."))
        val pairs = PlaylistParser.parseTrackQueries(rawContent, fileNameHint)
        if (pairs.isEmpty()) {
            onProgress(ImportStatus(error = "No tracks detected. Use Spotify CSV, M3U, JSON, or 'Artist - Title' lines."))
            return
        }
        val inferredName = customName.trim().ifBlank {
            fileNameHint.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
                .ifBlank { "Imported Playlist" }
        }
        matchAndSavePlaylist(
            existingPlaylistId = null,
            name = inferredName,
            origin = if (fileNameHint.isNotBlank()) fileNameHint.substringAfterLast('.').uppercase() else "Text Import",
            sourceUrl = "",
            pairs = pairs,
            settings = settings,
            onProgress = onProgress,
        )
    }

    private suspend fun matchAndSavePlaylist(
        existingPlaylistId: String?,
        name: String,
        origin: String,
        sourceUrl: String,
        pairs: List<Pair<String, String>>,
        settings: AudioSettings,
        onProgress: (ImportStatus) -> Unit,
    ) {
        // Imported playlists are capped so a 2,000-track list can't issue thousands of lookups;
        // the cap is reported to the user below instead of silently dropping tracks.
        val capped = pairs.take(MAX_IMPORT_TRACKS)
        val skippedCount = pairs.size - capped.size
        if (skippedCount > 0) {
            onProgress(
                ImportStatus(
                    isImporting = true,
                    message = "Matched first ${capped.size} tracks — $skippedCount skipped (limit $MAX_IMPORT_TRACKS per import)",
                    matchedCount = 0,
                    totalCount = capped.size,
                )
            )
        }
        val matched = mutableListOf<Track>()

        // Match in fast concurrent batches of 4 to stay super snappy while respecting API limits
        capped.chunked(4).forEachIndexed { batchIdx, chunk ->
            val resolvedChunk = coroutineScope {
                chunk.map { (title, artist) ->
                    async {
                        val q = "$artist $title".trim()
                        val candidate = when (settings.sourcePriority) {
                            SourcePriority.AUDIUS_FIRST -> (
                                if (settings.audiusEnabled) client.searchAudius(q, 1).firstOrNull() else null
                                ) ?: (if (settings.deezerEnabled) client.searchDeezer(q, 1).firstOrNull() else null)
                                ?: if (settings.itunesEnabled) client.searchItunes(q, 1).firstOrNull() else null
                            SourcePriority.DEEZER_FIRST -> (
                                if (settings.deezerEnabled) client.searchDeezer(q, 1).firstOrNull() else null
                                ) ?: (if (settings.audiusEnabled) client.searchAudius(q, 1).firstOrNull() else null)
                                ?: if (settings.itunesEnabled) client.searchItunes(q, 1).firstOrNull() else null
                            else -> (
                                if (settings.itunesEnabled) client.searchItunes(q, 1).firstOrNull() else null
                                ) ?: (if (settings.deezerEnabled) client.searchDeezer(q, 1).firstOrNull() else null)
                                ?: if (settings.audiusEnabled) client.searchAudius(q, 1).firstOrNull() else null
                        }
                        candidate ?: Track(
                            id = "import_${(title + artist).hashCode().toUInt()}",
                            title = title,
                            artist = artist.ifBlank { "Unknown Artist" },
                            source = AudioSource.IMPORTED,
                            codec = "UNMATCHED",
                            bitrateKbps = 0,
                        )
                    }
                }.awaitAll()
            }
            matched.addAll(resolvedChunk)
            onProgress(
                ImportStatus(
                    isImporting = true,
                    message = "Matched ${matched.size}/${capped.size} tracks...",
                    matchedCount = matched.size,
                    totalCount = capped.size,
                )
            )
        }

        val merged = mergeLocalFlags(matched)
        val art = merged.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
        val plId = existingPlaylistId ?: "pl_${UUID.randomUUID().toString().take(8)}"
        // On resync, preserve the user's renamed title/description and original createdAt
        // instead of clobbering them with the import-generated metadata.
        val existing = existingPlaylistId?.let { dao.getPlaylistById(it) }
        dao.insertPlaylist(
            PlaylistEntity(
                id = plId,
                name = existing?.name ?: name,
                description = existing?.description
                    ?: "Imported ${merged.size} tracks via $origin • Matched to open audio",
                origin = origin,
                artworkUrl = art,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                sourceUrl = sourceUrl,
            )
        )
        dao.replacePlaylistTracks(plId, merged.map { TrackEntity.fromDomain(it) })

        val playableCount = merged.count { it.streamUrl.isNotBlank() }
        val skippedSuffix = if (skippedCount > 0) " · $skippedCount over the $MAX_IMPORT_TRACKS-track limit" else ""
        onProgress(
            ImportStatus(
                isImporting = false,
                message = "Synced \"$name\" ($playableCount/${merged.size} playable audio tracks$skippedSuffix)",
                matchedCount = playableCount,
                totalCount = merged.size,
                createdPlaylistName = name,
            )
        )
    }

    private companion object {
        /** Per-import track cap: keeps a huge playlist from issuing thousands of provider lookups. */
        const val MAX_IMPORT_TRACKS = 40
    }

    // Single batch SQL query instead of N+1 per-track lookups
    private suspend fun mergeLocalFlags(remoteTracks: List<Track>): List<Track> {
        if (remoteTracks.isEmpty()) return emptyList()
        val ids = remoteTracks.map { it.id }.distinct()
        val localMap = dao.getTracksByIds(ids).associateBy { it.id }
        return remoteTracks.map { t ->
            val local = localMap[t.id]
            if (local != null) t.copy(isLiked = local.isLiked, localPath = local.localPath) else t
        }
    }

    private fun getFileName(uri: Uri): String {
        val cursor = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        }.getOrNull()
        cursor?.use {
            if (it.moveToFirst()) {
                val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return it.getString(idx) ?: "audio"
            }
        }
        return uri.lastPathSegment ?: "audio"
    }

    suspend fun updateCrossfade(seconds: Int) = prefs.updateCrossfade(seconds)
    suspend fun updateGapless(enabled: Boolean) = prefs.updateGapless(enabled)
    suspend fun updateAutomix(enabled: Boolean) = prefs.updateAutomix(enabled)
    suspend fun updateSkipSilence(enabled: Boolean) = prefs.updateSkipSilence(enabled)
    suspend fun updateEndlessRadio(enabled: Boolean) = prefs.updateEndlessRadio(enabled)
    suspend fun updateSpeed(speed: Float) = prefs.updateSpeed(speed)
    suspend fun updateEqPreset(preset: com.example.data.model.EqPreset) = prefs.updateEqPreset(preset)
    suspend fun updateEqBand(index: Int, factor: Float, currentBands: List<Float>) =
        prefs.updateEqBand(index, factor, currentBands)
    suspend fun updateBassBoost(strength: Int) = prefs.updateBassBoost(strength)
    suspend fun updateLyricsOffset(offsetMs: Long) = prefs.updateLyricsOffset(offsetMs)
    suspend fun updateLyricsFontScale(scale: Float) = prefs.updateLyricsFontScale(scale)
    suspend fun updateSourceEnabled(sourceId: String, enabled: Boolean) =
        prefs.updateSourceEnabled(sourceId, enabled)
    suspend fun updateListenBrainz(token: String, enabled: Boolean) =
        prefs.updateListenBrainz(token, enabled)
    suspend fun updateKaraoke(enabled: Boolean) = prefs.updateKaraoke(enabled)
    suspend fun updateNormalization(enabled: Boolean) = prefs.updateNormalization(enabled)
    suspend fun updatePrefetchNext(enabled: Boolean) = prefs.updatePrefetchNext(enabled)
    suspend fun updateSourcePriority(priority: SourcePriority) = prefs.updateSourcePriority(priority)
    suspend fun updateThemePreset(preset: ThemePreset) = prefs.updateThemePreset(preset)
    suspend fun updateLastFm(apiKey: String, username: String, enabled: Boolean) =
        prefs.updateLastFm(apiKey, username, enabled)
    suspend fun updateResonance(url: String, token: String, enabled: Boolean) =
        prefs.updateResonance(url, token, enabled)
    suspend fun updateConnectedYtUrl(url: String) = prefs.updateConnectedYtUrl(url)
    suspend fun updateConnectedSpotifyUrl(url: String) = prefs.updateConnectedSpotifyUrl(url)

    suspend fun updateProfileMeta(name: String, handle: String, bio: String) =
        prefs.updateProfileMeta(name, handle, bio)
    /**
     * Photo-picker (`PickVisualMedia`) grants only a *temporary* read permission on the returned
     * `content://` URI, so persisting that URI directly leaves the profile photo broken after the
     * process restarts. Copy the bytes into app-private storage and persist a `file://` URI instead.
     * Returns the URI to store, or "" when the pick could not be imported.
     */
    suspend fun importProfileAvatar(pickedUri: String): String = withContext(Dispatchers.IO) {
        if (pickedUri.isBlank()) return@withContext ""
        if (pickedUri.startsWith("file://")) return@withContext pickedUri
        val uri = Uri.parse(pickedUri)
        val target = File(avatarDir, "avatar_${System.currentTimeMillis()}.jpg")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output, 8192) }
            } ?: return@runCatching false
            target.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            runCatching { target.delete() }
            return@withContext ""
        }
        avatarDir.listFiles()?.filter { it != target }?.forEach { runCatching { it.delete() } }
        Uri.fromFile(target).toString()
    }

    suspend fun updateProfileAvatar(uri: String) = prefs.updateProfileAvatar(uri)

    /** Removes the copied profile photo so clearing/resetting the profile does not leak the file. */
    suspend fun clearProfileAvatarFiles() = withContext(Dispatchers.IO) {
        runCatching { avatarDir.listFiles()?.forEach { it.delete() } }
        Unit
    }
    suspend fun updateProfileBadge(index: Int) = prefs.updateProfileBadge(index)
    suspend fun updateProfileCategories(items: List<String>) = prefs.updateProfileCategories(items)
    suspend fun updateProfileSingers(items: List<String>) = prefs.updateProfileSingers(items)
    suspend fun updateProfileLanguages(items: List<String>) = prefs.updateProfileLanguages(items)
    suspend fun updateProfileAutoTune(enabled: Boolean) = prefs.updateProfileAutoTune(enabled)
    suspend fun updateProfileExplicit(enabled: Boolean) = prefs.updateProfileExplicit(enabled)
    suspend fun updateProfilePreferFullLength(enabled: Boolean) = prefs.updateProfilePreferFullLength(enabled)
    suspend fun resetProfile() = prefs.resetProfile()
}
