package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.Track
import com.example.player.PlaybackState
import com.example.recommend.Mood
import com.example.recommend.MoodMix
import com.example.ui.components.CollectionCard
import com.example.ui.components.HeroPickCard
import com.example.ui.components.MoodChipRow
import com.example.ui.components.ShowcaseSectionHeader
import com.example.ui.components.TrackRow
import com.example.ui.theme.AshRose
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BloodGlow
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.OxidizedRust
import com.example.ui.theme.RustGlow
import com.example.ui.theme.RustHairline

/**
 * Radio tab — BitChord-style mix stations built **entirely on-device** from the listener's
 * own likes, play history, offline vault and taste profile (see [com.example.recommend.LocalRecommender]).
 * No recommendation API, no account, no network round-trip: the mixes exist offline.
 */
@Composable
fun RadioScreen(
    mixes: List<MoodMix>,
    selectedMoodId: String?,
    selectedMoodTracks: List<Track>,
    playwright: List<Track>,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    bottomPadding: Dp,
    onSelectMood: (Mood?) -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShare: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val moods = remember(mixes) { mixes.map { it.mood } }
    val activeMood = remember(mixes, selectedMoodId) { moods.firstOrNull { it.id == selectedMoodId } }
    val activeTracks = if (selectedMoodTracks.isNotEmpty()) {
        selectedMoodTracks
    } else {
        remember(mixes, selectedMoodId) { mixes.firstOrNull { it.mood.id == selectedMoodId }?.tracks.orEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item(key = "radio_header", contentType = "header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Radio",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = BoneWhite,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("radio_settings_button")) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle everything",
                            tint = AshRose,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = "On-device stations · built from your library, no API",
                    style = MaterialTheme.typography.bodySmall,
                    color = AshRose,
                )
            }
        }

        item(key = "radio_moods", contentType = "chips") {
            MoodChipRow(
                moods = moods,
                selectedId = selectedMoodId,
                onSelect = onSelectMood,
            )
        }

        if (mixes.isEmpty()) {
            item(key = "radio_empty") {
                EmptyRadioState()
            }
        } else {
            item(key = "radio_mix_grid", contentType = "mix_grid") {
                MixGrid(
                    mixes = mixes.take(6),
                    onPlay = { mix -> onPlayFromList(mix.tracks, 0) },
                )
            }

            if (activeTracks.isNotEmpty()) {
                item(key = "radio_active_header") {
                    ShowcaseSectionHeader(
                        title = activeMood?.let { "${it.label} mix" } ?: "Today's mix",
                        actionText = "Shuffle",
                        onAction = { onPlayFromList(activeTracks.shuffled(), 0) },
                    )
                }
                itemsIndexed(
                    items = activeTracks.take(20),
                    key = { _, t -> "radio_${activeMood?.id ?: "mix"}_${t.id}" },
                    contentType = { _, _ -> "track" },
                ) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.id == track.id,
                        isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                        isLiked = track.id in likedIds || track.isLiked,
                        isDownloading = track.id in downloadingIds,
                        onClick = { onPlayFromList(activeTracks, idx) },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onToggleDownload = { onToggleDownload(track) },
                        onShare = { onShare(track) },
                        onSwitchSource = { onSwitchSource(track) },
                        onInspect = { onInspectTrack(track) },
                    )
                }
            }

            if (playwright.isNotEmpty()) {
                item(key = "radio_recent_header") {
                    ShowcaseSectionHeader(title = "Because you played", actionText = "Play all")
                }
                item(key = "radio_recent_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(playwright.take(10), key = { "played_${it.id}" }) { track ->
                            HeroPickCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                eyebrow = "Recently played",
                                onClick = { onPlayFromList(listOf(track), 0) },
                                cardWidth = 150.dp,
                                cardHeight = 190.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MixGrid(
    mixes: List<MoodMix>,
    onPlay: (MoodMix) -> Unit,
) {
    val columns = 2
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        mixes.chunked(columns).forEach { rowMixes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowMixes.forEach { mix ->
                    MixCard(
                        mix = mix,
                        onPlay = { onPlay(mix) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - rowMixes.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MixCard(
    mix: MoodMix,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(18.dp) }
    val accent = Color(mix.mood.accentHex)
    Box(
        modifier = modifier
            .height(148.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.18f), Color(0xFF150E10))
                )
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.12f), shape)
            .clickable(onClick = onPlay)
            .testTag("mix_card_${mix.mood.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = mix.mood.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = "${mix.tracks.size} tracks · ${mix.mood.hint}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = mix.tracks.take(2).joinToString(" · ") { it.artist },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(BloodCrimson.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play ${mix.mood.label} mix",
                tint = BoneWhite,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun EmptyRadioState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Radio needs a little listening data",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BoneWhite,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Like a few tracks, save something offline or just play music — your mixes are built on this device and appear here instantly. No accounts, no recommendation API.",
            style = MaterialTheme.typography.bodyMedium,
            color = AshRose,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(RustGlow.copy(alpha = 0.12f))
                .border(0.5.dp, RustHairline, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Shuffle, null, tint = OxidizedRust, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Tip: the Explore tab can seed your library",
                style = MaterialTheme.typography.labelMedium,
                color = RustGlow,
            )
        }
    }
}

/** Reusable cover carousel used by the Radio and Library overviews. */
@Composable
fun MixCarousel(
    mixes: List<MoodMix>,
    accentOf: (Mood) -> Color = { Color(it.accentHex) },
    onOpen: (MoodMix) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(mixes, key = { it.mood.id }) { mix ->
            CollectionCard(
                title = mix.mood.label,
                subtitle = "${mix.tracks.size} tracks",
                artworkUrl = mix.tracks.firstOrNull()?.artworkUrl.orEmpty(),
                onClick = { onOpen(mix) },
                size = 124.dp,
            )
        }
    }
}

private val accentPalette = listOf(BloodCrimson, RustGlow, BloodGlow)

/** Small helper so empty states keep the Blood & Rust accent rhythm. */
@Composable
fun accentFor(index: Int): Color = accentPalette[index % accentPalette.size]
