package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.ui.adaptive.LocalAppWindowClass
import com.example.ui.adaptive.LocalPerformanceProfile
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AudioSettings
import com.example.data.model.EqPreset
import com.example.data.model.PlayerPanel
import com.example.data.model.RepeatMode as GostRepeatMode
import com.example.data.model.SleepTimerOption
import com.example.data.model.Track
import com.example.player.PlaybackState
import com.example.ui.LyricsUiState
import com.example.ui.components.AudioWaveBars
import com.example.ui.components.LiquidAmbientBackdrop
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatTime
import com.example.ui.theme.GhostTextMuted
import com.example.ui.theme.GhostAccentContainer
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentDeep
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostSurface
import com.example.ui.theme.GhostAccentAlt
import com.example.ui.theme.GhostAccentAltContainer
import com.example.ui.theme.GhostAccentAltGlow
import com.example.ui.theme.GhostHairline
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NowPlayingSheet(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    settings: AudioSettings,
    lyricsState: LyricsUiState,
    activePanel: PlayerPanel,
    isLiked: Boolean,
    isDownloading: Boolean,
    onDismiss: () -> Unit,
    onSelectPanel: (PlayerPanel) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDownload: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
    onRefreshLyrics: (Track) -> Unit,
    onCopyFeedback: (String) -> Unit,
    onShare: (Track) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    onToggleEndlessRadio: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onUpdateEqBand: (Int, Float) -> Unit,
    onUpdateBassBoost: (Int) -> Unit,
    onUpdateSpeed: (Float) -> Unit,
    onUpdateCrossfade: (Int) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleAutomix: (Boolean) -> Unit,
    onToggleKaraoke: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onTogglePrefetchNext: (Boolean) -> Unit,
    onSetSleepTimer: (SleepTimerOption) -> Unit,
    onNudgeLyricsOffset: (Long) -> Unit,
    onResetLyricsOffset: () -> Unit,
    onUpdateLyricsScale: (Float) -> Unit,
) {
    val track = playback.currentTrack ?: return
    BackHandler { onDismiss() }

    // Adaptive player: full-bleed on phones, an inset glass panel on tablets / foldables /
    // desktop windows so the controls stay thumb- and pointer-reachable in one place.
    val windowClass = LocalAppWindowClass.current
    val performanceProfile = LocalPerformanceProfile.current
    val widePlayer = windowClass.isAtLeastMedium
    val panelShape = remember { RoundedCornerShape(32.dp) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Single cached ambient backdrop: no redundant opaque fill or full-screen
        // vignette blend stacked on top of it (both were full-screen overdraw passes).
        LiquidAmbientBackdrop(
            primaryColor = GhostAccent,
            secondaryColor = GhostAccentAlt,
            animate = playback.isPlaying && performanceProfile.ambientMotionEnabled,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = if (widePlayer) Alignment.Center else Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .then(
                    if (widePlayer) {
                        Modifier
                            .widthIn(max = windowClass.playerMaxWidth)
                            .fillMaxWidth()
                            .fillMaxHeight(0.94f)
                            .clip(panelShape)
                            .background(Color(0xD20B0709))
                            .border(0.8.dp, Color.White.copy(alpha = 0.08f), panelShape)
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
                .padding(horizontal = if (widePlayer) 32.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with Liquid Glass icon chips + quality/source capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("player_dismiss_button"),
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.cd_close), tint = GhostText, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.weight(1f))
                LiquidGlassSurface(
                    modifier = Modifier
                        .clickable { onSwitchSource(track) }
                        .padding(vertical = 0.dp),
                    shape = RoundedCornerShape(20.dp),
                    tintColor = Color(0x9E191114),
                    accentGlow = GhostAccent,
                    secondaryGlow = GhostAccentAlt,
                    elevation = 6.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.player_now_playing).uppercase(), style = MaterialTheme.typography.labelSmall, color = GhostTextMuted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(track.displayQuality, style = MaterialTheme.typography.labelMedium, color = GhostAccentAltGlow)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Outlined.SwapHoriz, "Switch audio source", tint = GhostAccentGlow, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                LiquidGlassIconButton(
                    onClick = { onInspectTrack(track) },
                    accentGlow = GhostAccentAlt,
                    modifier = Modifier.testTag("player_inspect_button"),
                ) {
                    Icon(Icons.Outlined.Info, "Track details", tint = GhostText, modifier = Modifier.size(19.dp))
                }
                LiquidGlassIconButton(onClick = { onShare(track) }) {
                    Icon(Icons.Outlined.Share, "Share", tint = GhostText, modifier = Modifier.size(18.dp))
                }
            }

            // Active Panel Content — isolated from scrubber clock unless LYRICS is open!
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(targetState = activePanel, label = "player_panel") { panel ->
                    when (panel) {
                        PlayerPanel.ARTWORK -> ArtworkPanel(track = track, isPlaying = playback.isPlaying)
                        PlayerPanel.LYRICS -> LyricsPanel(
                            track = track,
                            lyricsState = lyricsState,
                            positionMsFlow = positionMsFlow,
                            offsetMs = settings.lyricsOffsetMs,
                            fontScale = settings.lyricsFontScale,
                            karaokeEnabled = settings.karaokeModeEnabled,
                            onToggleKaraoke = { onToggleKaraoke(!settings.karaokeModeEnabled) },
                            onSeek = onSeek,
                            onRefresh = { onRefreshLyrics(track) },
                            onCopyFeedback = onCopyFeedback,
                            onNudgeOffset = onNudgeLyricsOffset,
                            onResetOffset = onResetLyricsOffset,
                            onScaleChange = onUpdateLyricsScale,
                        )
                        PlayerPanel.QUEUE -> QueuePanel(
                            queue = playback.queue,
                            currentIndex = playback.queueIndex,
                            endlessRadio = settings.endlessRadioEnabled,
                            onToggleRadio = onToggleEndlessRadio,
                            onPlayIndex = onPlayQueueIndex,
                            onRemoveIndex = onRemoveQueueIndex,
                        )
                        PlayerPanel.AUDIO_ENGINE -> AudioEnginePanel(
                            playback = playback,
                            settings = settings,
                            onSelectPreset = onSelectEqPreset,
                            onUpdateBand = onUpdateEqBand,
                            onUpdateBassBoost = onUpdateBassBoost,
                            onUpdateSpeed = onUpdateSpeed,
                            onUpdateCrossfade = onUpdateCrossfade,
                            onToggleGapless = onToggleGapless,
                            onToggleAutomix = onToggleAutomix,
                            onToggleKaraoke = onToggleKaraoke,
                            onToggleNormalization = onToggleNormalization,
                            onTogglePrefetchNext = onTogglePrefetchNext,
                            onSetSleepTimer = onSetSleepTimer,
                        )
                    }
                }
            }

            // Track Info + Heart + Add to Playlist
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.headlineMedium, color = GhostText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (track.album.isNotBlank()) "${track.artist} • ${track.album}" else track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GhostTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onAddToPlaylist(track) }) {
                    Icon(Icons.Outlined.PlaylistAdd, "Add to playlist", tint = GhostAccentAlt)
                }
                IconButton(onClick = onToggleLike, modifier = Modifier.testTag("player_like_button")) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (isLiked) GhostAccent else GhostText,
                    )
                }
            }

            if (playback.errorMessage != null) {
                Text(
                    text = playback.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Isolated high-FPS scrubber composable
            ScrubberSection(
                positionMsFlow = positionMsFlow,
                durationMs = playback.durationMs,
                onSeek = onSeek,
            )

            Spacer(Modifier.height(6.dp))

            // Primary Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("player_shuffle_button")) {
                    Icon(Icons.Rounded.Shuffle, stringResource(R.string.cd_shuffle), tint = if (playback.shuffleEnabled) GhostAccentGlow else GhostTextMuted)
                }
                IconButton(onClick = onPrevious, modifier = Modifier.testTag("player_prev_button")) {
                    Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.cd_previous), tint = GhostText, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        // Painted halo instead of a blurred RenderEffect shadow.
                        .drawBehind {
                            drawCircle(
                                color = GhostAccent.copy(alpha = 0.24f),
                                radius = size.minDimension / 2f + 6.dp.toPx(),
                            )
                        }
                        .clip(CircleShape)
                        .background(remember { Brush.linearGradient(listOf(GhostAccentGlow, GhostAccent, GhostAccentAlt)) })
                        .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp, color = GhostText)
                    } else {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (playback.isPlaying) R.string.cd_pause else R.string.cd_play),
                            tint = GhostText,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.testTag("player_next_button")) {
                    Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = GhostText, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("player_repeat_button")) {
                    Icon(
                        imageVector = if (playback.repeatMode == GostRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (playback.repeatMode != GostRepeatMode.OFF) GhostAccentGlow else GhostTextMuted,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Floating Liquid Glass Utility Dock
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                shape = RoundedCornerShape(28.dp),
                tintColor = Color(0xB8140D0F),
                accentGlow = GhostAccent,
                secondaryGlow = GhostAccentAlt,
                elevation = 14.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val activePillShape = remember { CircleShape }
                    IconButton(
                        onClick = { onSelectPanel(if (activePanel == PlayerPanel.LYRICS) PlayerPanel.ARTWORK else PlayerPanel.LYRICS) },
                        modifier = Modifier
                            .clip(activePillShape)
                            .background(if (activePanel == PlayerPanel.LYRICS) GhostAccent.copy(alpha = 0.28f) else Color.Transparent)
                            .testTag("player_lyrics_toggle"),
                    ) {
                        Icon(Icons.Outlined.Lyrics, stringResource(R.string.cd_lyrics), tint = if (activePanel == PlayerPanel.LYRICS) GhostText else GhostTextMuted)
                    }
                    IconButton(
                        onClick = { onSelectPanel(if (activePanel == PlayerPanel.AUDIO_ENGINE) PlayerPanel.ARTWORK else PlayerPanel.AUDIO_ENGINE) },
                        modifier = Modifier
                            .clip(activePillShape)
                            .background(if (activePanel == PlayerPanel.AUDIO_ENGINE) GhostAccentAlt.copy(alpha = 0.30f) else Color.Transparent)
                            .testTag("player_eq_toggle"),
                    ) {
                        Icon(Icons.Rounded.Equalizer, stringResource(R.string.cd_equalizer), tint = if (activePanel == PlayerPanel.AUDIO_ENGINE) GhostText else GhostTextMuted)
                    }
                    IconButton(
                        onClick = { onSelectPanel(if (activePanel == PlayerPanel.QUEUE) PlayerPanel.ARTWORK else PlayerPanel.QUEUE) },
                        modifier = Modifier
                            .clip(activePillShape)
                            .background(if (activePanel == PlayerPanel.QUEUE) GhostAccent.copy(alpha = 0.28f) else Color.Transparent)
                            .testTag("player_queue_toggle"),
                    ) {
                        Icon(Icons.Outlined.QueueMusic, stringResource(R.string.cd_queue), tint = if (activePanel == PlayerPanel.QUEUE) GhostText else GhostTextMuted)
                    }
                    IconButton(onClick = onToggleDownload, modifier = Modifier.testTag("player_download_button")) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = GhostAccentAlt)
                        } else {
                            Icon(
                                imageVector = if (track.isOfflineAvailable) Icons.Rounded.DownloadDone else Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.cd_download),
                                tint = if (track.isOfflineAvailable) GhostAccentAltGlow else GhostTextMuted,
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ScrubberSection(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    val positionMs by positionMsFlow.collectAsStateWithLifecycle()
    val isLiveStream = durationMs <= 0L
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }
    val duration = durationMs.coerceAtLeast(1L)
    val sliderValue = when {
        isLiveStream -> 1f
        isScrubbing -> scrubProgress
        else -> (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    Slider(
        value = sliderValue,
        enabled = !isLiveStream,
        onValueChange = {
            if (!isLiveStream) {
                isScrubbing = true
                scrubProgress = it
            }
        },
        onValueChangeFinished = {
            if (!isLiveStream) {
                onSeek((scrubProgress * duration).toLong())
                isScrubbing = false
            }
        },
        colors = SliderDefaults.colors(
            thumbColor = GhostText,
            activeTrackColor = GhostAccent,
            inactiveTrackColor = GhostHairline,
            disabledActiveTrackColor = GhostAccent.copy(alpha = 0.72f),
            disabledThumbColor = GhostAccentGlow,
        ),
        modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        if (isLiveStream) {
            Text("LIVE STREAM", style = MaterialTheme.typography.labelMedium, color = GhostAccentGlow)
            Text("∞", style = MaterialTheme.typography.labelMedium, color = GhostTextMuted)
        } else {
            Text(formatTime(if (isScrubbing) (scrubProgress * duration).toLong() else positionMs), style = MaterialTheme.typography.labelMedium, color = GhostTextMuted)
            Text(formatTime(durationMs), style = MaterialTheme.typography.labelMedium, color = GhostTextMuted)
        }
    }
}

@Composable
private fun ArtworkPanel(track: Track, isPlaying: Boolean) {
    val windowClass = LocalAppWindowClass.current
    val performanceProfile = LocalPerformanceProfile.current
    val artSize = when {
        windowClass.isAtLeastExpanded -> 352.dp
        windowClass.isAtLeastMedium -> 300.dp
        else -> 276.dp
    }
    val scale = if (isPlaying && performanceProfile.systemAnimationsEnabled) {
        val pulse = rememberInfiniteTransition(label = "art_pulse")
        pulse.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.022f,
            animationSpec = infiniteRepeatable(tween(1900), RepeatMode.Reverse),
            label = "art_scale",
        )
    } else null
    val borderBrush = remember(isPlaying) {
        Brush.linearGradient(
            listOf(
                GhostAccent.copy(alpha = if (isPlaying) 0.75f else 0.35f),
                GhostAccentAlt.copy(alpha = if (isPlaying) 0.6f else 0.3f),
            )
        )
    }
    val frameShape = remember { RoundedCornerShape(28.dp) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val s = scale?.value ?: 1f
                    scaleX = s
                    scaleY = s
                }
                .clip(frameShape)
                .border(width = 1.5.dp, brush = borderBrush, shape = frameShape)
                .padding(6.dp),
        ) {
            TrackArtwork(artworkUrl = track.artworkUrl, title = track.title, size = artSize, cornerRadius = 24.dp)
        }
        Spacer(Modifier.height(18.dp))
        AudioWaveBars(isPlaying = isPlaying, modifier = Modifier.size(120.dp, 24.dp), barCount = 11)
    }
}

@Composable
private fun LyricsPanel(
    track: Track,
    lyricsState: LyricsUiState,
    positionMsFlow: StateFlow<Long>,
    offsetMs: Long,
    fontScale: Float,
    karaokeEnabled: Boolean,
    onToggleKaraoke: () -> Unit,
    onSeek: (Long) -> Unit,
    onRefresh: () -> Unit,
    onCopyFeedback: (String) -> Unit,
    onNudgeOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onScaleChange: (Float) -> Unit,
) {
    val positionState = positionMsFlow.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val result = lyricsState.result
    val listState = rememberLazyListState()

    // Recompose ONLY when active lyric line index changes, not on every playback clock tick!
    val activeIdx by remember(result, offsetMs) {
        androidx.compose.runtime.derivedStateOf {
            if (result != null && result.isSynced) {
                val adjustedPos = positionState.value + offsetMs
                result.lines.indexOfLast { it.timeMs <= adjustedPos }.coerceAtLeast(0)
            } else -1
        }
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) {
            runCatching { listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        // Nuclear-inspired Lyrics Source, Offset, Scale, Copy & Retry Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(GhostContainerHigh)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = result?.provider ?: "LRCLIB",
                style = MaterialTheme.typography.labelMedium,
                color = GhostAccentAltGlow,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "-.1s",
                style = MaterialTheme.typography.labelMedium,
                color = GhostText,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onNudgeOffset(-100L) }.padding(horizontal = 6.dp, vertical = 6.dp),
            )
            Text(
                text = "%+.1fs".format(offsetMs / 1000f),
                style = MaterialTheme.typography.labelMedium,
                color = GhostAccentGlow,
                modifier = Modifier.clickable { onResetOffset() }.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            Text(
                text = "+.1s",
                style = MaterialTheme.typography.labelMedium,
                color = GhostText,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onNudgeOffset(100L) }.padding(horizontal = 6.dp, vertical = 6.dp),
            )
            Text(
                text = if (fontScale > 1.15f) "A-" else "A+",
                style = MaterialTheme.typography.labelMedium,
                color = GhostAccentAlt,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onScaleChange(if (fontScale > 1.15f) 1.0f else 1.25f) }.padding(horizontal = 6.dp, vertical = 6.dp),
            )
            IconButton(
                onClick = onToggleKaraoke,
                modifier = Modifier.testTag("lyrics_karaoke_button"),
            ) {
                Icon(
                    imageVector = if (karaokeEnabled) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Karaoke vocal reduction",
                    tint = if (karaokeEnabled) GhostAccentGlow else GhostTextMuted,
                    modifier = Modifier.size(19.dp),
                )
            }
            if (result != null && result.lines.isNotEmpty()) {
                IconButton(onClick = {
                    clipboard.setText(AnnotatedString(result.lines.joinToString("\n") { it.text }))
                    onCopyFeedback("Lyrics copied")
                }) {
                    Icon(Icons.Outlined.ContentCopy, "Copy lyrics", tint = GhostTextMuted, modifier = Modifier.size(16.dp))
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Outlined.Refresh, "Refresh lyrics", tint = GhostAccentAlt, modifier = Modifier.size(18.dp))
            }
        }
        if (karaokeEnabled) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Karaoke Vocal Reduction active — Automix paused while singing",
                style = MaterialTheme.typography.labelSmall,
                color = GhostAccentGlow,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        when {
            lyricsState.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = GhostAccent, strokeWidth = 2.5.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.player_lyrics_loading), color = GhostTextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            result == null || result.lines.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.player_lyrics_empty), color = GhostTextMuted, textAlign = TextAlign.Center)
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    itemsIndexed(result.lines) { idx, line ->
                        val isActive = result.isSynced && idx == activeIdx
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = (if (isActive) 22f else 17f).times(fontScale).sp,
                                lineHeight = (if (isActive) 29f else 23f).times(fontScale).sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isActive || !result.isSynced) GhostText else GhostTextMuted.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = result.isSynced) { onSeek((line.timeMs - offsetMs).coerceAtLeast(0L)) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuePanel(
    queue: List<Track>,
    currentIndex: Int,
    endlessRadio: Boolean,
    onToggleRadio: (Boolean) -> Unit,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(GhostContainerHigh)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.player_queue_radio), style = MaterialTheme.typography.titleSmall, color = GhostText)
                Text("Auto-queue similar tracks at end", style = MaterialTheme.typography.bodySmall, color = GhostTextMuted)
            }
            Switch(
                checked = endlessRadio,
                onCheckedChange = onToggleRadio,
                colors = SwitchDefaults.colors(checkedThumbColor = GhostText, checkedTrackColor = GhostAccent),
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(queue, key = { idx, t -> "q_${idx}_${t.id}" }, contentType = { _, _ -> "queue_item" }) { idx, track ->
                val isCurrent = idx == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) GhostAccentContainer.copy(alpha = 0.45f) else Color.Transparent)
                        .clickable { onPlayIndex(idx) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(track.artworkUrl, track.title, size = 44.dp, cornerRadius = 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = if (isCurrent) GhostAccentGlow else GhostText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, style = MaterialTheme.typography.bodySmall, color = GhostTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (!isCurrent) {
                        IconButton(onClick = { onRemoveIndex(idx) }) {
                            Icon(Icons.Rounded.Close, "Remove from queue", tint = GhostTextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioEnginePanel(
    playback: PlaybackState,
    settings: AudioSettings,
    onSelectPreset: (EqPreset) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBassBoost: (Int) -> Unit,
    onUpdateSpeed: (Float) -> Unit,
    onUpdateCrossfade: (Int) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onToggleAutomix: (Boolean) -> Unit,
    onToggleKaraoke: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onTogglePrefetchNext: (Boolean) -> Unit,
    onSetSleepTimer: (SleepTimerOption) -> Unit,
) {
    val freqLabels = remember { listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Real Output Route & Signal Path Card (BitChord-PC style)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GhostAccentContainer.copy(alpha = 0.4f))
                    .border(0.5.dp, GhostAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "SIGNAL PATH: ${playback.currentTrack?.codec ?: "PCM"} → ${playback.outputRoute.label.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = GhostAccentGlow,
                )
                Text(
                    text = "${playback.outputRoute.detail} • Audio-Only • Zero Video",
                    style = MaterialTheme.typography.labelSmall,
                    color = GhostAccentAltGlow,
                )
            }
        }

        item {
            Text(stringResource(R.string.player_eq_title), style = MaterialTheme.typography.titleLarge, color = GhostText)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EqPreset.entries) { preset ->
                    val selected = settings.eqPreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.displayName, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GhostAccentContainer,
                            selectedLabelColor = GhostAccentGlow,
                            containerColor = GhostContainerHigh,
                            labelColor = GhostTextMuted,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = GhostHairline,
                            selectedBorderColor = GhostAccent,
                        ),
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(GhostContainerHigh)
                    .padding(14.dp),
            ) {
                Text("5-Band Equalizer", style = MaterialTheme.typography.titleSmall, color = GhostText)
                Spacer(Modifier.height(6.dp))
                freqLabels.forEachIndexed { idx, hz ->
                    val value = settings.eqBands.getOrElse(idx) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(hz, style = MaterialTheme.typography.labelMedium, color = GhostAccentAltGlow, modifier = Modifier.width(52.dp))
                        Slider(
                            value = value,
                            onValueChange = { onUpdateBand(idx, it) },
                            valueRange = -1f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = GhostText,
                                activeTrackColor = GhostAccentAlt,
                                inactiveTrackColor = GhostHairline,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            EngineSliderCard(stringResource(R.string.player_eq_bass_boost), "${settings.bassBoostStrength / 10}%", settings.bassBoostStrength.toFloat(), 0f..1000f) { onUpdateBassBoost(it.toInt()) }
        }
        item {
            EngineSliderCard(stringResource(R.string.player_eq_speed), "%.2fx".format(settings.playbackSpeed), settings.playbackSpeed, 0.5f..2.0f) { onUpdateSpeed((it * 20).toInt() / 20f) }
        }
        item {
            EngineSliderCard(stringResource(R.string.player_eq_crossfade), if (settings.crossfadeSeconds == 0) "Off" else "${settings.crossfadeSeconds}s", settings.crossfadeSeconds.toFloat(), 0f..12f) { onUpdateCrossfade(it.toInt()) }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(GhostContainerHigh)
                    .padding(14.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.player_eq_gapless), style = MaterialTheme.typography.titleSmall, color = GhostText, modifier = Modifier.weight(1f))
                    Switch(checked = settings.gaplessEnabled, onCheckedChange = onToggleGapless, colors = SwitchDefaults.colors(checkedThumbColor = GhostText, checkedTrackColor = GhostAccent))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.player_eq_automix), style = MaterialTheme.typography.titleSmall, color = GhostText, modifier = Modifier.weight(1f))
                    Switch(checked = settings.automixEnabled, onCheckedChange = onToggleAutomix, colors = SwitchDefaults.colors(checkedThumbColor = GhostText, checkedTrackColor = GhostAccentAlt))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Karaoke Vocal Reduction", style = MaterialTheme.typography.titleSmall, color = GhostText, modifier = Modifier.weight(1f))
                    Switch(checked = settings.karaokeModeEnabled, onCheckedChange = onToggleKaraoke, colors = SwitchDefaults.colors(checkedThumbColor = GhostText, checkedTrackColor = GhostAccent))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Loudness Normalization", style = MaterialTheme.typography.titleSmall, color = GhostText, modifier = Modifier.weight(1f))
                    Switch(checked = settings.normalizationEnabled, onCheckedChange = onToggleNormalization, colors = SwitchDefaults.colors(checkedThumbColor = GhostText, checkedTrackColor = GhostAccentAlt))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Prefetch Next Stream", style = MaterialTheme.typography.titleSmall, color = GhostText, modifier = Modifier.weight(1f))
                    Switch(checked = settings.prefetchNextEnabled, onCheckedChange = onTogglePrefetchNext, colors = SwitchDefaults.colors(checkedThumbColor = GhostText, checkedTrackColor = GhostAccent))
                }
            }
        }

        item {
            Text(
                text = if (playback.sleepRemainingSec > 0) {
                    "Sleep Timer (${playback.sleepRemainingSec / 60}:${"%02d".format(playback.sleepRemainingSec % 60)} left)"
                } else stringResource(R.string.player_eq_sleep_timer),
                style = MaterialTheme.typography.titleSmall,
                color = GhostText,
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SleepTimerOption.entries) { opt ->
                    val selected = playback.sleepTimer == opt
                    FilterChip(
                        selected = selected,
                        onClick = { onSetSleepTimer(opt) },
                        label = { Text(opt.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GhostAccentAltContainer,
                            selectedLabelColor = GhostAccentAltGlow,
                            containerColor = GhostContainerHigh,
                            labelColor = GhostTextMuted,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineSliderCard(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GhostContainerHigh)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = GhostText)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = GhostAccentGlow)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = GhostText, activeTrackColor = GhostAccent, inactiveTrackColor = GhostHairline),
        )
    }
}
