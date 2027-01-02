package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ListeningInsights
import com.example.data.model.RankedTrack
import com.example.data.model.Track
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.GhostTextMuted
import com.example.ui.theme.GhostAccentContainer
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostTertiary
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostSurface
import com.example.ui.theme.GhostBlack
import com.example.ui.theme.GhostAccentAlt
import com.example.ui.theme.GhostAccentAltContainer
import com.example.ui.theme.GhostAccentAltGlow
import com.example.ui.theme.GhostHairline

private fun formatMinutesLabel(minutes: Int): String = when {
    minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
    minutes > 0 -> "${minutes}m"
    else -> "0m"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningInsightsSheet(
    insights: ListeningInsights,
    likedIds: Set<String>,
    onDismiss: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onShareInsights: () -> Unit,
    onExploreHome: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GhostBlack,
        contentColor = GhostText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp)
                .testTag("insights_modal_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GhostAccentContainer)
                        .border(1.dp, GhostAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Insights, contentDescription = null, tint = GhostAccentGlow, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Listening Insights",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GhostText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Ranked by plays + likes • Audio-only stats",
                        style = MaterialTheme.typography.bodySmall,
                        color = GhostTextMuted,
                    )
                }
                IconButton(onClick = onShareInsights, modifier = Modifier.testTag("insights_share_top_button")) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share insights", tint = GhostAccentAltGlow)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("insights_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close insights", tint = GhostTextMuted)
                }
            }

            // 2×2 KPI Summary Grid (How much we listen & how much we like)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    InsightKpiCard(
                        icon = Icons.Rounded.GraphicEq,
                        label = "Total Plays",
                        value = insights.totalPlays.toString(),
                        subtext = "${insights.weeklyPlays} this week",
                        accent = GhostAccentGlow,
                        modifier = Modifier.weight(1f),
                    )
                    InsightKpiCard(
                        icon = Icons.Outlined.Schedule,
                        label = "Listening Time",
                        value = formatMinutesLabel(insights.estimatedListenMinutes),
                        subtext = "${insights.uniqueTracksCount} unique songs",
                        accent = GhostAccentAltGlow,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    InsightKpiCard(
                        icon = Icons.Rounded.Favorite,
                        label = "Liked Songs",
                        value = insights.likedCount.toString(),
                        subtext = "Songs you loved",
                        accent = GhostAccent,
                        modifier = Modifier.weight(1f),
                    )
                    InsightKpiCard(
                        icon = Icons.Rounded.TrendingUp,
                        label = "Like Rate",
                        value = "${insights.likeRatioPercent}%",
                        subtext = "Of songs heard",
                        accent = GhostTertiary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Spotlight 1: Favorite Song (All-Time Combined Likes + Plays)
            SpotlightCard(
                badge = "FAVORITE SONG",
                icon = Icons.Rounded.Star,
                accentColor = GhostAccent,
                accentGlow = GhostAccentGlow,
                ranked = insights.favoriteSong,
                statLabel = insights.favoriteSong?.let {
                    buildString {
                        append("Score ${it.affinityScore} • ${it.playCount}× plays")
                        if (it.isLiked) append(" • Liked")
                    }
                }.orEmpty(),
                emptyHint = "Play or heart a few tracks to crown your all-time favorite song.",
                onPlay = { insights.favoriteSong?.track?.let(onPlayTrack) },
                onToggleLike = { insights.favoriteSong?.track?.let(onToggleLike) },
                onExploreHome = onExploreHome,
                testTag = "insights_favorite_card",
            )

            // Spotlight 2: Best Song of the Week (Rolling 7 days + Likes)
            SpotlightCard(
                badge = "BEST OF THE WEEK",
                icon = Icons.Rounded.AutoAwesome,
                accentColor = GhostAccentAlt,
                accentGlow = GhostAccentAltGlow,
                ranked = insights.bestSongOfWeek,
                statLabel = insights.bestSongOfWeek?.let {
                    buildString {
                        append("${it.weeklyPlayCount}× this week")
                        if (it.isLiked) append(" • Liked (+3)")
                    }
                }.orEmpty(),
                emptyHint = "No songs played in the past 7 days yet. Start spinning music!",
                onPlay = { insights.bestSongOfWeek?.track?.let(onPlayTrack) },
                onToggleLike = { insights.bestSongOfWeek?.track?.let(onToggleLike) },
                onExploreHome = onExploreHome,
                testTag = "insights_weekly_card",
            )

            // Spotlight 3: Most Repeated ("On Heavy Repeat")
            SpotlightCard(
                badge = "MOST REPEATED",
                icon = Icons.Rounded.Repeat,
                accentColor = GhostTertiary,
                accentGlow = GhostTertiary,
                ranked = insights.mostRepeatedSong,
                statLabel = insights.mostRepeatedSong?.let {
                    "${it.playCount}× repeated • Heavy rotation"
                }.orEmpty(),
                emptyHint = "Replay a song 2 or more times to unlock your Most Repeated badge.",
                onPlay = { insights.mostRepeatedSong?.track?.let(onPlayTrack) },
                onToggleLike = { insights.mostRepeatedSong?.track?.let(onToggleLike) },
                onExploreHome = onExploreHome,
                testTag = "insights_repeat_card",
            )

            // Repeat Intensity Bar Chart (Canvas)
            if (insights.topRepeatedTracks.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = GhostSurface,
                    border = BorderStroke(1.dp, GhostHairline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Repeat, contentDescription = null, tint = GhostAccentAltGlow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Repeat Breakdown", style = MaterialTheme.typography.titleMedium, color = GhostText)
                        }
                        val maxPlays = (insights.topRepeatedTracks.maxOfOrNull { it.playCount } ?: 1).coerceAtLeast(1)
                        val barTrackList = insights.topRepeatedTracks.map { it.track }
                        insights.topRepeatedTracks.forEachIndexed { idx, item ->
                            val ratio = (item.playCount.toFloat() / maxPlays.toFloat()).coerceIn(0.08f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onPlayFromList(barTrackList, idx) }
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GhostAccentAltGlow,
                                        modifier = Modifier.width(22.dp),
                                    )
                                    Text(
                                        text = "${item.track.title} — ${item.track.artist}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GhostText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (item.playCount >= 3) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(GhostAccentContainer)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text("HEAVY", style = MaterialTheme.typography.labelSmall, color = GhostAccentGlow)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${item.playCount}×",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (item.playCount >= 3) GhostAccentGlow else GhostAccentAltGlow,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                ) {
                                    drawRoundRect(
                                        color = GhostContainerHigh,
                                        size = size,
                                        cornerRadius = CornerRadius(6f, 6f),
                                    )
                                    drawRoundRect(
                                        brush = Brush.horizontalGradient(
                                            listOf(GhostAccent, GhostAccentAlt)
                                        ),
                                        size = Size(size.width * ratio, size.height),
                                        cornerRadius = CornerRadius(6f, 6f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Songs You Like section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GhostSurface,
                border = BorderStroke(1.dp, GhostHairline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = GhostAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Songs You Like (${insights.likedTracks.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = GhostText,
                        )
                    }
                    if (insights.likedTracks.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = GhostTextMuted, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Tap the heart on any song to track what you love here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = GhostTextMuted,
                            )
                        }
                    } else {
                        insights.likedTracks.take(12).forEachIndexed { idx, track ->
                            val isLiked = track.id in likedIds || track.isLiked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPlayFromList(insights.likedTracks, idx) }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TrackArtwork(track.artworkUrl, track.title, size = 44.dp, cornerRadius = 10.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GhostText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GhostTextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onToggleLike(track) }) {
                                    Icon(
                                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (isLiked) "Unlike song" else "Like song",
                                        tint = if (isLiked) GhostAccent else GhostTextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Share Footer CTA
            Button(
                onClick = onShareInsights,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GhostAccent,
                    contentColor = GhostText,
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("insights_share_button"),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share Listening Insights", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun InsightKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GhostSurface,
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = GhostTextMuted, maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = GhostText,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(subtext, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SpotlightCard(
    badge: String,
    icon: ImageVector,
    accentColor: Color,
    accentGlow: Color,
    ranked: RankedTrack?,
    statLabel: String,
    emptyHint: String,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onExploreHome: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GhostSurface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(accentColor.copy(alpha = 0.16f), GhostSurface, GhostContainerHigh.copy(alpha = 0.55f))
                    )
                )
                .padding(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor.copy(alpha = 0.22f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, contentDescription = null, tint = accentGlow, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(badge, style = MaterialTheme.typography.labelSmall, color = accentGlow, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (ranked != null && statLabel.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = statLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = GhostTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (ranked == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = emptyHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = GhostTextMuted,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onExploreHome,
                            border = BorderStroke(1.dp, GhostHairline),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Explore", color = GhostText, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPlay),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrackArtwork(ranked.track.artworkUrl, ranked.track.title, size = 56.dp, cornerRadius = 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ranked.track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = GhostText,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = ranked.track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = GhostTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onToggleLike) {
                            Icon(
                                imageVector = if (ranked.isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (ranked.isLiked) "Unlike" else "Like",
                                tint = if (ranked.isLiked) GhostAccent else GhostTextMuted,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(accentColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play song", tint = GhostText, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
