package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AudioSettings
import com.example.data.model.ListeningStats
import com.example.data.model.NavTab
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.ui.components.BottomTab
import com.example.ui.components.FloatingBottomBar
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.LiquidAmbientBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalAppBackdrop
import com.example.ui.components.backdrop.backdrops.layerBackdrop
import com.example.ui.screens.AddToPlaylistDialog
import com.example.ui.screens.CreatePlaylistDialog
import com.example.ui.screens.EditPlaylistDialog
import com.example.data.model.HistoryItem
import com.example.data.model.LibraryFilter
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LanSyncDialog
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.ImportPlaylistSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListeningInsightsSheet
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsPluginsSheet
import com.example.ui.screens.SourceSwitcherDialog
import com.example.ui.screens.TrackInspectorDialog
import com.example.ui.theme.GhostTextMuted
import com.example.ui.theme.GhostAccentContainer
import com.example.ui.theme.GhostAccentDeep
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostSurface
import com.example.ui.theme.GhostBlack
import com.example.player.PlaybackState
import com.example.ui.adaptive.AppWindowClass
import com.example.ui.adaptive.LocalAppWindowClass
import com.example.ui.adaptive.LocalPerformanceProfile
import com.example.ui.adaptive.contentWidthLimit
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.launch

@Composable
fun GostMusicRoot(
    viewModel: GostViewModel,
    incomingSharedUrl: String? = null,
    onConsumedSharedUrl: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
    val librarySort by viewModel.librarySort.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val forYouTracks by viewModel.forYouTracks.collectAsStateWithLifecycle()
    val isLoadingForYou by viewModel.isLoadingForYou.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    // NOTE: positionMs and full playback are intentionally NOT collected here so
    // playback ticks and timer/EQ updates never recompose the app shell or screens!
    val playbackSnapshot by viewModel.playbackSnapshot.collectAsStateWithLifecycle()
    val screenPlayback = remember(playbackSnapshot) {
        PlaybackState(
            currentTrack = playbackSnapshot.currentTrack,
            isPlaying = playbackSnapshot.isPlaying,
        )
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
    val offlineTracks by viewModel.offlineTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val libraryAlbums by viewModel.libraryAlbums.collectAsStateWithLifecycle()
    val libraryArtists by viewModel.libraryArtists.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()
    val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsStateWithLifecycle()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val selectedPlaylistTracks by viewModel.selectedPlaylistTracks.collectAsStateWithLifecycle()
    val selectedAlbum by viewModel.selectedAlbum.collectAsStateWithLifecycle()
    val selectedArtist by viewModel.selectedArtist.collectAsStateWithLifecycle()
    val artistOnlineTracks by viewModel.artistOnlineTracks.collectAsStateWithLifecycle()
    val isLoadingArtistOnline by viewModel.isLoadingArtistOnline.collectAsStateWithLifecycle()
    val downloadingIds by viewModel.downloadingIds.collectAsStateWithLifecycle()
    val batchDownloadLabel by viewModel.batchDownloadLabel.collectAsStateWithLifecycle()
    val isSyncingPlaylist by viewModel.isSyncingPlaylist.collectAsStateWithLifecycle()
    val recommendationFeed by viewModel.recommendationFeed.collectAsStateWithLifecycle()
    val lanSyncState by viewModel.lanSyncState.collectAsStateWithLifecycle()
    val listeningInsights by viewModel.listeningInsights.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()

    var showCreatePlaylist by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var pendingImportPlaylistName by remember { mutableStateOf("") }
    var pendingExportText by remember { mutableStateOf<String?>(null) }

    val sortedLiked = remember(likedTracks, librarySort) { viewModel.sortTracks(likedTracks, librarySort) }
    val sortedOffline = remember(offlineTracks, librarySort) { viewModel.sortTracks(offlineTracks, librarySort) }
    val sortedPlaylistTracks = remember(selectedPlaylistTracks, librarySort) { viewModel.sortTracks(selectedPlaylistTracks, librarySort) }

    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.importLocalFiles(uris) }

    val playlistFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull().orEmpty()
                viewModel.importFromRawText(content, uri.lastPathSegment.orEmpty(), pendingImportPlaylistName)
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val payload = pendingExportText
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
            }.onSuccess { viewModel.emitMessage("Playlist exported") }
                .onFailure { viewModel.emitMessage("Export failed") }
        }
        pendingExportText = null
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.updateProfileAvatar(uri.toString())
        }
    }

    LaunchedEffect(incomingSharedUrl) {
        if (!incomingSharedUrl.isNullOrBlank()) {
            viewModel.openImporter(incomingSharedUrl)
            onConsumedSharedUrl()
        }
    }

    LaunchedEffect(Unit) {
        // Each message gets its own coroutine: showSnackbar suspends until dismissed, so a single
        // sequential collector made a burst of messages appear seconds apart.
        val snackbarScope = this
        viewModel.messages.collect { msg ->
            snackbarScope.launch { snackbarHostState.showSnackbar(msg) }
        }
    }

    BackHandler(enabled = activeTab != NavTab.HOME && !isPlayerExpanded && selectedPlaylist == null && selectedAlbum == null && selectedArtist == null) {
        viewModel.selectTab(NavTab.HOME)
    }

    fun shareTrack(track: Track) {
        val text = buildString {
            append("${track.title} — ${track.artist}")
            if (track.externalUrl.isNotBlank()) append("\n${track.externalUrl}")
            append("\nvia Ghost Music")
        }
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }, "Share track"))
    }

    fun sharePlaylist(playlist: Playlist) {
        scope.launch {
            val m3u = viewModel.exportPlaylist(playlist, asM3u = true)
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, playlist.name)
                putExtra(Intent.EXTRA_TEXT, m3u)
            }, "Share playlist"))
        }
    }

    fun shareTasteCard() {
        val text = viewModel.formatTasteCard()
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "My Ghost Music Taste Card")
            putExtra(Intent.EXTRA_TEXT, text)
        }, "Share Taste Card"))
    }

    fun shareInsightsCard() {
        val text = viewModel.formatInsightsCard()
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "My Ghost Music Listening Insights")
            putExtra(Intent.EXTRA_TEXT, text)
        }, "Share Listening Insights"))
    }

    val primaryAccent = remember(settings.themePreset) { Color(settings.themePreset.primaryHex) }
    val secondaryAccent = remember(settings.themePreset) { Color(settings.themePreset.secondaryHex) }
    val glowAccent = remember(settings.themePreset) { Color(settings.themePreset.glowHex) }

    val performanceProfile = viewModel.performanceProfile

    // The tab bar's destinations, in BitChord's order. Held here rather than
    // rebuilt per pass so the bar sees one stable list.
    //
    // The labels are read out before the `remember`, because `stringResource`
    // is a composable call and a `remember` block is not a composable scope.
    val homeLabel = stringResource(R.string.nav_home)
    val searchLabel = stringResource(R.string.nav_search)
    val radioLabel = stringResource(R.string.nav_radio)
    val libraryLabel = stringResource(R.string.nav_library)
    val profileLabel = stringResource(R.string.nav_profile)

    // The destinations the bar's positions stand for, in the same order as
    // `navTabs` below. Kept as its own list so the bar's own model — which is
    // BitChord's, and knows nothing about this app's navigation — stays
    // exactly as it was copied.
    val navTabOrder = remember {
        listOf(NavTab.HOME, NavTab.SEARCH, NavTab.RADIO, NavTab.LIBRARY, NavTab.PROFILE)
    }

    val navTabs = remember(homeLabel, searchLabel, radioLabel, libraryLabel, profileLabel) {
        listOf(
            BottomTab(homeLabel, Icons.Rounded.Home),
            BottomTab(searchLabel, Icons.Rounded.Search),
            BottomTab(radioLabel, Icons.Rounded.Radio),
            BottomTab(libraryLabel, Icons.Rounded.LibraryMusic),
            BottomTab(profileLabel, Icons.Rounded.Person),
        )
    }

    // The glass and motion switches are read by composables that are far
    // below anything that could pass them down, so they are copied out of the
    // settings store into the app-wide object they live on.
    LaunchedEffect(
        settings.liquidGlassEnabled,
        settings.glassPerformance,
        settings.reduceDynamicBlur,
        settings.reduceAnimation,
    ) {
        AppSettings.update(
            liquidGlass = settings.liquidGlassEnabled,
            glassPerformance = settings.glassPerformance,
            reduceDynamicBlur = settings.reduceDynamicBlur,
            reduceAnimation = settings.reduceAnimation,
        )
    }

    com.example.ui.theme.GostMusicTheme(themePreset = settings.themePreset) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Desktop / ChromeOS / DeX hardware-keyboard shortcuts. Only Ctrl-modified
            // combos are intercepted, so typing in search or text fields is untouched.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else if (event.key == Key.Escape) {
                    // Desktop/multi-window convention: Esc closes the expanded player.
                    if (isPlayerExpanded) {
                        viewModel.closePlayer()
                        true
                    } else {
                        false
                    }
                } else if (!event.isCtrlPressed) {
                    false
                } else {
                    when (event.key) {
                        Key.Spacebar -> {
                            viewModel.player.togglePlayPause()
                            true
                        }
                        Key.DirectionRight -> {
                            val duration = viewModel.playback.value.durationMs
                            val target = viewModel.positionMs.value + 10_000L
                            viewModel.player.seekTo(if (duration > 0L) target.coerceAtMost(duration) else target)
                            true
                        }
                        Key.DirectionLeft -> {
                            val target = viewModel.positionMs.value - 10_000L
                            viewModel.player.seekTo(target.coerceAtLeast(0L))
                            true
                        }
                        Key.DirectionDown -> {
                            viewModel.player.skipNext()
                            true
                        }
                        Key.DirectionUp -> {
                            viewModel.player.skipPrevious()
                            true
                        }
                        else -> false
                    }
                }
            },
    ) {
        val windowClass = AppWindowClass.fromWidth(maxWidth)
        val isWideScreen = windowClass.isAtLeastMedium
        // Short landscape/desktop windows get an icon-only rail so nothing clips.
        val compactRail = maxHeight < 560.dp
        CompositionLocalProvider(
            LocalAppWindowClass provides windowClass,
            LocalPerformanceProfile provides performanceProfile,
        ) {
        // Single cached ambient backdrop; hidden while the full-screen player draws its own.
        // Continuous full-screen motion is skipped on low-RAM devices and when the system
        // asks for reduced motion, so every device gets the highest frame rate it can hold.
        if (!isPlayerExpanded) {
            LiquidAmbientBackdrop(
                primaryColor = primaryAccent,
                secondaryColor = secondaryAccent,
                animate = playbackSnapshot.isPlaying && performanceProfile.ambientMotionEnabled,
            )
        }

        val miniPlayerSpace = if (playbackSnapshot.currentTrack != null) 76.dp else 0.dp
        val dockSpace = if (isWideScreen) 0.dp else 84.dp
        val bottomOverlaySpace = miniPlayerSpace + dockSpace

        // The glass surfaces sample this layer. The page is recorded into it so
        // the nav bar and the mini player blur what is actually behind them
        // rather than a flat approximation of it.
        val appBackdrop = LocalAppBackdrop.current

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = bottomOverlaySpace + 12.dp),
                )
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                if (isWideScreen) {
                    GostNavigationRail(
                        activeTab = activeTab,
                        onSelectTab = viewModel::selectTab,
                        onOpenSettings = viewModel::openSettings,
                        showLabels = !compactRail,
                        accentPrimary = primaryAccent,
                        accentGlow = glowAccent,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(start = 10.dp, top = 12.dp, bottom = 12.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = innerPadding.calculateTopPadding().coerceAtLeast(0.dp))
                        // Recorded into the app backdrop so the glass nav bar and
                        // mini player blur what is actually behind them.
                        .layerBackdrop(appBackdrop),
                ) {
                    // Content scrolls seamlessly behind the translucent floating glass capsules
                    val contentBottom = bottomOverlaySpace + 26.dp
                    // Wide windows keep a readable, centred column instead of stretching
                    // phone-scale rows across a desktop monitor.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .contentWidthLimit(windowClass)
                            .align(Alignment.TopCenter),
                    ) {
                        when (activeTab) {
                            NavTab.HOME -> HomeScreen(
                                homeState = homeState,
                                forYouTracks = forYouTracks,
                                forYouBadge = userProfile.tasteSummaryBadge,
                                isLoadingForYou = isLoadingForYou,
                                history = history,
                                playback = screenPlayback,
                                likedIds = likedIds,
                                downloadingIds = downloadingIds,
                                bottomPadding = contentBottom,
                                onRetry = viewModel::refreshHome,
                                onOpenSettings = viewModel::openSettings,
                                onOpenProfile = { viewModel.selectTab(NavTab.PROFILE) },
                                onPlayFromList = viewModel::playFromList,
                                onToggleLike = viewModel::toggleLike,
                                onPlayNext = viewModel::playNext,
                                onAddToPlaylist = { addToPlaylistTrack = it },
                                onToggleDownload = viewModel::toggleDownload,
                                onShare = ::shareTrack,
                                onSwitchSource = viewModel::openSourceSwitcher,
                                onInspectTrack = viewModel::openInspector,
                                recommendationFeed = recommendationFeed,
                                onSelectMood = viewModel::selectMood,
                                onOpenHistory = {
                                    viewModel.selectLibraryFilter(LibraryFilter.HISTORY)
                                    viewModel.selectTab(NavTab.LIBRARY)
                                },
                            )

                            NavTab.SEARCH -> SearchScreen(
                                searchState = searchState,
                                genres = viewModel.browseGenres,
                                playback = screenPlayback,
                                likedIds = likedIds,
                                downloadingIds = downloadingIds,
                                bottomPadding = contentBottom,
                                onQueryChange = viewModel::onSearchQueryChange,
                                onSubmitSearch = viewModel::executeSearch,
                                onFilterChange = viewModel::onSearchFilterChange,
                                onGenreClick = viewModel::searchGenre,
                                onOpenSettings = viewModel::openSettings,
                                onPlayFromList = viewModel::playFromList,
                                onToggleLike = viewModel::toggleLike,
                                onPlayNext = viewModel::playNext,
                                onAddToPlaylist = { addToPlaylistTrack = it },
                                onToggleDownload = viewModel::toggleDownload,
                                onShare = ::shareTrack,
                                onSwitchSource = viewModel::openSourceSwitcher,
                                onInspectTrack = viewModel::openInspector,
                            )

                            NavTab.RADIO -> RadioScreen(
                                mixes = recommendationFeed.mixes,
                                selectedMoodId = recommendationFeed.selectedMoodId,
                                selectedMoodTracks = recommendationFeed.selectedMoodTracks,
                                playwright = recommendationFeed.recents,
                                playback = screenPlayback,
                                likedIds = likedIds,
                                downloadingIds = downloadingIds,
                                bottomPadding = contentBottom,
                                onSelectMood = viewModel::selectMood,
                                onPlayFromList = viewModel::playFromList,
                                onToggleLike = viewModel::toggleLike,
                                onPlayNext = viewModel::playNext,
                                onAddToPlaylist = { addToPlaylistTrack = it },
                                onToggleDownload = viewModel::toggleDownload,
                                onShare = ::shareTrack,
                                onSwitchSource = viewModel::openSourceSwitcher,
                                onInspectTrack = viewModel::openInspector,
                                onOpenSettings = viewModel::openSettings,
                            )

                            NavTab.LIBRARY -> LibraryScreen(
                                activeFilter = libraryFilter,
                                librarySort = librarySort,
                                playlists = playlists,
                                albums = libraryAlbums,
                                artists = libraryArtists,
                                likedTracks = sortedLiked,
                                offlineTracks = sortedOffline,
                                history = history,
                                selectedPlaylist = selectedPlaylist,
                                selectedPlaylistTracks = sortedPlaylistTracks,
                                selectedAlbum = selectedAlbum,
                                selectedArtist = selectedArtist,
                                artistOnlineTracks = artistOnlineTracks,
                                isLoadingArtistOnline = isLoadingArtistOnline,
                                playback = screenPlayback,
                                likedIds = likedIds,
                                downloadingIds = downloadingIds,
                                batchDownloadLabel = batchDownloadLabel,
                                isSyncingPlaylist = isSyncingPlaylist,
                                bottomPadding = contentBottom,
                                onFilterChange = viewModel::selectLibraryFilter,
                                onSortChange = viewModel::setLibrarySort,
                                onNewPlaylist = { showCreatePlaylist = true },
                                onPickLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) },
                                onOpenSettings = viewModel::openSettings,
                                onOpenPlaylist = viewModel::openPlaylist,
                                onClosePlaylist = viewModel::closePlaylistDetail,
                                onEditPlaylist = { editingPlaylist = it },
                                onDuplicatePlaylist = viewModel::duplicatePlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onResyncPlaylist = viewModel::resyncSpotifyPlaylist,
                                onOpenAlbum = viewModel::openAlbum,
                                onCloseAlbum = viewModel::closeAlbumDetail,
                                onOpenArtist = viewModel::openArtist,
                                onOpenArtistByName = viewModel::openArtistByName,
                                onCloseArtist = viewModel::closeArtistDetail,
                                onClearHistory = viewModel::clearHistory,
                                onStartRadio = viewModel::startRadioFromSeed,
                                onDownloadPlaylistOffline = viewModel::downloadPlaylistOffline,
                                onExportPlaylist = { pl, asM3u ->
                                    scope.launch {
                                        pendingExportText = viewModel.exportPlaylist(pl, asM3u)
                                        val ext = if (asM3u) "m3u" else "json"
                                        exportFileLauncher.launch("${pl.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.$ext")
                                    }
                                },
                                onBackupLibrary = {
                                    scope.launch {
                                        pendingExportText = viewModel.exportLibraryBackup()
                                        exportFileLauncher.launch("gost_music_backup.json")
                                    }
                                },
                                onSharePlaylist = ::sharePlaylist,
                                onRemoveFromPlaylist = viewModel::removeTrackFromPlaylist,
                                onPlayFromList = viewModel::playFromList,
                                onShuffleList = { list -> viewModel.playFromList(list.shuffled(), 0) },
                                onToggleLike = viewModel::toggleLike,
                                onPlayNext = viewModel::playNext,
                                onAddToPlaylist = { addToPlaylistTrack = it },
                                onToggleDownload = viewModel::toggleDownload,
                                onShareTrack = ::shareTrack,
                                onSwitchSource = viewModel::openSourceSwitcher,
                                onInspectTrack = viewModel::openInspector,
                                insights = listeningInsights,
                                topArtist = listeningStats.topArtist,
                                memberSince = rememberMemberSince(history),
                                localTrackCount = localTracks.size,
                            )

                            NavTab.PROFILE -> ProfileScreen(
                                profile = userProfile,
                                stats = listeningStats,
                                isLoadingForYou = isLoadingForYou,
                                bottomPadding = contentBottom,
                                onOpenImporter = { viewModel.openImporter() },
                                onOpenSettings = viewModel::openSettings,
                                onOpenInsights = viewModel::openInsights,
                                onPickAvatar = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearAvatar = { viewModel.updateProfileAvatar("") },
                                onSaveMeta = viewModel::saveProfileMeta,
                                onSelectBadge = viewModel::updateProfileBadge,
                                onToggleCategory = viewModel::toggleProfileCategory,
                                onAddCategory = viewModel::addCustomCategory,
                                onToggleSinger = viewModel::toggleProfileSinger,
                                onAddSinger = viewModel::addCustomSinger,
                                onToggleLanguage = viewModel::toggleProfileLanguage,
                                onAddLanguage = viewModel::addCustomLanguage,
                                onToggleAutoTune = viewModel::updateProfileAutoTune,
                                onToggleExplicit = viewModel::updateProfileExplicit,
                                onTogglePreferFullLength = viewModel::updateProfilePreferFullLength,
                                onPlayTasteMix = viewModel::playMyTasteMix,
                                onApplyTasteToHome = viewModel::applyTasteToHome,
                                onShareTasteCard = ::shareTasteCard,
                                onResetProfile = viewModel::resetProfile,
                            )
                        }
                    }

                    if (!isWideScreen) {
                        // Subtle bottom vignette + floating BitChord Liquid Glass Mini-Player & Pill Nav Dock
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, GhostBlack.copy(alpha = 0.55f), GhostBlack.copy(alpha = 0.85f))
                                    )
                                )
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(bottom = 4.dp),
                        ) {
                            FloatingMiniPlayerHost(
                                viewModel = viewModel,
                                likedIds = likedIds,
                            )
                            // BitChord's floating glass tab bar: a pill with a
                            // selection that travels between the tabs, stretching
                            // as it goes, and a drag that changes tab.
                            FloatingBottomBar(
                                tabs = navTabs,
                                selectedIndex = navTabOrder.indexOf(activeTab).coerceAtLeast(0),
                                onTabSelected = { index ->
                                    navTabOrder.getOrNull(index)?.let(viewModel::selectTab)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        FloatingMiniPlayerHost(
                            viewModel = viewModel,
                            likedIds = likedIds,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .widthIn(max = 720.dp)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(bottom = 12.dp),
                        )
                    }
                }
            }
        }

        NowPlayingHost(
            viewModel = viewModel,
            isPlayerExpanded = isPlayerExpanded,
            settings = settings,
            likedIds = likedIds,
            downloadingIds = downloadingIds,
            onAddToPlaylist = { addToPlaylistTrack = it },
            onShare = ::shareTrack,
        )
        }   // CompositionLocalProvider
    }
    }

    ImportSheetHost(
        viewModel = viewModel,
        onPickPlaylistFile = { name ->
            pendingImportPlaylistName = name
            playlistFilePicker.launch(arrayOf("text/*", "application/json", "*/*"))
        },
    )

    SettingsSheetHost(
        viewModel = viewModel,
        settings = settings,
        stats = listeningStats,
        onBackupLibrary = {
            scope.launch {
                pendingExportText = viewModel.exportLibraryBackup()
                exportFileLauncher.launch("gost_music_backup.json")
            }
        },
        lanSyncRunning = lanSyncState.isRunning,
        onOpenLanSync = {
            viewModel.closeSettings()
            viewModel.openLanSync()
        },
    )

    InsightsSheetHost(
        viewModel = viewModel,
        likedIds = likedIds,
        onShareInsights = ::shareInsightsCard,
    )

    SourceSwitcherDialogHost(viewModel = viewModel)
    TrackInspectorDialogHost(viewModel = viewModel)
    LanSyncDialogHost(viewModel = viewModel)

    if (showCreatePlaylist) {
        CreatePlaylistDialog(onDismiss = { showCreatePlaylist = false }, onCreate = viewModel::createPlaylist)
    }

    editingPlaylist?.let { pl ->
        EditPlaylistDialog(
            playlist = pl,
            onDismiss = { editingPlaylist = null },
            onSave = { name, desc -> viewModel.renamePlaylist(pl, name, desc) },
        )
    }

    addToPlaylistTrack?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = playlists,
            onDismiss = { addToPlaylistTrack = null },
            onSelectPlaylist = { pl -> viewModel.addTrackToPlaylist(pl, track) },
            onCreateNew = { showCreatePlaylist = true },
        )
    }
}

/**
 * Modal sheets collect their own state flows so import progress, source health
 * pings, and insights recomputation never invalidate the main navigation tree.
 */
@Composable
private fun ImportSheetHost(
    viewModel: GostViewModel,
    onPickPlaylistFile: (String) -> Unit,
) {
    val showImporter by viewModel.showImporter.collectAsStateWithLifecycle()
    if (!showImporter) return
    val prefillImportUrl by viewModel.prefillImportUrl.collectAsStateWithLifecycle()
    val importStatus by viewModel.importStatus.collectAsStateWithLifecycle()
    ImportPlaylistSheet(
        prefillUrl = prefillImportUrl,
        importStatus = importStatus,
        onDismiss = viewModel::closeImporter,
        onImportSpotifyUrl = viewModel::importFromSpotifyUrl,
        onImportYouTubeUrl = viewModel::importFromYouTubeUrl,
        onImportDeezerUrl = viewModel::importFromDeezerUrl,
        onPickPlaylistFile = onPickPlaylistFile,
        onImportLines = { lines, name -> viewModel.importFromRawText(lines, "tracks.txt", name) },
    )
}

/** "MM/yy" of the earliest recorded play — the "member since" line on the stat card. */
@Composable
private fun rememberMemberSince(history: List<HistoryItem>): String = remember(history) {
    // No history yet → blank, so the card reads "ON THIS DEVICE" instead of claiming a join date.
    val oldest = history.minOfOrNull { it.playedAt } ?: return@remember ""
    java.text.SimpleDateFormat("MM/yy", java.util.Locale.US).format(java.util.Date(oldest))
}

/**
 * Hosts the "Listen together / Connect to PC" LAN sheet. The state lives in the ViewModel so
 * playback keeps syncing while the sheet is dismissed.
 */
@Composable
private fun LanSyncDialogHost(viewModel: GostViewModel) {
    val showLanSync by viewModel.showLanSync.collectAsStateWithLifecycle()
    if (!showLanSync) return
    val lanSyncState by viewModel.lanSyncState.collectAsStateWithLifecycle()
    val toast by viewModel.lanSyncToast.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toast) {
        if (!toast.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toast!!)
            viewModel.clearLanSyncToast()
        }
    }
    LanSyncDialog(
        state = lanSyncState,
        onStart = viewModel::startLanSync,
        onStop = viewModel::stopLanSync,
        onDismiss = viewModel::dismissLanSync,
        onCopy = viewModel::notifyLanSync,
    )
}

@Composable
private fun SettingsSheetHost(
    viewModel: GostViewModel,
    settings: AudioSettings,
    stats: ListeningStats,
    onBackupLibrary: () -> Unit,
    lanSyncRunning: Boolean = false,
    onOpenLanSync: () -> Unit = {},
) {
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    if (!showSettings) return
    val sourceHealthMap by viewModel.sourceHealthMap.collectAsStateWithLifecycle()
    val resonanceHealth by viewModel.resonanceHealth.collectAsStateWithLifecycle()
    val lastFmTestStatus by viewModel.lastFmTestStatus.collectAsStateWithLifecycle()
    val cacheSizeMb by viewModel.cacheSizeMb.collectAsStateWithLifecycle()
    SettingsPluginsSheet(
        settings = settings,
        plugins = remember(settings) { viewModel.getPluginList(settings) },
        healthMap = sourceHealthMap,
        resonanceHealth = resonanceHealth,
        lastFmTestStatus = lastFmTestStatus,
        stats = stats,
        cacheSizeMb = cacheSizeMb,
        richPresenceText = viewModel.formatRichPresence(),
        onDismiss = viewModel::closeSettings,
        onPingSources = viewModel::pingAllSources,
        onTogglePlugin = viewModel::toggleSourcePlugin,
        onSelectSourcePriority = viewModel::selectSourcePriority,
        onSelectThemePreset = viewModel::selectThemePreset,
        onSaveListenBrainz = viewModel::saveListenBrainz,
        onSyncPendingScrobbles = viewModel::syncPendingScrobbles,
        onSaveLastFm = viewModel::saveLastFm,
        onTestLastFm = viewModel::testLastFmConnection,
        onSaveResonance = viewModel::saveResonance,
        onPingResonance = viewModel::pingResonanceServer,
        onBackupLibrary = onBackupLibrary,
        onClearCache = viewModel::clearOfflineCache,
        onToggleEndlessRadio = viewModel::updateEndlessRadio,
        onToggleSkipSilence = viewModel::updateSkipSilence,
        onToggleNormalization = viewModel::toggleNormalization,
        onTogglePrefetchNext = viewModel::togglePrefetchNext,
        onToggleLiquidGlass = viewModel::setLiquidGlassEnabled,
        onToggleGlassPerformance = viewModel::setGlassPerformance,
        onToggleReduceDynamicBlur = viewModel::setReduceDynamicBlur,
        onToggleReduceAnimation = viewModel::setReduceAnimation,
        onOpenImporter = {
            viewModel.closeSettings()
            viewModel.openImporter()
        },
        onCopyFeedback = viewModel::emitMessage,
        lanSyncRunning = lanSyncRunning,
        onOpenLanSync = onOpenLanSync,
    )
}

@Composable
private fun InsightsSheetHost(
    viewModel: GostViewModel,
    likedIds: Set<String>,
    onShareInsights: () -> Unit,
) {
    val showInsights by viewModel.showInsights.collectAsStateWithLifecycle()
    if (!showInsights) return
    val insights by viewModel.listeningInsights.collectAsStateWithLifecycle()
    ListeningInsightsSheet(
        insights = insights,
        likedIds = likedIds,
        onDismiss = viewModel::closeInsights,
        onPlayTrack = { track -> viewModel.playFromList(listOf(track), 0) },
        onPlayFromList = viewModel::playFromList,
        onToggleLike = viewModel::toggleLike,
        onShareInsights = onShareInsights,
        onExploreHome = {
            viewModel.closeInsights()
            viewModel.selectTab(NavTab.HOME)
        },
    )
}

@Composable
private fun SourceSwitcherDialogHost(viewModel: GostViewModel) {
    val state by viewModel.sourceSwitcher.collectAsStateWithLifecycle()
    if (state.targetTrack == null) return
    SourceSwitcherDialog(
        state = state,
        onDismiss = viewModel::closeSourceSwitcher,
        onSelect = viewModel::applyAlternateSource,
    )
}

@Composable
private fun TrackInspectorDialogHost(viewModel: GostViewModel) {
    val track by viewModel.inspectorTrack.collectAsStateWithLifecycle()
    val t = track ?: return
    TrackInspectorDialog(
        track = t,
        onDismiss = viewModel::closeInspector,
        onSwitchSource = { viewModel.openSourceSwitcher(t) },
        onExploreArtist = viewModel::openArtistByName,
    )
}

/**
 * Isolated mini-player host: collects full [PlaybackState] so timer/EQ/buffering
 * updates only recompose this capsule, never the navigation shell or list screens.
 */
@Composable
private fun FloatingMiniPlayerHost(
    viewModel: GostViewModel,
    likedIds: Set<String>,
    modifier: Modifier = Modifier,
) {
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    FloatingMiniPlayer(
        playback = playback,
        positionMsFlow = viewModel.positionMs,
        isLiked = playback.currentTrack?.let { it.id in likedIds || it.isLiked } ?: false,
        onExpand = viewModel::openPlayer,
        onTogglePlayPause = viewModel.player::togglePlayPause,
        onNext = { viewModel.player.skipNext() },
        onPrevious = { viewModel.player.skipPrevious() },
        onToggleLike = { playback.currentTrack?.let(viewModel::toggleLike) },
        modifier = modifier,
    )
}

/**
 * Isolated full-screen player host: collects the full playback, lyrics, and panel
 * states only while the player can be shown, keeping the main UI tree unaffected.
 */
@Composable
private fun NowPlayingHost(
    viewModel: GostViewModel,
    isPlayerExpanded: Boolean,
    settings: AudioSettings,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    onAddToPlaylist: (Track) -> Unit,
    onShare: (Track) -> Unit,
) {
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val playerPanel by viewModel.playerPanel.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = isPlayerExpanded && playback.currentTrack != null,
        enter = slideInVertically(initialOffsetY = { it }),
        exit = slideOutVertically(targetOffsetY = { it }),
    ) {
        NowPlayingSheet(
            playback = playback,
            positionMsFlow = viewModel.positionMs,
            settings = settings,
            lyricsState = lyricsState,
            activePanel = playerPanel,
            isLiked = playback.currentTrack?.let { it.id in likedIds || it.isLiked } ?: false,
            isDownloading = playback.currentTrack?.id in downloadingIds,
            onDismiss = viewModel::closePlayer,
            onSelectPanel = viewModel::selectPlayerPanel,
            onTogglePlayPause = viewModel.player::togglePlayPause,
            onSeek = viewModel.player::seekTo,
            onNext = { viewModel.player.skipNext() },
            onPrevious = { viewModel.player.skipPrevious() },
            onToggleShuffle = viewModel.player::toggleShuffle,
            onCycleRepeat = viewModel.player::cycleRepeatMode,
            onToggleLike = { playback.currentTrack?.let(viewModel::toggleLike) },
            onToggleDownload = { playback.currentTrack?.let(viewModel::toggleDownload) },
            onAddToPlaylist = onAddToPlaylist,
            onSwitchSource = viewModel::openSourceSwitcher,
            onInspectTrack = viewModel::openInspector,
            onRefreshLyrics = { t -> viewModel.loadLyricsFor(t, forceRefresh = true) },
            onCopyFeedback = viewModel::emitMessage,
            onShare = onShare,
            onPlayQueueIndex = { idx -> viewModel.playFromList(playback.queue, idx) },
            onRemoveQueueIndex = viewModel.player::removeFromQueue,
            onToggleEndlessRadio = viewModel::updateEndlessRadio,
            onSelectEqPreset = viewModel::selectEqPreset,
            onUpdateEqBand = viewModel::updateEqBand,
            onUpdateBassBoost = viewModel::updateBassBoost,
            onUpdateSpeed = viewModel::updateSpeed,
            onUpdateCrossfade = viewModel::updateCrossfade,
            onToggleGapless = viewModel::updateGapless,
            onToggleAutomix = viewModel::updateAutomix,
            onToggleKaraoke = viewModel::toggleKaraokeMode,
            onToggleNormalization = viewModel::toggleNormalization,
            onTogglePrefetchNext = viewModel::togglePrefetchNext,
            onSetSleepTimer = viewModel::setSleepTimer,
            onNudgeLyricsOffset = viewModel::nudgeLyricsOffset,
            onResetLyricsOffset = viewModel::resetLyricsOffset,
            onUpdateLyricsScale = viewModel::updateLyricsFontScale,
        )
    }
}

@Composable
private fun GostNavigationRail(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onOpenSettings: () -> Unit = {},
    showLabels: Boolean = true,
    accentPrimary: Color = GhostAccentDeep,
    accentGlow: Color = GhostAccentGlow,
    modifier: Modifier = Modifier,
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        tintColor = Color(0xC9140D0F),
        accentGlow = accentPrimary,
        elevation = 14.dp,
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            contentColor = GhostText,
            // Readable icons + labels on tablets; compact icon rail only stays on medium.
            header = if (showLabels) {
                {
                    Column(
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "GOST",
                            style = MaterialTheme.typography.labelMedium,
                            color = GhostTextMuted,
                        )
                    }
                }
            } else {
                {}
            },
        ) {
            Spacer(Modifier.height(6.dp))
            NavTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val (label, icon) = when (tab) {
                    NavTab.HOME -> stringResource(R.string.nav_home) to if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                    NavTab.SEARCH -> stringResource(R.string.nav_search) to if (selected) Icons.Rounded.Search else Icons.Outlined.Search
                    NavTab.RADIO -> stringResource(R.string.nav_radio) to if (selected) Icons.Rounded.Radio else Icons.Outlined.Radio
                    NavTab.LIBRARY -> stringResource(R.string.nav_library) to if (selected) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
                    NavTab.PROFILE -> stringResource(R.string.nav_profile) to if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                }
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(icon, contentDescription = label) },
                    label = if (showLabels) {
                        { Text(label) }
                    } else {
                        null
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = accentGlow,
                        selectedTextColor = GhostText,
                        indicatorColor = accentPrimary.copy(alpha = 0.35f),
                        unselectedIconColor = GhostTextMuted,
                        unselectedTextColor = GhostTextMuted,
                    ),
                )
            }
            if (showLabels) {
                Spacer(Modifier.weight(1f))
            } else {
                Spacer(Modifier.height(8.dp))
            }
            NavigationRailItem(
                selected = false,
                onClick = onOpenSettings,
                icon = { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.cd_settings), tint = GhostTextMuted) },
                label = if (showLabels) {
                    { Text(stringResource(R.string.cd_settings), color = GhostTextMuted) }
                } else {
                    null
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = accentGlow,
                    selectedTextColor = GhostText,
                    indicatorColor = accentPrimary.copy(alpha = 0.35f),
                    unselectedIconColor = GhostTextMuted,
                    unselectedTextColor = GhostTextMuted,
                ),
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}
