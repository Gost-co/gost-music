package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Track
import com.example.recommend.Mood
import com.example.ui.theme.GhostTextMuted
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostAccentAltGlow
import com.example.ui.theme.GhostHairline

/**
 * BitChord-inspired showcase components used by the new Home / Explore / Radio / Library
 * layouts: mood chips, hero pick cards, mood tiles, compact two-column rows, stat cards and
 * cover carousels. Every one of these is a plain Compose layout — no blur, no external API.
 */

private fun moodIcon(moodId: String): ImageVector = when (moodId) {
    "relax" -> Icons.Rounded.SelfImprovement
    "energize" -> Icons.Rounded.Bolt
    "party" -> Icons.Rounded.Celebration
    "workout" -> Icons.Rounded.FitnessCenter
    "feel-good" -> Icons.Rounded.SentimentSatisfied
    "commute" -> Icons.Rounded.DirectionsCar
    "romance" -> Icons.Rounded.Favorite
    "sad" -> Icons.Rounded.SentimentDissatisfied
    "focus" -> Icons.Rounded.Headphones
    "sleep" -> Icons.Rounded.NightlightRound
    else -> Icons.Rounded.Whatshot
}

@Composable
fun MoodChipRow(
    moods: List<Mood>,
    selectedId: String?,
    onSelect: (Mood?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "mood_all") {
            val selected = selectedId == null
            MoodChip(
                label = "All",
                icon = Icons.Rounded.Whatshot,
                selected = selected,
                accent = GhostAccent,
                onClick = { onSelect(null) },
            )
        }
        items(moods, key = { it.id }) { mood ->
            MoodChip(
                label = mood.label,
                icon = moodIcon(mood.id),
                selected = selectedId == mood.id,
                accent = Color(mood.accentHex),
                onClick = { onSelect(mood) },
            )
        }
    }
}

@Composable
private fun MoodChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val shape = remember { CircleShape }
    val bg = if (selected) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
            .testTag("mood_chip_$label"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else GhostTextMuted,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) GhostText else GhostTextMuted,
            maxLines = 1,
        )
    }
}

/** Large editorial card used by "Top Picks for You". */
@Composable
fun HeroPickCard(
    track: Track,
    isCurrent: Boolean,
    eyebrow: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 186.dp,
    cardHeight: Dp = 238.dp,
) {
    val shape = remember { RoundedCornerShape(18.dp) }
    Box(
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(shape)
            .background(GhostContainerHigh)
            .border(
                width = if (isCurrent) 1.5.dp else 0.5.dp,
                color = if (isCurrent) GhostAccentGlow else Color.White.copy(alpha = 0.07f),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .testTag("hero_pick_${track.id}"),
    ) {
        AsyncImage(
            model = track.artworkUrl,
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Bottom scrim so text stays readable over any artwork.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.35f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.88f),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        ) {
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = GhostTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = GhostText,
                maxLines = 2,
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
    }
}

/** Colour-blocked mood tile for the "Find Your Mood" grid. */
@Composable
fun MoodTile(
    mood: Mood,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    val accent = Color(mood.accentHex)
    Box(
        modifier = modifier
            .height(84.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f))
                )
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), shape)
            .clickable(onClick = onClick)
            .testTag("mood_tile_${mood.id}"),
    ) {
        Icon(
            imageVector = moodIcon(mood.id),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(9.dp)
                .size(17.dp),
        )
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(11.dp)) {
            Text(
                text = mood.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = mood.hint,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
            )
        }
    }
}

/** Compact row used by the two-column "Recents" list. */
@Composable
fun CompactTrackTile(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("compact_tile_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(artworkUrl = track.artworkUrl, title = track.title, size = 46.dp, cornerRadius = 8.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrent) GhostAccentGlow else GhostText,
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
        if (isCurrent && isPlaying) {
            AudioWaveBars(isPlaying = true, modifier = Modifier.size(16.dp, 14.dp), barCount = 3)
            Spacer(Modifier.width(6.dp))
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = GhostTextMuted,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/** "Your listening experience" style stat card. */
@Composable
fun ListeningStatCard(
    kicker: String,
    value: String,
    label: String,
    footnote: String,
    accent: Color,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 300.dp,
) {
    val shape = remember { RoundedCornerShape(20.dp) }
    Column(
        modifier = modifier
            .width(cardWidth)
            .height(178.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.22f), Color(0xFF1A1012))
                )
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = kicker.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (label.isNotBlank()) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
            )
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Cover card for playlist / album / mix carousels. */
@Composable
fun CollectionCard(
    title: String,
    subtitle: String,
    artworkUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    circular: Boolean = false,
) {
    val shape = remember(circular) { if (circular) CircleShape else RoundedCornerShape(14.dp) }
    Column(
        modifier = modifier
            .width(size)
            .clickable(onClick = onClick),
    ) {
        TrackArtwork(
            artworkUrl = artworkUrl,
            title = title,
            size = size,
            cornerRadius = if (circular) size / 2 else 14.dp,
            modifier = Modifier.clip(shape),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = GhostText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = GhostTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Section header with an optional trailing action ("Show all"). */
@Composable
fun ShowcaseSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = GhostText,
            modifier = Modifier.weight(1f),
        )
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = GhostTextMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** Simple pill used for tags such as "IN USE" / "NON-API". */
@Composable
fun ShowcasePill(text: String, accent: Color = GhostAccentAltGlow) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.18f))
            .border(0.5.dp, GhostHairline, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = accent)
    }
}
