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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HistoryItem
import com.example.data.model.Track
import com.example.recommend.Mood
import com.example.recommend.RecommendationFeed
import com.example.ui.components.CompactTrackTile
import com.example.ui.components.HeroPickCard
import com.example.ui.components.MoodChipRow
import com.example.ui.components.MoodTile
import com.example.ui.components.ShowcaseSectionHeader
import com.example.player.PlaybackState
import com.example.ui.HomeUiState
import com.example.ui.components.GostBrandTopBar
import com.example.ui.components.SourceBadge
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.GhostAccentContainer
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostSurface
import com.example.ui.theme.GhostAccentAlt
import com.example.ui.theme.GhostAccentAltContainer
import com.example.ui.theme.GhostAccentAltGlow
import com.example.ui.theme.GhostHairline

@Composable
fun HomeScreen(
    homeState: HomeUiState,
    forYouTracks: List<Track>,
    forYouBadge: String,
    isLoadingForYou: Boolean,
    history: List<HistoryItem>,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShare: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
    recommendationFeed: RecommendationFeed = RecommendationFeed(),
    onSelectMood: (Mood?) -> Unit = {},
    onOpenHistory: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item {
            GostBrandTopBar(
                subtitle = stringResource(R.string.app_tagline),
                onSettingsClick = onOpenSettings,
            )
        }

        item(key = "mood_chips") {
            if (recommendationFeed.moods.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                MoodChipRow(
                    moods = recommendationFeed.moods,
                    selectedId = recommendationFeed.selectedMoodId,
                    onSelect = onSelectMood,
                )
                Spacer(Modifier.height(4.dp))
            }
        }

        if (homeState.isLoading) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = GhostAccent, strokeWidth = 2.5.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Connecting Audius & iTunes audio feeds...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else if (homeState.error != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicOff,
                        contentDescription = null,
                        tint = GhostAccentAlt,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = homeState.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = GhostAccent),
                        modifier = Modifier.testTag("home_retry_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        } else {
            // --- On-device recommendations (no API): mood mixed, top picks, recents ---------
            val selectedMoodLabel = recommendationFeed.moods
                .firstOrNull { it.id == recommendationFeed.selectedMoodId }?.label

            if (recommendationFeed.selectedMoodTracks.isNotEmpty() && selectedMoodLabel != null) {
                item(key = "mood_shelf", contentType = "shelf") {
                    ShowcaseSectionHeader(
                        title = "$selectedMoodLabel mix",
                        actionText = "Shuffle",
                        onAction = { onPlayFromList(recommendationFeed.selectedMoodTracks.shuffled(), 0) },
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            items = recommendationFeed.selectedMoodTracks.take(14),
                            key = { _, t -> "mood_${t.id}" },
                            contentType = { _, _ -> "album" },
                        ) { idx, track ->
                            HeroPickCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                eyebrow = selectedMoodLabel,
                                onClick = { onPlayFromList(recommendationFeed.selectedMoodTracks, idx) },
                            )
                        }
                    }
                }
            }

            if (recommendationFeed.topPicks.isNotEmpty()) {
                item(key = "top_picks", contentType = "shelf") {
                    ShowcaseSectionHeader(title = "Top Picks for You", actionText = "On-device")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("home_top_picks_row"),
                    ) {
                        itemsIndexed(
                            items = recommendationFeed.topPicks,
                            key = { _, t -> "toppick_${t.id}" },
                            contentType = { _, _ -> "album" },
                        ) { idx, track ->
                            HeroPickCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                eyebrow = "Made for you",
                                onClick = { onPlayFromList(recommendationFeed.topPicks, idx) },
                            )
                        }
                    }
                }
            }

            if (recommendationFeed.recents.isNotEmpty()) {
                item(key = "recents_header") {
                    ShowcaseSectionHeader(
                        title = "Recents",
                        actionText = "History",
                        onAction = onOpenHistory,
                    )
                }
                item(key = "recents_grid", contentType = "grid") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        recommendationFeed.recents.take(8).chunked(2).forEach { rowTracks ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                rowTracks.forEach { track ->
                                    CompactTrackTile(
                                        track = track,
                                        isCurrent = playback.currentTrack?.id == track.id,
                                        isPlaying = playback.isPlaying,
                                        onClick = {
                                            val list = recommendationFeed.recents
                                            val index = list.indexOfFirst { it.id == track.id }
                                            onPlayFromList(list, index.coerceAtLeast(0))
                                        },
                                        onMenu = { onAddToPlaylist(track) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowTracks.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            if (recommendationFeed.moods.isNotEmpty()) {
                item(key = "find_your_mood") {
                    ShowcaseSectionHeader(title = "Find Your Mood")
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        recommendationFeed.moods.chunked(3).forEach { rowMoods ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowMoods.forEach { mood ->
                                    MoodTile(
                                        mood = mood,
                                        onClick = { onSelectMood(mood) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - rowMoods.size) { Spacer(Modifier.weight(1f)) }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                }
            }

            // Recently Played carousel if history exists
            if (history.isNotEmpty()) {
                item(key = "recently_played", contentType = "shelf") {
                    SectionHeader(title = stringResource(R.string.home_recently_played), accentLabel = "SCROBBLED")
                    val recentTracks = remember(history) { history.take(10).map { it.track } }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            items = recentTracks,
                            key = { _, t -> "recent_${t.id}" },
                            contentType = { _, _ -> "album" },
                        ) { idx, track ->
                            AlbumCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                onClick = { onPlayFromList(recentTracks, idx) },
                                cardWidth = 128.dp,
                            )
                        }
                    }
                }
            }

            // Personalized Taste Shelf (Driven by Profile categories, favorite singers & languages)
            if (forYouTracks.isNotEmpty() || isLoadingForYou) {
                item(key = "picked_for_you") {
                    SectionHeader(
                        title = "Picked For You",
                        accentLabel = forYouBadge,
                        actionText = "Tune",
                        onAction = onOpenProfile,
                    )
                    if (isLoadingForYou && forYouTracks.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                color = GhostAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Tuning picks for $forYouBadge...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.testTag("home_for_you_row"),
                        ) {
                            itemsIndexed(forYouTracks, key = { _, t -> "foryou_${t.id}" }) { idx, track ->
                                AlbumCard(
                                    track = track,
                                    isCurrent = playback.currentTrack?.id == track.id,
                                    onClick = { onPlayFromList(forYouTracks, idx) },
                                    cardWidth = 152.dp,
                                )
                            }
                        }
                    }
                }
            }

            // Quick Picks / Trending Catalog (BitChord horizontal album shelves)
            if (homeState.itunesTracks.isNotEmpty()) {
                item(key = "quick_picks", contentType = "shelf") {
                    SectionHeader(
                        title = stringResource(R.string.home_quick_picks),
                        accentLabel = "GLOBAL",
                        actionText = "Refresh",
                        onAction = onRetry,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(
                            items = homeState.itunesTracks,
                            key = { _, t -> "pick_${t.id}" },
                            contentType = { _, _ -> "album" },
                        ) { idx, track ->
                            AlbumCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                onClick = { onPlayFromList(homeState.itunesTracks, idx) },
                                cardWidth = 156.dp,
                            )
                        }
                    }
                }
            }

            // Deezer Global Charts shelf (zero API key public catalog)
            if (homeState.deezerTracks.isNotEmpty()) {
                item(key = "deezer_charts", contentType = "shelf") {
                    SectionHeader(
                        title = "Deezer Global Charts",
                        accentLabel = "ZERO KEY • MP3",
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.testTag("home_deezer_row"),
                    ) {
                        itemsIndexed(
                            items = homeState.deezerTracks,
                            key = { _, t -> "deezer_${t.id}" },
                            contentType = { _, _ -> "album" },
                        ) { idx, track ->
                            AlbumCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                onClick = { onPlayFromList(homeState.deezerTracks, idx) },
                                cardWidth = 152.dp,
                            )
                        }
                    }
                }
            }

            // Live Internet Radio shelf (Radio Browser — zero API key GitHub project)
            if (homeState.radioTracks.isNotEmpty()) {
                item(key = "live_radio", contentType = "shelf") {
                    SectionHeader(
                        title = "Live Radio Stations",
                        accentLabel = "ZERO KEY • LIVE",
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.testTag("home_live_radio_row"),
                    ) {
                        itemsIndexed(
                            items = homeState.radioTracks,
                            key = { _, t -> "radio_${t.id}" },
                            contentType = { _, _ -> "album" },
                        ) { idx, track ->
                            AlbumCard(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                onClick = { onPlayFromList(homeState.radioTracks, idx) },
                                cardWidth = 148.dp,
                            )
                        }
                    }
                }
            }

            // Full-Length Open Audio Streams (Audius - Nuclear & Spotube spirit!)
            if (homeState.audiusTracks.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.home_open_streams),
                        accentLabel = "AUDIUS • FULL",
                    )
                }
                itemsIndexed(homeState.audiusTracks, key = { _, t -> "audius_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.id == track.id,
                        isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                        isLiked = track.id in likedIds || track.isLiked,
                        isDownloading = track.id in downloadingIds,
                        onClick = { onPlayFromList(homeState.audiusTracks, idx) },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onToggleDownload = { onToggleDownload(track) },
                        onShare = { onShare(track) },
                        onSwitchSource = { onSwitchSource(track) },
                        onInspect = { onInspectTrack(track) },
                    )
                }
            } else if (homeState.itunesTracks.isNotEmpty()) {
                item {
                    SectionHeader(title = stringResource(R.string.home_trending_audio), accentLabel = "CATALOG")
                }
                itemsIndexed(homeState.itunesTracks, key = { _, t -> "itlist_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.id == track.id,
                        isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                        isLiked = track.id in likedIds || track.isLiked,
                        isDownloading = track.id in downloadingIds,
                        onClick = { onPlayFromList(homeState.itunesTracks, idx) },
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
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    accentLabel: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = GhostText,
            modifier = Modifier.weight(1f),
        )
        if (accentLabel != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(GhostAccentAltContainer)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = accentLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = GhostAccentAltGlow,
                )
            }
        }
        if (actionText != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, GhostHairline),
            ) {
                Text(actionText, style = MaterialTheme.typography.labelSmall, color = GhostText)
            }
        }
    }
}

@Composable
private fun AlbumCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    cardWidth: androidx.compose.ui.unit.Dp,
) {
    val cardShape = remember { RoundedCornerShape(18.dp) }
    val glassBg = remember(isCurrent) {
        if (isCurrent) {
            Brush.verticalGradient(
                listOf(GhostAccent.copy(alpha = 0.28f), GhostAccentContainer.copy(alpha = 0.56f))
            )
        } else {
            Brush.verticalGradient(
                listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.09f), GhostSurface.copy(alpha = 0.72f))
            )
        }
    }
    val glassBorder = remember(isCurrent) {
        Brush.linearGradient(
            if (isCurrent) {
                listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.34f), GhostAccent.copy(alpha = 0.75f))
            } else {
                listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.20f), GhostHairline.copy(alpha = 0.45f))
            }
        )
    }

    Column(
        modifier = Modifier
            .width(cardWidth)
            .clip(cardShape)
            .background(glassBg)
            .border(width = if (isCurrent) 1.dp else 0.75.dp, brush = glassBorder, shape = cardShape)
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Box {
            TrackArtwork(
                artworkUrl = track.artworkUrl,
                title = track.title,
                size = cardWidth - 20.dp,
                cornerRadius = 13.dp,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(GhostAccent.copy(alpha = 0.88f))
                    .border(0.75.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.32f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play),
                    tint = GhostText,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            ) {
                SourceBadge(track)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = if (isCurrent) GhostAccentGlow else GhostText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
