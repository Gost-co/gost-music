package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.GostMusicApp
import com.example.data.local.AudioSettings
import com.example.data.model.AudioSource
import com.example.data.model.BrowseGenre
import com.example.data.model.EqPreset
import com.example.data.model.HistoryItem
import com.example.data.model.ImportStatus
import com.example.data.model.LibraryAlbum
import com.example.data.model.LibraryArtist
import com.example.data.model.LibraryFilter
import com.example.data.model.LibrarySort
import com.example.data.model.ListeningInsights
import com.example.data.model.ListeningStats
import com.example.data.model.LyricsResult
import com.example.data.model.NavTab
import com.example.data.model.PlayerPanel
import com.example.data.model.Playlist
import com.example.data.model.RankedTrack
import com.example.data.model.SearchFilter
import com.example.data.model.SleepTimerOption
import com.example.data.model.SourceHealth
import com.example.data.model.SourcePlugin
import com.example.data.model.SourcePriority
import com.example.data.model.ThemePreset
import com.example.data.model.Track
import com.example.data.model.UserProfile
import com.example.player.AudioEngineController
import com.example.player.NowPlayingNotification
import com.example.player.PlaybackRemote
import com.example.player.PlaybackState
import com.example.recommend.LocalRecommender
import com.example.recommend.Mood
import com.example.recommend.RecommendationFeed
import com.example.sync.LanSyncController
import com.example.sync.LanSyncState
import com.example.sync.SyncCommand
import com.example.ui.adaptive.PerformanceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val audiusTracks: List<Track> = emptyList(),
    val itunesTracks: List<Track> = emptyList(),
    val deezerTracks: List<Track> = emptyList(),
    val radioTracks: List<Track> = emptyList(),
    val error: String? = null,
)

@Immutable
data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val isSearching: Boolean = false,
    val results: List<Track> = emptyList(),
    val hasSearched: Boolean = false,
)

@Immutable
data class LyricsUiState(
    val isLoading: Boolean = false,
    val result: LyricsResult? = null,
    val loadedForTrackId: String? = null,
)

@Immutable
data class SourceSwitcherState(
    val targetTrack: Track? = null,
    val isLoading: Boolean = false,
    val alternates: List<Track> = emptyList(),
)

/**
 * Minimal, stable view of playback consumed by the navigation shell and list screens.
 * Unlike [PlaybackState], this only changes when the active track or play/pause state
 * changes — never on sleep-timer seconds, EQ tweaks, buffering, or route updates.
 */
@Immutable
data class PlaybackSnapshot(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
)

class GostViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as GostMusicApp).container.musicRepository

    private companion object {
        private const val TAG = "GostViewModel"

        /** Rolling insights window: the last 7 days. */
        const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L
    }

    /**
     * Turns an exception escaping a ViewModel coroutine into a logged warning instead of a
     * process crash. Without a handler attached to the job, any throw from a provider, the
     * database or a DataStore write reached the thread's default uncaught-exception handler and
     * killed the app - a single malformed JSON field was enough.
     */
    private val crashGuard = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        Log.w(TAG, "Background task failed", throwable)
        runCatching { emitMessage("Something went wrong: ${throwable.message ?: "unexpected error"}") }
    }

    val settings: StateFlow<AudioSettings> = repo.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AudioSettings(),
    )

    val userProfile: StateFlow<UserProfile> = repo.profileFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        UserProfile(),
    )

    val likedTracks: StateFlow<List<Track>> = repo.likedTracksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val likedIds: StateFlow<Set<String>> = repo.likedIdsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptySet(),
    )

    val offlineTracks: StateFlow<List<Track>> = repo.offlineTracksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val localTracks: StateFlow<List<Track>> = repo.localTracksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val allSavedTracks: StateFlow<List<Track>> = repo.allTracksFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val libraryAlbums: StateFlow<List<LibraryAlbum>> = combine(allSavedTracks, likedTracks) { all, _ ->
        all.filter { it.source != AudioSource.RADIO && it.album.isNotBlank() }
            .groupBy { "${it.album.trim().lowercase()}|${it.artist.trim().lowercase()}" }
            .map { (key, tracks) ->
                val first = tracks.first()
                LibraryAlbum(
                    key = key,
                    title = first.album.trim(),
                    artist = first.artist.trim().ifBlank { "Various Artists" },
                    artworkUrl = tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
                    tracks = tracks,
                    primarySource = first.source,
                )
            }
            .sortedBy { it.title.lowercase() }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryArtists: StateFlow<List<LibraryArtist>> = allSavedTracks.map { all ->
        val grouped = LinkedHashMap<String, MutableList<Track>>()
        all.filter { it.source != AudioSource.RADIO && it.artist.isNotBlank() }.forEach { track ->
            val primary = track.artist
                .split(Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?)\s*""", RegexOption.IGNORE_CASE))
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                ?: track.artist.trim()
            val key = primary.lowercase()
            grouped.getOrPut(key) { mutableListOf() }.add(track)
        }
        grouped.entries.map { (key, tracks) ->
            val name = tracks.first().artist
                .split(Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?)\s*""", RegexOption.IGNORE_CASE))
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() }
                ?: tracks.first().artist.trim()
            val albumsCount = tracks.map { it.album.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size
            LibraryArtist(
                key = key,
                name = name,
                artworkUrl = tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
                tracks = tracks.distinctBy { it.id },
                albumCount = albumsCount,
            )
        }.sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = repo.playlistsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val history: StateFlow<List<HistoryItem>> = repo.historyFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList(),
    )

    val totalScrobbles: StateFlow<Int> = repo.totalScrobblesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0,
    )

    /** Rolling 7-day cutoff, refreshed hourly so long-lived sessions don't drift. */
    private val weeklyWindowStart = MutableStateFlow(System.currentTimeMillis() - WEEK_MS)

    @OptIn(ExperimentalCoroutinesApi::class)
    val weeklyPlayCounts: StateFlow<Map<String, Int>> = weeklyWindowStart
        .flatMapLatest { since -> repo.observeWeeklyPlayCounts(since) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyMap(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val weeklyPlayTotal: StateFlow<Int> = weeklyWindowStart
        .flatMapLatest { since -> repo.observeWeeklyPlayTotal(since) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            0,
        )

    val listeningStats: StateFlow<ListeningStats> = combine(
        totalScrobbles,
        history,
        likedTracks,
        offlineTracks,
    ) { scrobbles, hist, liked, offline ->
        val topArtist = hist
            .groupBy { it.track.artist }
            .maxByOrNull { (_, items) -> items.sumOf { it.playCount } }
            ?.key
            ?: "—"
        val fullLen = (liked + offline).distinctBy { it.id }.count { it.source.isFullLength }
        ListeningStats(
            totalPlays = scrobbles,
            topArtist = topArtist,
            likedCount = liked.size,
            offlineCount = offline.size,
            fullLengthCount = fullLen,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningStats())

    // Combined scoring: affinity = playCount + (3 if liked else 0)
    val listeningInsights: StateFlow<ListeningInsights> = combine(
        totalScrobbles,
        history,
        likedTracks,
        weeklyPlayCounts,
        weeklyPlayTotal,
    ) { scrobbles, hist, liked, weeklyMap, weeklyTotal ->
        val likeBonus = 3
        val likedIdSet = liked.map { it.id }.toSet()
        val historyById = hist.associateBy { it.track.id }

        val allTracksMap = LinkedHashMap<String, Track>()
        hist.forEach { allTracksMap[it.track.id] = it.track }
        liked.forEach { allTracksMap.putIfAbsent(it.id, it) }

        val rankedAll = allTracksMap.values.map { track ->
            val plays = historyById[track.id]?.playCount ?: 0
            val eventWeekly = weeklyMap[track.id] ?: 0
            val fallbackWeekly = if (eventWeekly == 0 &&
                (historyById[track.id]?.playedAt ?: 0L) >= System.currentTimeMillis() - WEEK_MS
            ) 1 else 0
            val weeklyPlays = if (eventWeekly > 0) eventWeekly else fallbackWeekly
            val isLiked = track.id in likedIdSet
            val score = plays + if (isLiked) likeBonus else 0
            RankedTrack(
                track = track,
                playCount = plays,
                weeklyPlayCount = weeklyPlays,
                affinityScore = score,
                isLiked = isLiked,
            )
        }

        val favoriteSong = rankedAll
            .filter { it.playCount > 0 || it.isLiked }
            .maxWithOrNull(compareBy<RankedTrack> { it.affinityScore }.thenBy { it.playCount }.thenBy { it.isLiked })

        val bestSongOfWeek = rankedAll
            .filter { it.weeklyPlayCount > 0 }
            .maxWithOrNull(
                compareBy<RankedTrack> { it.weeklyPlayCount + if (it.isLiked) likeBonus else 0 }
                    .thenBy { it.weeklyPlayCount }
                    .thenBy { it.isLiked }
            )

        val repeatCandidates = rankedAll
            .filter { it.playCount > 0 }
            .sortedWith(compareByDescending<RankedTrack> { it.playCount }.thenByDescending { it.isLiked })

        val mostRepeatedSong = repeatCandidates.firstOrNull { it.playCount >= 2 }

        val estimatedMinutes = hist.sumOf { item ->
            val durMs = item.track.durationMs.takeIf { it > 0L } ?: 180_000L
            (durMs * item.playCount) / 60_000L
        }.toInt()

        val uniqueCount = allTracksMap.size
        val likeRatio = if (uniqueCount == 0) 0 else ((liked.size * 100f) / uniqueCount).toInt().coerceIn(0, 100)
        val effectiveWeeklyTotal = if (weeklyTotal > 0) weeklyTotal else rankedAll.sumOf { it.weeklyPlayCount }

        ListeningInsights(
            totalPlays = scrobbles,
            weeklyPlays = effectiveWeeklyTotal,
            uniqueTracksCount = hist.size,
            estimatedListenMinutes = estimatedMinutes,
            likedCount = liked.size,
            likeRatioPercent = likeRatio,
            favoriteSong = favoriteSong,
            bestSongOfWeek = bestSongOfWeek,
            mostRepeatedSong = mostRepeatedSong,
            topRepeatedTracks = repeatCandidates.take(8),
            likedTracks = liked,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningInsights())

    val player: AudioEngineController = AudioEngineController(
        context = application,
        onTrackStarted = { track ->
            viewModelScope.launch(crashGuard) { repo.recordPlay(track, settings.value) }
            // Only prefetch lyrics while the lyrics panel is actually on screen; the previous
            // condition also matched every track change, so each new song fired a lyrics request.
            if (_playerPanel.value == PlayerPanel.LYRICS) {
                loadLyricsFor(track)
            }
        },
        onNeedMoreTracks = { seed ->
            if (settings.value.endlessRadioEnabled) {
                viewModelScope.launch(crashGuard) {
                    val recs = repo.findRadioRecommendations(seed, settings.value)
                    if (recs.isNotEmpty()) {
                        player.appendQueue(recs)
                        emitMessage("Autoplay queued ${recs.size} tracks")
                    }
                }
            }
        },
        onPrefetchNext = { nextTrack ->
            if (settings.value.prefetchNextEnabled) {
                viewModelScope.launch(crashGuard) { repo.prefetchTrackStream(nextTrack) }
            }
        },
    )

    val playback: StateFlow<PlaybackState> = player.state
    val positionMs: StateFlow<Long> = player.positionMsFlow

    /** Device capability profile detected once at startup (low-RAM / reduced motion). */
    val performanceProfile: PerformanceProfile
        get() = (getApplication<Application>() as GostMusicApp).performanceProfile

    // Stable snapshot for screens & shell: keeps full PlaybackState updates (sleep timer,
    // equalizer, buffering, output route) from recomposing the entire navigation tree.
    val playbackSnapshot: StateFlow<PlaybackSnapshot> = player.state
        .map { PlaybackSnapshot(it.currentTrack, it.isPlaying) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlaybackSnapshot())

    private val _activeTab = MutableStateFlow(NavTab.HOME)
    val activeTab: StateFlow<NavTab> = _activeTab.asStateFlow()

    private val _libraryFilter = MutableStateFlow(LibraryFilter.PLAYLISTS)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _librarySort = MutableStateFlow(LibrarySort.DEFAULT)
    val librarySort: StateFlow<LibrarySort> = _librarySort.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _forYouTracks = MutableStateFlow<List<Track>>(emptyList())
    val forYouTracks: StateFlow<List<Track>> = _forYouTracks.asStateFlow()

    private val _isLoadingForYou = MutableStateFlow(false)
    val isLoadingForYou: StateFlow<Boolean> = _isLoadingForYou.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _importStatus = MutableStateFlow(ImportStatus())
    val importStatus: StateFlow<ImportStatus> = _importStatus.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _playerPanel = MutableStateFlow(PlayerPanel.ARTWORK)
    val playerPanel: StateFlow<PlayerPanel> = _playerPanel.asStateFlow()

    private val _showImporter = MutableStateFlow(false)
    val showImporter: StateFlow<Boolean> = _showImporter.asStateFlow()

    private val _prefillImportUrl = MutableStateFlow("")
    val prefillImportUrl: StateFlow<String> = _prefillImportUrl.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _showInsights = MutableStateFlow(false)
    val showInsights: StateFlow<Boolean> = _showInsights.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    private val _selectedPlaylistTracks = MutableStateFlow<List<Track>>(emptyList())
    val selectedPlaylistTracks: StateFlow<List<Track>> = _selectedPlaylistTracks.asStateFlow()

    private val _selectedAlbum = MutableStateFlow<LibraryAlbum?>(null)
    val selectedAlbum: StateFlow<LibraryAlbum?> = _selectedAlbum.asStateFlow()

    private val _selectedArtist = MutableStateFlow<LibraryArtist?>(null)
    val selectedArtist: StateFlow<LibraryArtist?> = _selectedArtist.asStateFlow()

    private val _artistOnlineTracks = MutableStateFlow<List<Track>>(emptyList())
    val artistOnlineTracks: StateFlow<List<Track>> = _artistOnlineTracks.asStateFlow()

    private val _isLoadingArtistOnline = MutableStateFlow(false)
    val isLoadingArtistOnline: StateFlow<Boolean> = _isLoadingArtistOnline.asStateFlow()

    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingIds: StateFlow<Set<String>> = _downloadingIds.asStateFlow()

    private val _batchDownloadLabel = MutableStateFlow<String?>(null)
    val batchDownloadLabel: StateFlow<String?> = _batchDownloadLabel.asStateFlow()

    private val _isSyncingPlaylist = MutableStateFlow(false)
    val isSyncingPlaylist: StateFlow<Boolean> = _isSyncingPlaylist.asStateFlow()

    private val _cacheSizeMb = MutableStateFlow(0.0)
    val cacheSizeMb: StateFlow<Double> = _cacheSizeMb.asStateFlow()

    private val _sourceHealthMap = MutableStateFlow<Map<String, SourceHealth>>(emptyMap())
    val sourceHealthMap: StateFlow<Map<String, SourceHealth>> = _sourceHealthMap.asStateFlow()

    private val _resonanceHealth = MutableStateFlow<SourceHealth?>(null)
    val resonanceHealth: StateFlow<SourceHealth?> = _resonanceHealth.asStateFlow()

    private val _lastFmTestStatus = MutableStateFlow<String?>(null)
    val lastFmTestStatus: StateFlow<String?> = _lastFmTestStatus.asStateFlow()

    private val _sourceSwitcher = MutableStateFlow(SourceSwitcherState())
    val sourceSwitcher: StateFlow<SourceSwitcherState> = _sourceSwitcher.asStateFlow()

    private val _inspectorTrack = MutableStateFlow<Track?>(null)
    val inspectorTrack: StateFlow<Track?> = _inspectorTrack.asStateFlow()

    // Bursts (bulk import + resync + cache size) used to exceed the old 8-slot buffer, where
    // tryEmit silently dropped the newest toast. tryEmit never suspends, so widening the buffer is
    // the fix; changing overflow policy to DROP_* would need replay > 0 to take effect.
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val messages = _messages.asSharedFlow()

    private var searchJob: Job? = null
    private var playlistObserveJob: Job? = null

    // ---------------------------------------------------------------------------------
    // On-device recommendations ("Not use api"): mood mixes, top picks and recents are all
    // computed from local history, likes, the offline vault and the taste profile.
    // ---------------------------------------------------------------------------------

    private val _selectedMoodId = MutableStateFlow<String?>(null)
    val selectedMoodId: StateFlow<String?> = _selectedMoodId.asStateFlow()

    val recommendationFeed: StateFlow<RecommendationFeed> = combine(
        history,
        likedTracks,
        offlineTracks,
        userProfile,
        homeState,
    ) { hist, liked, offline, profile, home ->
        RecsInput(
            history = hist,
            liked = liked,
            offline = offline,
            profile = profile,
            pool = home.audiusTracks + home.itunesTracks + home.deezerTracks + home.radioTracks,
        )
    }.combine(_selectedMoodId) { input, moodId ->
        LocalRecommender.feed(
            history = input.history,
            likedTracks = input.liked,
            offlineTracks = input.offline,
            profile = input.profile,
            extraPool = input.pool,
            selectedMoodId = moodId,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        RecommendationFeed(),
    )

    fun selectMood(mood: Mood?) {
        _selectedMoodId.value = if (mood == null || _selectedMoodId.value == mood.id) null else mood.id
    }

    // ---------------------------------------------------------------------------------
    // "Listen together" / "Connect to PC": a LAN-only sync server (no cloud, no API keys).
    // ---------------------------------------------------------------------------------

    private val lanSync = LanSyncController(viewModelScope).apply {
        stateSnapshotProvider = { buildSyncSnapshotJson() }
        commandHandler = { command -> handleSyncCommand(command) }
    }

    val lanSyncState: StateFlow<LanSyncState> = lanSync.state

    private val _showLanSync = MutableStateFlow(false)
    val showLanSync: StateFlow<Boolean> = _showLanSync.asStateFlow()

    private val _lanSyncToast = MutableStateFlow<String?>(null)
    val lanSyncToast: StateFlow<String?> = _lanSyncToast.asStateFlow()

    // ---------------------------------------------------------------------------------
    // Rich media notification: title/artist, source-quality subtitle, live seek bar and
    // five working actions (prev, play/pause, next, favourite, shuffle).
    // ---------------------------------------------------------------------------------

    private val nowPlayingNotification = NowPlayingNotification(getApplication<Application>())

    private fun bindPlaybackNotification() {
        PlaybackRemote.onTogglePlayPause = { player.togglePlayPause() }
        PlaybackRemote.onPlay = { player.play() }
        PlaybackRemote.onPause = { player.pause() }
        PlaybackRemote.onNext = { player.skipNext() }
        PlaybackRemote.onPrevious = { player.skipPrevious() }
        PlaybackRemote.onSeek = { position -> player.seekTo(position) }
        PlaybackRemote.onToggleShuffle = { player.toggleShuffle() }
        PlaybackRemote.onToggleFavorite = { player.state.value.currentTrack?.let(::toggleLike) }

        viewModelScope.launch(crashGuard) {
            combine(player.state, likedIds) { playback, likes ->
                val track = playback.currentTrack
                playback to (track != null && (track.id in likes || track.isLiked))
            }.collect { (playback, favorite) ->
                nowPlayingNotification.update(playback, favorite, positionMs.value)
            }
        }
        // One cheap session-only tick per second keeps the shade's seek bar moving without
        // re-posting the notification.
        viewModelScope.launch(crashGuard) {
            while (true) {
                val playback = player.state.value
                if (playback.isPlaying && playback.currentTrack != null) {
                    nowPlayingNotification.updateProgress(positionMs.value)
                }
                delay(1_000L)
            }
        }
    }

    private var lanSyncTicker: Job? = null

    fun openLanSync() {
        _showLanSync.value = true
    }

    fun dismissLanSync() {
        _showLanSync.value = false
    }

    fun notifyLanSync(message: String) {
        _lanSyncToast.value = message
    }

    fun clearLanSyncToast() {
        _lanSyncToast.value = null
    }

    fun startLanSync() {
        val state = lanSync.start()
        if (state.error != null) {
            _lanSyncToast.value = state.error
            return
        }
        lanSyncTicker?.cancel()
        lanSyncTicker = viewModelScope.launch(crashGuard) {
            while (true) {
                // broadcast() writes to sockets; never block the main thread on client I/O.
                withContext(Dispatchers.IO) { lanSync.broadcast() }
                delay(1500L)
            }
        }
        _lanSyncToast.value = "Pairing code ${state.pairCode}"
    }

    fun stopLanSync() {
        lanSyncTicker?.cancel()
        lanSyncTicker = null
        lanSync.stop()
    }

    private fun handleSyncCommand(command: SyncCommand) {
        when (command) {
            // Explicit play/pause go through dedicated methods so concurrent frames can't
            // invert the intended state via a stale isPlaying snapshot.
            SyncCommand.Play -> player.play()
            SyncCommand.Pause -> player.pause()
            SyncCommand.Toggle -> player.togglePlayPause()
            SyncCommand.Next -> player.skipNext()
            SyncCommand.Previous -> player.skipPrevious()
            SyncCommand.Shuffle -> player.toggleShuffle()
            SyncCommand.Repeat -> player.cycleRepeatMode()
            is SyncCommand.Seek -> player.seekTo(command.positionMs)
            SyncCommand.Unknown -> Unit
        }
    }

    private fun buildSyncSnapshotJson(): String {
        val state = player.state.value
        val track = state.currentTrack
        val position = positionMs.value
        return buildString {
            append("{\"title\":").append(jsonEscape(track?.title.orEmpty()))
            append(",\"artist\":").append(jsonEscape(track?.artist.orEmpty()))
            append(",\"album\":").append(jsonEscape(track?.album.orEmpty()))
            append(",\"artwork\":").append(jsonEscape(track?.artworkUrl.orEmpty()))
            append(",\"source\":").append(jsonEscape(track?.source?.label.orEmpty()))
            append(",\"codec\":").append(jsonEscape(track?.codec.orEmpty()))
            append(",\"bitrateKbps\":").append(track?.bitrateKbps ?: 0)
            append(",\"isPlaying\":").append(state.isPlaying)
            append(",\"isBuffering\":").append(state.isBuffering)
            append(",\"positionMs\":").append(position)
            append(",\"durationMs\":").append(track?.durationMs ?: 0L)
            append(",\"shuffle\":").append(state.shuffleEnabled)
            append(",\"repeat\":").append(jsonEscape(state.repeatMode.name))
            append(",\"queueSize\":").append(state.queue.size)
            append("}")
        }
    }

    private fun jsonEscape(value: String): String = buildString {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n', '\r', '\t' -> append(' ')
                else -> if (ch.code < 0x20) append("\\u").append(ch.code.toString(16).padStart(4, '0')) else append(ch)
            }
        }
        append('"')
    }

    private data class RecsInput(
        val history: List<HistoryItem>,
        val liked: List<Track>,
        val offline: List<Track>,
        val profile: UserProfile,
        val pool: List<Track>,
    )

    /**
     * Explore grid — the BitChord-style mood/region/category tiles. Every entry is a local
     * search recipe (query + accent), so tapping one only queries the app's own zero-key
     * catalog sources; no accounts or recommendation API are involved.
     */
    val browseGenres = listOf(
        BrowseGenre("Chill", "lofi chill", 0xFF3BA4F0),
        BrowseGenre("Commute", "pop hits road", 0xFFB99A4B),
        BrowseGenre("Energize", "edm dance energy", 0xFF19C37D),
        BrowseGenre("Feel good", "feel good pop", 0xFFF5B325),
        BrowseGenre("Focus", "instrumental focus study", 0xFF4A90D9),
        BrowseGenre("Gaming", "gaming epic electro", 0xFF7A5CF0),
        BrowseGenre("Party", "party dance remix", 0xFFB14CF0),
        BrowseGenre("Romance", "romance love ballad", 0xFFD7263D),
        BrowseGenre("Sad", "sad acoustic melancholy", 0xFF6E7B8B),
        BrowseGenre("Sleep", "sleep ambient soft", 0xFF5B5BD6),
        BrowseGenre("Workout", "workout gym hip hop", 0xFFE57449),
        BrowseGenre("Dark Synth", "synthwave dark", 0xFFE5193B),
        BrowseGenre("Metal & Rust", "heavy metal rock", 0xFFC85A32),
        BrowseGenre("Phonk", "phonk drift", 0xFF9E162B),
        BrowseGenre("Lo-Fi Ghost", "lofi chill beats", 0xFF8C4A2F),
        BrowseGenre("Hip-Hop", "hip hop rap", 0xFFB81E37),
        BrowseGenre("Electronic", "electronic techno", 0xFFA64924),
        BrowseGenre("Indie", "indie alternative", 0xFF7D2430),
        BrowseGenre("Ambient", "ambient atmospheric", 0xFF6B3C2B),
        BrowseGenre("African", "afrobeats african", 0xFFE08A2B),
        BrowseGenre("Arabic", "arabic pop", 0xFFC49A3A),
        BrowseGenre("Bengali", "bengali songs", 0xFF2E9E7A),
        BrowseGenre("Bhojpuri", "bhojpuri", 0xFFD06A2C),
        BrowseGenre("Carnatic", "carnatic classical", 0xFF9A6BD6),
        BrowseGenre("Classical", "classical orchestra", 0xFF8C7A5A),
        BrowseGenre("Country", "country americana", 0xFFA6763B),
        BrowseGenre("Dance", "dance electronic", 0xFF28B0C2),
        BrowseGenre("Decades", "80s 90s retro", 0xFFB45A8C),
        BrowseGenre("Desi hip-hop", "desi hip hop punjabi", 0xFFE5193B),
        BrowseGenre("Family", "family kids singalong", 0xFF5AA0C8),
    )

    init {
        viewModelScope.launch(crashGuard) {
            settings.collect { s ->
                player.applySettings(
                    speed = s.playbackSpeed,
                    crossfadeSeconds = s.crossfadeSeconds,
                    gaplessEnabled = s.gaplessEnabled,
                    automixEnabled = s.automixEnabled,
                    karaokeModeEnabled = s.karaokeModeEnabled,
                    normalizationEnabled = s.normalizationEnabled,
                    eqPreset = s.eqPreset,
                    eqBands = s.eqBands,
                    bassBoostStrength = s.bassBoostStrength,
                )
            }
        }
        bindPlaybackNotification()
        refreshHome()
        refreshCacheSize()
        viewModelScope.launch(crashGuard) {
            // Wait briefly for initial DataStore emission so defaults vs persisted profile are synced
            delay(120L)
            if (userProfile.value.autoTuneHome) {
                refreshForYou()
            }
        }
        viewModelScope.launch(crashGuard) {
            // Keep the rolling 7-day window fresh for long-lived sessions.
            while (true) {
                delay(60L * 60L * 1000L)
                weeklyWindowStart.value = System.currentTimeMillis() - WEEK_MS
            }
        }
    }

    fun selectTab(tab: NavTab) { _activeTab.value = tab }
    fun selectLibraryFilter(filter: LibraryFilter) { _libraryFilter.value = filter }
    fun setLibrarySort(sort: LibrarySort) { _librarySort.value = sort }

    fun sortTracks(tracks: List<Track>, sort: LibrarySort): List<Track> = when (sort) {
        LibrarySort.DEFAULT -> tracks
        LibrarySort.TITLE -> tracks.sortedBy { it.title.lowercase() }
        LibrarySort.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
        LibrarySort.ALBUM -> tracks.sortedBy { it.album.lowercase() }
        LibrarySort.DURATION -> tracks.sortedByDescending { it.durationMs }
    }

    fun refreshHome() {
        viewModelScope.launch(crashGuard) {
            _homeState.update { it.copy(isLoading = true, error = null) }
            // A provider failure must never leave the home tab stuck on its spinner.
            val feed = runCatching { repo.loadHomeFeeds(settings.value) }.getOrDefault(emptyList<Track>() to emptyList())
            val (audius, itunes) = feed
            val err = if (audius.isEmpty() && itunes.isEmpty()) {
                "Could not reach streaming providers. Check your connection or import local audio files."
            } else null
            _homeState.value = HomeUiState(
                isLoading = false,
                audiusTracks = audius,
                itunesTracks = itunes,
                deezerTracks = _homeState.value.deezerTracks,
                radioTracks = _homeState.value.radioTracks,
                error = err,
            )
            // Load zero-key Deezer Global Charts in parallel
            launch {
                val charts = runCatching { repo.loadDeezerCharts(settings.value) }.getOrDefault(emptyList())
                if (charts.isNotEmpty() || !settings.value.deezerEnabled) {
                    _homeState.update { it.copy(deezerTracks = charts, error = if (charts.isNotEmpty()) null else it.error) }
                }
            }
            // Load zero-key Radio Browser live stations in parallel without delaying main feed
            launch {
                val stations = runCatching { repo.loadLiveRadioStations(settings.value) }.getOrDefault(emptyList())
                if (stations.isNotEmpty() || !settings.value.radioBrowserEnabled) {
                    _homeState.update { it.copy(radioTracks = stations, error = if (stations.isNotEmpty()) null else it.error) }
                }
            }
            if (userProfile.value.autoTuneHome) {
                refreshForYou()
            }
        }
    }

    fun refreshForYou() {
        viewModelScope.launch(crashGuard) {
            _isLoadingForYou.value = true
            val picks = runCatching {
                repo.fetchPersonalizedFeed(userProfile.value, settings.value)
            }.getOrDefault(emptyList())
            _forYouTracks.value = picks
            _isLoadingForYou.value = false
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchState.update { it.copy(query = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.update { it.copy(results = emptyList(), isSearching = false, hasSearched = false) }
            return
        }
        searchJob = viewModelScope.launch(crashGuard) {
            delay(320L)
            executeSearch()
        }
    }

    fun onSearchFilterChange(filter: SearchFilter) {
        _searchState.update { it.copy(filter = filter) }
        if (_searchState.value.query.isNotBlank()) {
            executeSearch()
        } else if (filter == SearchFilter.LOCAL) {
            _searchState.update { it.copy(results = localTracks.value, hasSearched = true) }
        } else if (filter == SearchFilter.RADIO && _homeState.value.radioTracks.isNotEmpty()) {
            _searchState.update { it.copy(results = _homeState.value.radioTracks, hasSearched = true) }
        }
    }

    fun searchGenre(genre: BrowseGenre) {
        _searchState.update { it.copy(query = genre.query, filter = SearchFilter.ALL) }
        executeSearch()
    }

    fun executeSearch() {
        val state = _searchState.value
        val q = state.query.trim()
        if (state.filter == SearchFilter.LOCAL) {
            val matches = if (q.isBlank()) localTracks.value else localTracks.value.filter {
                it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
            }
            _searchState.update { it.copy(results = matches, isSearching = false, hasSearched = true) }
            return
        }
        if (q.isBlank()) {
            if (state.filter == SearchFilter.RADIO && _homeState.value.radioTracks.isNotEmpty()) {
                _searchState.update { it.copy(results = _homeState.value.radioTracks, isSearching = false, hasSearched = true) }
            }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch(crashGuard) {
            _searchState.update { it.copy(isSearching = true, hasSearched = true) }
            // Guarded so a provider exception can never leave the search tab spinning forever.
            val results = runCatching {
                repo.searchTracks(
                    query = q,
                    settings = settings.value,
                    includeAudius = state.filter == SearchFilter.ALL || state.filter == SearchFilter.AUDIUS,
                    includeItunes = state.filter == SearchFilter.ALL || state.filter == SearchFilter.ITUNES,
                    includeDeezer = state.filter == SearchFilter.ALL || state.filter == SearchFilter.DEEZER,
                    includeRadio = state.filter == SearchFilter.ALL || state.filter == SearchFilter.RADIO,
                    includeArchive = state.filter == SearchFilter.ALL || state.filter == SearchFilter.ARCHIVE,
                )
            }.getOrDefault(emptyList())
            _searchState.update { it.copy(results = results, isSearching = false) }
        }
    }

    fun playFromList(tracks: List<Track>, index: Int) = player.playQueue(tracks, index)
    fun playNext(track: Track) {
        player.addToQueueNext(track)
        emitMessage("Added \"${track.title}\" to play next")
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch(crashGuard) {
            val updated = repo.toggleLike(track)
            player.updateTrackInQueue(updated)
            emitMessage(if (updated.isLiked) "Saved to Liked Songs" else "Removed from Liked Songs")
        }
    }

    fun toggleDownload(track: Track) {
        if (track.isOfflineAvailable && track.localPath?.startsWith("content://") != true && track.localPath != null) {
            viewModelScope.launch(crashGuard) {
                val updated = repo.removeOfflineCopy(track)
                player.updateTrackInQueue(updated)
                refreshCacheSize()
                emitMessage("Removed offline copy")
            }
            return
        }
        if (track.id in _downloadingIds.value) return
        viewModelScope.launch(crashGuard) {
            _downloadingIds.update { it + track.id }
            val res = repo.downloadTrackOffline(track)
            _downloadingIds.update { it - track.id }
            res.onSuccess { saved ->
                player.updateTrackInQueue(saved)
                refreshCacheSize()
                emitMessage("Saved \"${track.title}\" offline")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Download failed")
            }
        }
    }

    fun downloadPlaylistOffline(tracks: List<Track>) {
        val candidates = tracks.filter { !it.isOfflineAvailable && it.streamUrl.isNotBlank() && it.source != AudioSource.LOCAL }
        if (candidates.isEmpty()) {
            emitMessage("All playable tracks are already saved offline")
            return
        }
        viewModelScope.launch(crashGuard) {
            var done = 0
            _batchDownloadLabel.value = "Caching 0/${candidates.size}..."
            candidates.forEach { track ->
                _downloadingIds.update { it + track.id }
                val res = repo.downloadTrackOffline(track)
                _downloadingIds.update { it - track.id }
                res.onSuccess { player.updateTrackInQueue(it) }
                done++
                _batchDownloadLabel.value = "Caching $done/${candidates.size}..."
            }
            _batchDownloadLabel.value = null
            refreshCacheSize()
            emitMessage("Offline Vault updated ($done tracks cached)")
        }
    }

    fun resyncSpotifyPlaylist(playlist: Playlist) {
        if (playlist.sourceUrl.isBlank() || _isSyncingPlaylist.value) return
        viewModelScope.launch(crashGuard) {
            _isSyncingPlaylist.value = true
            try {
                repo.resyncSpotifyPlaylist(playlist, settings.value) { status ->
                    if (!status.isImporting) {
                        emitMessage(status.error ?: status.message)
                    }
                }
            } finally {
                // Always clear the spinner, even if resync throws before a final status arrives.
                _isSyncingPlaylist.value = false
            }
        }
    }

    fun openSourceSwitcher(track: Track) {
        _sourceSwitcher.value = SourceSwitcherState(targetTrack = track, isLoading = true)
        viewModelScope.launch(crashGuard) {
            // Always clear the spinner, even if a provider throws while probing alternates.
            val alternates = runCatching { repo.findAlternateSources(track) }.getOrDefault(emptyList())
            _sourceSwitcher.value =
                SourceSwitcherState(targetTrack = track, isLoading = false, alternates = alternates)
        }
    }

    fun closeSourceSwitcher() {
        _sourceSwitcher.value = SourceSwitcherState()
    }

    fun applyAlternateSource(oldTrack: Track, newTrack: Track) {
        viewModelScope.launch(crashGuard) {
            // Swap in every playlist that references the track, not just the one on screen.
            val touched = repo.replaceTrackInAllPlaylists(oldTrack.id, newTrack)
            if (playback.value.currentTrack?.id == oldTrack.id) {
                player.playSingle(newTrack)
            }
            player.updateTrackInQueue(newTrack)
            closeSourceSwitcher()
            val suffix = if (touched > 1) " ($touched playlists updated)" else ""
            emitMessage("Switched source to ${newTrack.source.label} (${newTrack.codec})$suffix")
        }
    }

    fun openInspector(track: Track) { _inspectorTrack.value = track }
    fun closeInspector() { _inspectorTrack.value = null }

    fun pingAllSources() {
        viewModelScope.launch(crashGuard) {
            val ids = listOf("audius", "deezer", "radio_browser", "archive", "itunes", "youtube_music", "lrclib", "local")
            _sourceHealthMap.value = ids.associateWith { SourceHealth(id = it, isChecking = true) }
            _sourceHealthMap.value = repo.pingAllSources()
        }
    }

    fun pingResonanceServer(url: String) {
        viewModelScope.launch(crashGuard) {
            _resonanceHealth.value = SourceHealth(id = "custom", isChecking = true)
            val result = repo.pingResonanceServer(url)
            _resonanceHealth.value = result
            emitMessage(if (result.isOnline) "Resonance reachable (${result.latencyMs}ms)" else "Could not reach server")
        }
    }

    fun testLastFmConnection(apiKey: String, username: String) {
        viewModelScope.launch(crashGuard) {
            _lastFmTestStatus.value = "Checking..."
            val ok = repo.testLastFm(apiKey, username)
            _lastFmTestStatus.value = if (ok) "Connected ✓" else "Invalid key or user"
            emitMessage(if (ok) "Last.fm verified" else "Last.fm check failed")
        }
    }

    fun openPlayer(panel: PlayerPanel = PlayerPanel.ARTWORK) {
        _playerPanel.value = panel
        _isPlayerExpanded.value = true
        val track = playback.value.currentTrack
        if (panel == PlayerPanel.LYRICS && track != null && _lyricsState.value.loadedForTrackId != track.id) {
            loadLyricsFor(track)
        }
    }

    fun closePlayer() { _isPlayerExpanded.value = false }

    fun selectPlayerPanel(panel: PlayerPanel) {
        _playerPanel.value = panel
        val track = playback.value.currentTrack
        if (panel == PlayerPanel.LYRICS && track != null && _lyricsState.value.loadedForTrackId != track.id) {
            loadLyricsFor(track)
        }
    }

    fun loadLyricsFor(track: Track, forceRefresh: Boolean = false) {
        viewModelScope.launch(crashGuard) {
            _lyricsState.value = LyricsUiState(isLoading = true, loadedForTrackId = track.id)
            // A lyrics lookup failure ends the spinner instead of spinning until a new track loads.
            val result = runCatching {
                repo.fetchLyrics(track, settings.value, forceRefresh = forceRefresh)
            }.getOrNull()
            _lyricsState.value = LyricsUiState(isLoading = false, result = result, loadedForTrackId = track.id)
        }
    }

    fun openImporter(prefillUrl: String = "") {
        _prefillImportUrl.value = prefillUrl
        _importStatus.value = ImportStatus()
        _showImporter.value = true
    }

    fun closeImporter() {
        _showImporter.value = false
        _importStatus.value = ImportStatus()
    }

    fun openSettings() {
        refreshCacheSize()
        _showSettings.value = true
        if (_sourceHealthMap.value.isEmpty()) pingAllSources()
    }

    fun closeSettings() { _showSettings.value = false }

    fun openInsights() { _showInsights.value = true }
    fun closeInsights() { _showInsights.value = false }

    fun formatInsightsCard(): String {
        val i = listeningInsights.value
        return buildString {
            appendLine("Gost Music — My Listening Insights")
            appendLine("Plays: ${i.totalPlays} (${i.weeklyPlays} this week) • ~${i.estimatedListenMinutes} min")
            appendLine("Likes: ${i.likedCount} songs (${i.likeRatioPercent}% like rate)")
            i.favoriteSong?.let {
                appendLine("Favorite Song: ${it.track.title} — ${it.track.artist} (Score ${it.affinityScore})")
            }
            i.bestSongOfWeek?.let {
                appendLine("Best of the Week: ${it.track.title} — ${it.track.artist} (${it.weeklyPlayCount}× this week)")
            }
            i.mostRepeatedSong?.let {
                appendLine("On Heavy Repeat: ${it.track.title} — ${it.track.artist} (${it.playCount}×)")
            }
            append("Audio-Only • Blood & Rust")
        }
    }

    fun openPlaylist(playlist: Playlist) {
        _selectedAlbum.value = null
        _selectedArtist.value = null
        _selectedPlaylist.value = playlist
        playlistObserveJob?.cancel()
        playlistObserveJob = viewModelScope.launch(crashGuard) {
            repo.observePlaylistTracks(playlist.id).collect { tracks ->
                _selectedPlaylistTracks.value = tracks
            }
        }
    }

    fun closePlaylistDetail() {
        playlistObserveJob?.cancel()
        _selectedPlaylist.value = null
        _selectedPlaylistTracks.value = emptyList()
    }

    fun openAlbum(album: LibraryAlbum) {
        closePlaylistDetail()
        _selectedArtist.value = null
        _selectedAlbum.value = album
    }

    fun closeAlbumDetail() { _selectedAlbum.value = null }

    fun openArtist(artist: LibraryArtist) {
        closePlaylistDetail()
        _selectedAlbum.value = null
        _selectedArtist.value = artist
        _artistOnlineTracks.value = emptyList()
        loadArtistTopTracks(artist.name)
    }

    fun openArtistByName(artistName: String) {
        val clean = artistName.trim()
        if (clean.isBlank()) return
        val existing = libraryArtists.value.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        val artist = existing ?: LibraryArtist(
            key = clean.lowercase(),
            name = clean,
            artworkUrl = "",
            tracks = emptyList(),
            albumCount = 0,
        )
        _activeTab.value = NavTab.LIBRARY
        _libraryFilter.value = LibraryFilter.ARTISTS
        openArtist(artist)
    }

    fun closeArtistDetail() {
        _selectedArtist.value = null
        _artistOnlineTracks.value = emptyList()
        _isLoadingArtistOnline.value = false
    }

    fun loadArtistTopTracks(artistName: String) {
        viewModelScope.launch(crashGuard) {
            _isLoadingArtistOnline.value = true
            val online = runCatching { repo.fetchArtistTopTracks(artistName, settings.value) }.getOrDefault(emptyList())
            if (_selectedArtist.value?.name.equals(artistName, ignoreCase = true)) {
                _artistOnlineTracks.value = online
            }
            _isLoadingArtistOnline.value = false
        }
    }

    fun startRadioFromSeed(seed: Track) {
        viewModelScope.launch(crashGuard) {
            emitMessage("Starting radio for \"${seed.title}\"...")
            val recs = runCatching { repo.findRadioRecommendations(seed, settings.value) }.getOrDefault(emptyList())
            val queue = (listOf(seed) + recs).distinctBy { it.id }
            player.playQueue(queue, 0)
            openPlayer(PlayerPanel.ARTWORK)
        }
    }

    fun createPlaylist(name: String, description: String = "") {
        viewModelScope.launch(crashGuard) {
            val pl = repo.createPlaylist(name, description)
            emitMessage("Created playlist \"${pl.name}\"")
        }
    }

    fun renamePlaylist(playlist: Playlist, newName: String, newDesc: String) {
        viewModelScope.launch(crashGuard) {
            repo.renamePlaylist(playlist.id, newName, newDesc)
            if (_selectedPlaylist.value?.id == playlist.id) {
                _selectedPlaylist.value = playlist.copy(name = newName.trim().ifBlank { playlist.name }, description = newDesc.trim())
            }
            emitMessage("Updated playlist \"$newName\"")
        }
    }

    fun duplicatePlaylist(playlist: Playlist) {
        viewModelScope.launch(crashGuard) {
            val copy = repo.duplicatePlaylist(playlist)
            emitMessage("Duplicated as \"${copy.name}\"")
        }
    }

    fun clearHistory() {
        viewModelScope.launch(crashGuard) {
            repo.clearHistory()
            emitMessage("Listening history cleared")
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch(crashGuard) {
            repo.deletePlaylist(playlist.id)
            if (_selectedPlaylist.value?.id == playlist.id) closePlaylistDetail()
            emitMessage("Deleted \"${playlist.name}\"")
        }
    }

    fun addTrackToPlaylist(playlist: Playlist, track: Track) {
        viewModelScope.launch(crashGuard) {
            repo.addTrackToPlaylist(playlist.id, track)
            emitMessage("Added to \"${playlist.name}\"")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch(crashGuard) { repo.removeTrackFromPlaylist(playlistId, trackId) }
    }

    suspend fun exportPlaylist(playlist: Playlist, asM3u: Boolean): String =
        if (asM3u) repo.exportPlaylistM3u(playlist) else repo.exportPlaylistJson(playlist)

    suspend fun exportLibraryBackup(): String =
        repo.exportLibraryBackupJson(playlists.value, likedTracks.value)

    fun importLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(crashGuard) {
            val imported = repo.importLocalAudioUris(uris)
            if (imported.isNotEmpty()) {
                emitMessage("Imported ${imported.size} local audio file(s)")
                _activeTab.value = NavTab.LIBRARY
                _libraryFilter.value = LibraryFilter.OFFLINE
            }
        }
    }

    fun importFromSpotifyUrl(url: String, customName: String) {
        if (url.isBlank()) return
        viewModelScope.launch(crashGuard) {
            repo.updateConnectedSpotifyUrl(url)
            repo.importFromSpotifyUrl(url, customName, settings.value) { status ->
                _importStatus.value = status
            }
        }
    }

    fun importFromYouTubeUrl(url: String, customName: String) {
        if (url.isBlank()) return
        viewModelScope.launch(crashGuard) {
            repo.importFromYouTubeUrl(url, customName, settings.value) { status ->
                _importStatus.value = status
            }
        }
    }

    fun importFromDeezerUrl(url: String, customName: String) {
        if (url.isBlank()) return
        viewModelScope.launch(crashGuard) {
            repo.importFromDeezerUrl(url, customName, settings.value) { status ->
                _importStatus.value = status
            }
        }
    }

    fun importFromRawText(rawText: String, fileNameHint: String, customName: String) {
        viewModelScope.launch(crashGuard) {
            repo.importFromRawContent(rawText, fileNameHint, customName, settings.value) { status ->
                _importStatus.value = status
            }
        }
    }

    fun searchArtistByName(artistName: String) {
        val clean = artistName.trim()
        if (clean.isBlank()) return
        _activeTab.value = NavTab.SEARCH
        _searchState.update { it.copy(query = clean, filter = SearchFilter.ALL) }
        executeSearch()
    }

    fun getPluginList(s: AudioSettings): List<SourcePlugin> = listOf(
        SourcePlugin(
            id = "audius",
            name = "Audius Open Network",
            originProject = "AudiusProject/audius-protocol",
            description = "Full-length ad-free independent MP3 streams. Zero API key.",
            enabled = s.audiusEnabled,
            priority = 1,
            repoUrl = "https://github.com/AudiusProject/audius-protocol",
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "deezer",
            name = "Deezer Public Catalog",
            originProject = "Deezer Open API",
            description = "Global charts, artist top tracks, public playlist/album import & MP3 previews. Zero API key.",
            enabled = s.deezerEnabled,
            priority = 2,
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "radio_browser",
            name = "Radio Browser Live",
            originProject = "segler-alex/radiobrowser-api-rust",
            description = "Community live internet radio streams (HTTPS). Zero API key.",
            enabled = s.radioBrowserEnabled,
            priority = 3,
            repoUrl = "https://github.com/segler-alex/radiobrowser-api-rust",
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "archive",
            name = "Internet Archive Audio",
            originProject = "internetarchive/dweb-archive",
            description = "Open-access full-length audio recordings & live sets. Zero API key.",
            enabled = s.archiveEnabled,
            priority = 4,
            repoUrl = "https://github.com/internetarchive/dweb-archive",
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "lrclib",
            name = "LRCLIB Synced Lyrics",
            originProject = "tranxuanthang/lrclib",
            description = "Open-source line-synced LRC karaoke lyrics. Zero API key.",
            enabled = s.lrclibEnabled,
            priority = 5,
            repoUrl = "https://github.com/tranxuanthang/lrclib",
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "itunes",
            name = "iTunes Audio Catalog",
            originProject = "BitChord",
            description = "Global track metadata, 600px cover art & AAC previews. Zero API key.",
            enabled = s.itunesEnabled,
            priority = 6,
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "youtube_music",
            name = "YouTube Music Bridge",
            originProject = "BitChord-PC + Nuclear",
            description = "Public playlist metadata import & 1-tap re-sync (audio-only).",
            enabled = s.youtubeMusicEnabled,
            priority = 7,
            zeroApiKey = true,
        ),
        SourcePlugin(
            id = "local",
            name = "Device Audio Vault",
            originProject = "BitChord + Nuclear",
            description = "Zero-permission SAF import for local FLAC, MP3, M4A, OGG & WAV.",
            enabled = true,
            priority = 8,
            zeroApiKey = true,
        ),
    )

    fun formatRichPresence(): String {
        val t = playback.value.currentTrack ?: return "Idle on Gost Music (Audio-Only)"
        val route = playback.value.outputRoute.label
        return "Listening to ${t.title} by ${t.artist} [${t.displayQuality} • $route] via Gost Music"
    }

    fun updateCrossfade(sec: Int) = viewModelScope.launch(crashGuard) { repo.updateCrossfade(sec) }
    fun updateGapless(enabled: Boolean) = viewModelScope.launch(crashGuard) { repo.updateGapless(enabled) }
    fun updateAutomix(enabled: Boolean) = viewModelScope.launch(crashGuard) { repo.updateAutomix(enabled) }
    fun updateSkipSilence(enabled: Boolean) = viewModelScope.launch(crashGuard) { repo.updateSkipSilence(enabled) }
    fun updateEndlessRadio(enabled: Boolean) = viewModelScope.launch(crashGuard) { repo.updateEndlessRadio(enabled) }
    fun updateSpeed(speed: Float) = viewModelScope.launch(crashGuard) { repo.updateSpeed(speed) }
    fun selectEqPreset(preset: EqPreset) = viewModelScope.launch(crashGuard) { repo.updateEqPreset(preset) }
    fun updateEqBand(index: Int, factor: Float) = viewModelScope.launch(crashGuard) {
        repo.updateEqBand(index, factor, settings.value.eqBands)
    }
    fun updateBassBoost(strength: Int) = viewModelScope.launch(crashGuard) { repo.updateBassBoost(strength) }
    fun nudgeLyricsOffset(deltaMs: Long) = viewModelScope.launch(crashGuard) {
        repo.updateLyricsOffset(settings.value.lyricsOffsetMs + deltaMs)
    }
    fun resetLyricsOffset() = viewModelScope.launch(crashGuard) { repo.updateLyricsOffset(0L) }
    fun updateLyricsFontScale(scale: Float) = viewModelScope.launch(crashGuard) { repo.updateLyricsFontScale(scale) }
    fun setSleepTimer(option: SleepTimerOption) = player.setSleepTimer(option)
    fun toggleSourcePlugin(id: String, enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateSourceEnabled(id, enabled)
    }
    fun saveListenBrainz(token: String, enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateListenBrainz(token, enabled)
        emitMessage(if (enabled && token.isNotBlank()) "ListenBrainz scrobbling enabled" else "ListenBrainz updated")
    }
    fun syncPendingScrobbles() = viewModelScope.launch(crashGuard) {
        val sent = repo.flushPendingScrobbles(settings.value)
        emitMessage(if (sent > 0) "Synced $sent pending scrobble(s)" else "No pending scrobbles synced")
    }
    fun saveLastFm(apiKey: String, username: String, enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateLastFm(apiKey, username, enabled)
        emitMessage("Last.fm settings saved")
    }
    fun saveResonance(url: String, token: String, enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateResonance(url, token, enabled)
        emitMessage("Resonance server config saved")
    }
    fun toggleKaraokeMode(enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateKaraoke(enabled)
        emitMessage(if (enabled) "Karaoke vocal reduction ON (Automix paused)" else "Karaoke mode OFF")
    }
    fun toggleNormalization(enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateNormalization(enabled)
    }
    fun togglePrefetchNext(enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updatePrefetchNext(enabled)
    }
    fun selectSourcePriority(priority: SourcePriority) = viewModelScope.launch(crashGuard) {
        repo.updateSourcePriority(priority)
        emitMessage("Source priority: ${priority.label}")
    }
    fun selectThemePreset(preset: ThemePreset) = viewModelScope.launch(crashGuard) {
        repo.updateThemePreset(preset)
        emitMessage("Theme: ${preset.label}")
    }

    fun clearOfflineCache() = viewModelScope.launch(crashGuard) {
        repo.clearOfflineCache()
        refreshCacheSize()
        emitMessage("Offline audio cache cleared")
    }

    private fun refreshCacheSize() {
        _cacheSizeMb.value = repo.getOfflineCacheSizeBytes() / (1024.0 * 1024.0)
    }

    fun saveProfileMeta(name: String, handle: String, bio: String) = viewModelScope.launch(crashGuard) {
        repo.updateProfileMeta(name, handle, bio)
        emitMessage("Profile updated")
    }

    /**
     * Persists a picked profile photo. The picker's `content://` URI only carries a temporary read
     * grant, so it is copied into app storage first; an empty [uri] clears the avatar.
     */
    fun updateProfileAvatar(uri: String) = viewModelScope.launch(crashGuard) {
        if (uri.isBlank()) {
            repo.updateProfileAvatar("")
            repo.clearProfileAvatarFiles()
            emitMessage("Profile photo cleared")
            return@launch
        }
        val durable = repo.importProfileAvatar(uri)
        if (durable.isBlank()) {
            emitMessage("Could not read that image — pick another photo")
            return@launch
        }
        repo.updateProfileAvatar(durable)
        emitMessage("Profile photo updated")
    }

    fun updateProfileBadge(index: Int) = viewModelScope.launch(crashGuard) {
        repo.updateProfileBadge(index)
    }

    fun toggleProfileCategory(category: String) = viewModelScope.launch(crashGuard) {
        val current = userProfile.value.categories
        val next = if (current.any { it.equals(category, ignoreCase = true) }) {
            current.filterNot { it.equals(category, ignoreCase = true) }
        } else {
            current + category
        }
        repo.updateProfileCategories(next)
    }

    fun addCustomCategory(raw: String) = viewModelScope.launch(crashGuard) {
        val clean = raw.trim()
        if (clean.isBlank()) return@launch
        val current = userProfile.value.categories
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            repo.updateProfileCategories(current + clean)
            emitMessage("Added category \"$clean\"")
        }
    }

    fun toggleProfileSinger(singer: String) = viewModelScope.launch(crashGuard) {
        val current = userProfile.value.favoriteSingers
        val next = if (current.any { it.equals(singer, ignoreCase = true) }) {
            current.filterNot { it.equals(singer, ignoreCase = true) }
        } else {
            current + singer
        }
        repo.updateProfileSingers(next)
    }

    fun addCustomSinger(raw: String) = viewModelScope.launch(crashGuard) {
        val clean = raw.trim()
        if (clean.isBlank()) return@launch
        val current = userProfile.value.favoriteSingers
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            repo.updateProfileSingers(current + clean)
            emitMessage("Added singer \"$clean\"")
        }
    }

    fun toggleProfileLanguage(language: String) = viewModelScope.launch(crashGuard) {
        val current = userProfile.value.languages
        val next = if (current.any { it.equals(language, ignoreCase = true) }) {
            current.filterNot { it.equals(language, ignoreCase = true) }
        } else {
            current + language
        }
        repo.updateProfileLanguages(next)
    }

    fun addCustomLanguage(raw: String) = viewModelScope.launch(crashGuard) {
        val clean = raw.trim()
        if (clean.isBlank()) return@launch
        val current = userProfile.value.languages
        if (current.none { it.equals(clean, ignoreCase = true) }) {
            repo.updateProfileLanguages(current + clean)
            emitMessage("Added language \"$clean\"")
        }
    }

    fun updateProfileAutoTune(enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateProfileAutoTune(enabled)
        if (enabled) refreshForYou()
    }

    fun updateProfileExplicit(enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateProfileExplicit(enabled)
        if (userProfile.value.autoTuneHome) refreshForYou()
    }

    fun updateProfilePreferFullLength(enabled: Boolean) = viewModelScope.launch(crashGuard) {
        repo.updateProfilePreferFullLength(enabled)
        if (userProfile.value.autoTuneHome) refreshForYou()
    }

    fun applyTasteToHome() {
        refreshForYou()
        _activeTab.value = NavTab.HOME
        emitMessage("Tuned Home feed to ${userProfile.value.tasteSummaryBadge}")
    }

    fun playMyTasteMix() {
        viewModelScope.launch(crashGuard) {
            _isLoadingForYou.value = true
            val picks = runCatching {
                repo.fetchPersonalizedFeed(userProfile.value, settings.value)
            }.getOrDefault(emptyList())
            _forYouTracks.value = picks
            _isLoadingForYou.value = false
            if (picks.isNotEmpty()) {
                player.playQueue(picks, 0)
                openPlayer(PlayerPanel.ARTWORK)
                emitMessage("Playing your ${userProfile.value.tasteSummaryBadge} mix")
            } else {
                emitMessage("No tracks matched yet. Check connection or add another singer.")
            }
        }
    }

    fun formatTasteCard(): String {
        val p = userProfile.value
        val cats = p.categories.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "Open"
        val singers = p.favoriteSingers.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "Various"
        val langs = p.languages.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "Any"
        return buildString {
            appendLine("${p.displayName} (${p.handle}) — Gost Music Taste Card")
            appendLine("Vibe: ${p.tasteSummaryBadge}")
            appendLine("Categories: $cats")
            appendLine("Favorite Singers: $singers")
            appendLine("Languages: $langs")
            append("Audio-Only • Blood & Rust")
        }
    }

    fun resetProfile() = viewModelScope.launch(crashGuard) {
        repo.resetProfile()
        repo.clearProfileAvatarFiles()
        emitMessage("Profile reset to defaults")
        delay(80L)
        if (userProfile.value.autoTuneHome) refreshForYou()
    }

    /**
     * Queues a toast. The shared flow is buffered, so `tryEmit` never suspends; a failure only
     * happens when >32 messages are queued with no collector attached (screen off / backgrounded),
     * which used to be a silent drop.
     */
    fun emitMessage(msg: String) {
        if (!_messages.tryEmit(msg)) Log.w(TAG, "Dropped UI message: $msg")
    }

    override fun onCleared() {
        PlaybackRemote.clear()
        nowPlayingNotification.release()
        stopLanSync()
        lanSync.close()
        player.release()
        super.onCleared()
    }
}
