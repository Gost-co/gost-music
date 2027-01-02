package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.AudioSource
import com.example.data.model.Track
import com.example.player.PlaybackState
import com.example.ui.adaptive.LocalPerformanceProfile
import com.example.ui.haptics.Haptic
import com.example.ui.haptics.rememberHaptics
import com.example.ui.theme.GhostAccentContainer
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostGlassSurface
import com.example.ui.theme.GhostAccentAlt
import com.example.ui.theme.GhostAccentAltContainer
import com.example.ui.theme.GhostAccentAltGlow
import com.example.ui.theme.GhostHairline
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.sin

fun formatTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

/**
 * The brand bar: Ghost Music's mark and name, with the page's actions gathered
 * into one floating glass pill at the trailing end.
 *
 * The treatment is BitChord's frosted top bar — floating controls over the
 * page, no full-width pane behind them — carried over in
 * [FrostedTopBar].
 */
@Composable
fun GostBrandTopBar(
    subtitle: String? = null,
    onImportClick: (() -> Unit)? = null,
    showImportAction: Boolean = false,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The actions are gathered into one pill rather than each carrying its
    // own surface, so they read as a single object the way BitChord's do.
    val actions: List<ImageVector> = remember(showImportAction, onImportClick) {
        buildList {
            if (showImportAction && onImportClick != null) add(Icons.Rounded.LibraryAdd)
            add(Icons.Outlined.Settings)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BAR_GUTTER, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.gost_music_logo),
            contentDescription = stringResource(R.string.cd_app_logo),
            modifier = Modifier
                .size(TOP_CONTROL_SIZE)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, GhostHairline, RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Ghost Music",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(GhostAccentContainer.copy(alpha = 0.72f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.audio_only_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = GhostAccentGlow,
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(ACTION_GAP))
        FloatingActionsPill(
            actions = actions,
            contentDescription = stringResource(R.string.cd_settings),
            onAction = { index ->
                if (showImportAction && onImportClick != null && index == 0) {
                    onImportClick()
                } else {
                    onSettingsClick()
                }
            },
            modifier = Modifier.testTag("top_actions_pill"),
        )
    }
}

@Composable
fun TrackArtwork(
    artworkUrl: String,
    title: String,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = remember(size, density) { with(density) { size.roundToPx().coerceAtLeast(32) } }
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val fallbackBrush = remember {
        Brush.linearGradient(colors = listOf(GhostAccentContainer, GhostContainerHigh, GhostAccentAltContainer))
    }
    val borderColor = remember { GhostHairline.copy(alpha = 0.7f) }
    val imageRequest = remember(artworkUrl, sizePx, context) {
        if (artworkUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(artworkUrl)
                .size(sizePx, sizePx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .allowHardware(true)
                .build()
        } else null
    }
    val artDescription = "${stringResource(R.string.cd_album_art)}: $title"

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(fallbackBrush)
            .border(0.5.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = artDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                error = painterResource(R.drawable.gost_music_logo),
                placeholder = painterResource(R.drawable.gost_music_logo),
            )
        } else {
            Image(
                painter = painterResource(R.drawable.gost_music_logo),
                contentDescription = artDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.9f,
            )
        }
    }
}

@Composable
fun SourceBadge(track: Track) {
    val (bg, fg, label) = when {
        track.localPath != null && track.source != AudioSource.LOCAL -> Triple(GhostAccentAltContainer, GhostAccentAltGlow, "OFFLINE")
        track.source == AudioSource.LOCAL -> Triple(GhostAccentAltContainer, GhostAccentAltGlow, track.codec.ifBlank { "LOCAL" })
        track.source == AudioSource.RADIO -> Triple(GhostAccent.copy(alpha = 0.28f), GhostAccentGlow, "LIVE")
        track.source == AudioSource.ARCHIVE -> Triple(GhostAccentAltContainer.copy(alpha = 0.9f), GhostAccentAltGlow, "OPEN")
        track.source == AudioSource.AUDIUS -> Triple(GhostAccentContainer, GhostAccentGlow, "FULL")
        track.source == AudioSource.DEEZER -> Triple(GhostAccentContainer.copy(alpha = 0.85f), GhostAccentAltGlow, "DZR")
        track.source == AudioSource.IMPORTED -> Triple(GhostContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, "SYNC")
        else -> Triple(GhostContainerHigh, GhostAccentAlt, "AAC")
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

@Composable
fun AudioWaveBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 5,
) {
    val brush = remember { Brush.verticalGradient(listOf(GhostAccentGlow, GhostAccent, GhostAccentAlt)) }
    // Respect "Remove animations" / battery saver: hold a calm static waveform instead of
    // driving an infinite animation on every device.
    val animationsEnabled = LocalPerformanceProfile.current.systemAnimationsEnabled
    if (!isPlaying || !animationsEnabled) {
        Canvas(modifier = modifier) {
            val gap = 4.dp.toPx()
            val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
            val h = size.height * 0.22f
            val y = (size.height - h) / 2f
            for (i in 0 until barCount) {
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(i * (barWidth + gap), y),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "audio_wave")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )
    // Reading phase.value strictly inside Canvas draw lambda runs at 120fps without recomposing!
    Canvas(modifier = modifier) {
        val p = phase.value
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        for (i in 0 until barCount) {
            val wave = 0.24f + 0.72f * abs(sin(p + i * 0.85f))
            val h = size.height * wave
            val x = i * (barWidth + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    isDownloading: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleDownload: () -> Unit,
    onShare: () -> Unit,
    onSwitchSource: (() -> Unit)? = null,
    onInspect: (() -> Unit)? = null,
    extraRemoveAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val rowOverlayShape = remember { RoundedCornerShape(10.dp) }
    val activeCardShape = remember { RoundedCornerShape(16.dp) }
    val currentRowBg = remember { GhostAccentContainer.copy(alpha = 0.34f) }
    val currentBorderBrush = remember {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), GhostAccent.copy(alpha = 0.45f)))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isCurrent) {
                    Modifier
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .clip(activeCardShape)
                        .background(currentRowBg)
                        .border(0.75.dp, currentBorderBrush, activeCardShape)
                        .clickable(onClick = onClick)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                } else {
                    Modifier
                        .clickable(onClick = onClick)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                }
            )
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            TrackArtwork(artworkUrl = track.artworkUrl, title = track.title, size = 50.dp, cornerRadius = 10.dp)
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(rowOverlayShape)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPlaying) {
                        AudioWaveBars(isPlaying = true, modifier = Modifier.size(22.dp, 18.dp), barCount = 3)
                    } else {
                        Icon(Icons.Rounded.GraphicEq, null, tint = GhostAccentGlow, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isCurrent) GhostAccentGlow else GhostText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(track)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isDownloading) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = GhostAccentAlt)
            }
        } else {
            IconButton(onClick = onToggleLike) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (isLiked) GhostAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            if (menuExpanded) {
                DropdownMenu(
                    expanded = true,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = GhostContainerHigh,
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        leadingIcon = { Icon(Icons.Outlined.QueueMusic, null, tint = GhostAccentAlt) },
                        onClick = { menuExpanded = false; onPlayNext() },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.Outlined.PlaylistAdd, null, tint = GhostAccentAlt) },
                        onClick = { menuExpanded = false; onAddToPlaylist() },
                    )
                    if (onSwitchSource != null) {
                        DropdownMenuItem(
                            text = { Text("Switch Audio Source") },
                            leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null, tint = GhostAccentGlow) },
                            onClick = { menuExpanded = false; onSwitchSource() },
                        )
                    }
                    if (onInspect != null) {
                        DropdownMenuItem(
                            text = { Text("Track Details") },
                            leadingIcon = { Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = { menuExpanded = false; onInspect() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (track.isOfflineAvailable) "Remove Offline Copy" else "Save Offline") },
                        leadingIcon = {
                            Icon(
                                if (track.isOfflineAvailable) Icons.Rounded.DownloadDone else Icons.Outlined.Download,
                                null,
                                tint = if (track.isOfflineAvailable) GhostAccentGlow else GhostAccentAlt,
                            )
                        },
                        onClick = { menuExpanded = false; onToggleDownload() },
                    )
                    DropdownMenuItem(
                        text = { Text("Share Track") },
                        leadingIcon = { Icon(Icons.Outlined.Share, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        onClick = { menuExpanded = false; onShare() },
                    )
                    if (extraRemoveAction != null) {
                        DropdownMenuItem(
                            text = { Text("Remove from Playlist", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; extraRemoveAction() },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The floating mini player: the current track, its transport, and how far
 * through it is.
 *
 * Ported from BitChord's mini player, which floats as a pill directly above
 * the tab bar and carries the same shape as it — the two are one family, so
 * the pill's radius is half its height rather than a fixed corner.
 *
 * The progress is a liquid level rising inside the pill rather than a line
 * along its bottom edge. A pill has no flat bottom for a line to sit on: the
 * edge curves away to nothing, so a line there would be clipped to a sliver
 * that grew from the middle. Filling the pill from the bottom reads as
 * progress and as liquid at the same time, which is the app's own language.
 */
@Composable
fun FloatingMiniPlayer(
    playback: PlaybackState,
    positionMsFlow: StateFlow<Long>,
    isLiked: Boolean,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    // BitChord / Apple Music-style Liquid Glass floating mini-player with swipe skip
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val miniShape = remember { RoundedCornerShape(percent = 50) }
    val playChipShape = remember { androidx.compose.foundation.shape.CircleShape }
    val playChipBg = remember {
        Brush.linearGradient(listOf(GhostAccentGlow.copy(alpha = 0.90f), GhostAccent.copy(alpha = 0.92f)))
    }
    val haptics = rememberHaptics()

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .graphicsLayer { translationX = dragOffsetX * 0.35f }
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragOffsetX < -90f) {
                            haptics.play(Haptic.SkipNext)
                            onNext()
                        } else if (dragOffsetX > 90f) {
                            haptics.play(Haptic.SkipPrevious)
                            onPrevious()
                        }
                        dragOffsetX = 0f
                    },
                    onDragCancel = { dragOffsetX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-160f, 160f)
                    },
                )
            }
            .clickable(onClick = onExpand)
            .testTag("mini_player"),
        shape = miniShape,
        tintColor = Color(0xC9170F12),
        accentGlow = GhostAccent,
        secondaryGlow = GhostAccentAlt,
        elevation = 16.dp,
    ) {
        // The liquid level, drawn behind the row so the glass above it still
        // shows through.
        MiniPlayerLiquidLevel(
            positionMsFlow = positionMsFlow,
            durationMs = playback.durationMs,
            modifier = Modifier.matchParentSize(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // A pill's ends are semicircles, so the edge nearest the
                // artwork is not the one beside it but the one curving away
                // above and below it. 12dp keeps the artwork clear of that
                // curve rather than jammed into it.
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackArtwork(artworkUrl = track.artworkUrl, title = track.title, size = 44.dp, cornerRadius = 12.dp)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = GhostText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${track.artist} • ${track.source.badge}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggleLike, modifier = Modifier.testTag("mini_like_button")) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (isLiked) GhostAccentGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.testTag("mini_play_pause_button")) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(playChipShape)
                        .background(playChipBg)
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), playChipShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = GhostText)
                    } else {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (playback.isPlaying) R.string.cd_pause else R.string.cd_play),
                            tint = GhostText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.testTag("mini_next_button")) {
                Icon(Icons.Rounded.SkipNext, stringResource(R.string.cd_next), tint = GhostText, modifier = Modifier.size(23.dp))
            }
        }
    }
}

/**
 * The level the track has reached, drawn as liquid filling the pill.
 *
 * Read in the draw phase, never in composition: the position changes many
 * times a second, and reading it during composition would recompose the
 * whole mini player on every tick. Held as a plain State so the read happens
 * only when the canvas is asked to draw.
 */
@Composable
private fun MiniPlayerLiquidLevel(
    positionMsFlow: StateFlow<Long>,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    // Held without delegation so reading .value strictly inside the draw
    // lambda skips recomposition completely.
    val positionState = positionMsFlow.collectAsStateWithLifecycle()
    val brush = remember {
        Brush.verticalGradient(
            colors = listOf(GhostAccentAlt.copy(alpha = 0.30f), GhostAccent.copy(alpha = 0.16f)),
        )
    }
    Canvas(modifier = modifier) {
        if (durationMs <= 0L) return@Canvas
        val fraction = (positionState.value.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        if (fraction <= 0f) return@Canvas
        val level = size.height * fraction
        drawRect(
            brush = brush,
            topLeft = Offset(0f, size.height - level),
            size = Size(size.width, level),
        )
    }
}
