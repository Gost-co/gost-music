package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LibraryAlbum
import com.example.data.model.LibraryArtist
import com.example.data.model.Track
import com.example.player.PlaybackState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.GhostTextMuted
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostAccentAlt
import com.example.ui.theme.GhostAccentAltGlow
import com.example.ui.theme.GhostHairline

@Composable
fun AlbumDetailView(
    album: LibraryAlbum,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    batchDownloadLabel: String?,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onDownloadAll: (List<Track>) -> Unit,
    onStartRadio: (Track) -> Unit,
    onOpenArtist: (String) -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
) {
    BackHandler { onBack() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item(contentType = "topbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("album_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = GhostText)
                }
                Spacer(Modifier.weight(1f))
                if (album.tracks.isNotEmpty()) {
                    IconButton(onClick = { onDownloadAll(album.tracks) }) {
                        Icon(Icons.Outlined.CloudDownload, "Cache album offline", tint = GhostAccentAlt)
                    }
                }
            }
        }

        item(contentType = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TrackArtwork(album.artworkUrl, album.title, size = 160.dp, cornerRadius = 22.dp)
                Spacer(Modifier.height(14.dp))
                Text(album.title, style = MaterialTheme.typography.headlineMedium, color = GhostText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.titleSmall,
                    color = GhostAccentGlow,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenArtist(album.artist) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    text = "${album.tracks.size} track(s) • ${album.primarySource.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = GhostTextMuted,
                )
                if (batchDownloadLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(batchDownloadLabel, style = MaterialTheme.typography.labelMedium, color = GhostAccentAltGlow)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (album.tracks.isNotEmpty()) onPlayFromList(album.tracks, 0) },
                        enabled = album.tracks.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = GhostAccent),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_play_all))
                    }
                    OutlinedButton(
                        onClick = { if (album.tracks.isNotEmpty()) onShuffleList(album.tracks) },
                        enabled = album.tracks.isNotEmpty(),
                        border = BorderStroke(1.dp, GhostHairline),
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, tint = GhostAccentAlt, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_shuffle_all), color = GhostText)
                    }
                }
                if (album.tracks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onStartRadio(album.tracks.first()) },
                        border = BorderStroke(1.dp, GhostAccentAlt.copy(alpha = 0.5f)),
                    ) {
                        Icon(Icons.Rounded.Radio, null, tint = GhostAccentAltGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Album Radio", color = GhostAccentAltGlow)
                    }
                }
            }
        }

        itemsIndexed(album.tracks, key = { idx, t -> "alb_${idx}_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
            TrackRow(
                track = track,
                isCurrent = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isLiked = track.id in likedIds || track.isLiked,
                isDownloading = track.id in downloadingIds,
                onClick = { onPlayFromList(album.tracks, idx) },
                onToggleLike = { onToggleLike(track) },
                onPlayNext = { onPlayNext(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onToggleDownload = { onToggleDownload(track) },
                onShare = { onShareTrack(track) },
                onSwitchSource = { onSwitchSource(track) },
                onInspect = { onInspectTrack(track) },
            )
        }
    }
}

@Composable
fun ArtistDetailView(
    artist: LibraryArtist,
    onlineTracks: List<Track>,
    isLoadingOnline: Boolean,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onStartRadio: (Track) -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
) {
    BackHandler { onBack() }
    val combined = remember(artist.tracks, onlineTracks) {
        (artist.tracks + onlineTracks).distinctBy { it.id }
    }
    val heroArt = artist.artworkUrl.ifBlank { onlineTracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item(contentType = "topbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("artist_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = GhostText)
                }
            }
        }

        item(contentType = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .clip(CircleShape)
                        .background(GhostContainerHigh)
                        .border(2.dp, GhostAccent.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (heroArt.isNotBlank()) {
                        TrackArtwork(heroArt, artist.name, size = 132.dp, cornerRadius = 66.dp)
                    } else {
                        Icon(Icons.Rounded.Person, null, tint = GhostAccentAlt, modifier = Modifier.size(56.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(artist.name, style = MaterialTheme.typography.headlineMedium, color = GhostText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${artist.tracks.size} saved • ${artist.albumCount} album(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = GhostTextMuted,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { if (combined.isNotEmpty()) onPlayFromList(combined, 0) },
                        enabled = combined.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = GhostAccent),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_play_all))
                    }
                    OutlinedButton(
                        onClick = { if (combined.isNotEmpty()) onShuffleList(combined) },
                        enabled = combined.isNotEmpty(),
                        border = BorderStroke(1.dp, GhostHairline),
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, tint = GhostAccentAlt, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_shuffle_all), color = GhostText)
                    }
                }
                if (combined.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onStartRadio(combined.first()) },
                        border = BorderStroke(1.dp, GhostAccentAlt.copy(alpha = 0.5f)),
                    ) {
                        Icon(Icons.Rounded.Radio, null, tint = GhostAccentAltGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Artist Radio", color = GhostAccentAltGlow)
                    }
                }
            }
        }

        if (artist.tracks.isNotEmpty()) {
            item {
                Text(
                    text = "In Your Library",
                    style = MaterialTheme.typography.titleMedium,
                    color = GhostText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            itemsIndexed(artist.tracks, key = { idx, t -> "ar_loc_${idx}_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
                TrackRow(
                    track = track,
                    isCurrent = playback.currentTrack?.id == track.id,
                    isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                    isLiked = track.id in likedIds || track.isLiked,
                    isDownloading = track.id in downloadingIds,
                    onClick = { onPlayFromList(artist.tracks, idx) },
                    onToggleLike = { onToggleLike(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onToggleDownload = { onToggleDownload(track) },
                    onShare = { onShareTrack(track) },
                    onSwitchSource = { onSwitchSource(track) },
                    onInspect = { onInspectTrack(track) },
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Top Tracks (Zero-Key Live Catalog)", style = MaterialTheme.typography.titleMedium, color = GhostText, modifier = Modifier.weight(1f))
                if (isLoadingOnline) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = GhostAccent)
                }
            }
        }

        val liveOnly = onlineTracks.filterNot { ot -> artist.tracks.any { it.id == ot.id } }
        itemsIndexed(liveOnly, key = { idx, t -> "ar_onl_${idx}_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
            TrackRow(
                track = track,
                isCurrent = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isLiked = track.id in likedIds || track.isLiked,
                isDownloading = track.id in downloadingIds,
                onClick = { onPlayFromList(liveOnly, idx) },
                onToggleLike = { onToggleLike(track) },
                onPlayNext = { onPlayNext(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onToggleDownload = { onToggleDownload(track) },
                onShare = { onShareTrack(track) },
                onSwitchSource = { onSwitchSource(track) },
                onInspect = { onInspectTrack(track) },
            )
        }
    }
}

@Composable
fun LibraryAlbumRow(
    album: LibraryAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("album_row_${album.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (album.artworkUrl.isNotBlank()) {
            TrackArtwork(album.artworkUrl, album.title, size = 54.dp, cornerRadius = 12.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GhostContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Album, null, tint = GhostAccentAlt, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(album.title, style = MaterialTheme.typography.titleSmall, color = GhostText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${album.artist} • ${album.tracks.size} track(s)",
                style = MaterialTheme.typography.bodySmall,
                color = GhostTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LibraryArtistRow(
    artist: LibraryArtist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("artist_row_${artist.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(GhostContainerHigh)
                .border(1.dp, GhostHairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (artist.artworkUrl.isNotBlank()) {
                TrackArtwork(artist.artworkUrl, artist.name, size = 50.dp, cornerRadius = 25.dp)
            } else {
                Icon(Icons.Rounded.Person, null, tint = GhostAccentAlt, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(artist.name, style = MaterialTheme.typography.titleSmall, color = GhostText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${artist.tracks.size} track(s) • ${artist.albumCount} album(s)",
                style = MaterialTheme.typography.bodySmall,
                color = GhostTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
