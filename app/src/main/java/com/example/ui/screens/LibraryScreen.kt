package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.ui.adaptive.LocalAppWindowClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HistoryItem
import com.example.data.model.ListeningInsights
import com.example.data.model.LibraryAlbum
import com.example.data.model.LibraryArtist
import com.example.data.model.LibraryFilter
import com.example.data.model.LibrarySort
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.player.PlaybackState
import com.example.ui.components.GostBrandTopBar
import com.example.ui.components.CollectionCard
import com.example.ui.components.ListeningStatCard
import com.example.ui.components.ShowcaseSectionHeader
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
fun LibraryScreen(
    activeFilter: LibraryFilter,
    librarySort: LibrarySort,
    playlists: List<Playlist>,
    albums: List<LibraryAlbum>,
    artists: List<LibraryArtist>,
    likedTracks: List<Track>,
    offlineTracks: List<Track>,
    history: List<HistoryItem>,
    selectedPlaylist: Playlist?,
    selectedPlaylistTracks: List<Track>,
    selectedAlbum: LibraryAlbum?,
    selectedArtist: LibraryArtist?,
    artistOnlineTracks: List<Track>,
    isLoadingArtistOnline: Boolean,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    batchDownloadLabel: String?,
    isSyncingPlaylist: Boolean,
    bottomPadding: Dp,
    onFilterChange: (LibraryFilter) -> Unit,
    onSortChange: (LibrarySort) -> Unit,
    onNewPlaylist: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onClosePlaylist: () -> Unit,
    onEditPlaylist: (Playlist) -> Unit,
    onDuplicatePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
    onResyncPlaylist: (Playlist) -> Unit,
    onOpenAlbum: (LibraryAlbum) -> Unit,
    onCloseAlbum: () -> Unit,
    onOpenArtist: (LibraryArtist) -> Unit,
    onOpenArtistByName: (String) -> Unit,
    onCloseArtist: () -> Unit,
    onClearHistory: () -> Unit,
    onStartRadio: (Track) -> Unit,
    onDownloadPlaylistOffline: (List<Track>) -> Unit,
    onExportPlaylist: (Playlist, Boolean) -> Unit,
    onBackupLibrary: () -> Unit,
    onSharePlaylist: (Playlist) -> Unit,
    onRemoveFromPlaylist: (String, String) -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
    insights: ListeningInsights = ListeningInsights(),
    topArtist: String = "-",
    memberSince: String = "",
    localTrackCount: Int = 0,
) {
    if (selectedAlbum != null) {
        AlbumDetailView(
            album = selectedAlbum,
            playback = playback,
            likedIds = likedIds,
            downloadingIds = downloadingIds,
            batchDownloadLabel = batchDownloadLabel,
            bottomPadding = bottomPadding,
            onBack = onCloseAlbum,
            onDownloadAll = onDownloadPlaylistOffline,
            onStartRadio = onStartRadio,
            onOpenArtist = onOpenArtistByName,
            onPlayFromList = onPlayFromList,
            onShuffleList = onShuffleList,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToPlaylist = onAddToPlaylist,
            onToggleDownload = onToggleDownload,
            onShareTrack = onShareTrack,
            onSwitchSource = onSwitchSource,
            onInspectTrack = onInspectTrack,
        )
        return
    }

    if (selectedArtist != null) {
        ArtistDetailView(
            artist = selectedArtist,
            onlineTracks = artistOnlineTracks,
            isLoadingOnline = isLoadingArtistOnline,
            playback = playback,
            likedIds = likedIds,
            downloadingIds = downloadingIds,
            bottomPadding = bottomPadding,
            onBack = onCloseArtist,
            onStartRadio = onStartRadio,
            onPlayFromList = onPlayFromList,
            onShuffleList = onShuffleList,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToPlaylist = onAddToPlaylist,
            onToggleDownload = onToggleDownload,
            onShareTrack = onShareTrack,
            onSwitchSource = onSwitchSource,
            onInspectTrack = onInspectTrack,
        )
        return
    }

    if (selectedPlaylist != null) {
        BackHandler { onClosePlaylist() }
        PlaylistDetailView(
            playlist = selectedPlaylist,
            tracks = selectedPlaylistTracks,
            librarySort = librarySort,
            playback = playback,
            likedIds = likedIds,
            downloadingIds = downloadingIds,
            batchDownloadLabel = batchDownloadLabel,
            isSyncingPlaylist = isSyncingPlaylist,
            bottomPadding = bottomPadding,
            onBack = onClosePlaylist,
            onSortChange = onSortChange,
            onEdit = { onEditPlaylist(selectedPlaylist) },
            onDuplicate = { onDuplicatePlaylist(selectedPlaylist) },
            onStartRadio = onStartRadio,
            onDelete = { onDeletePlaylist(selectedPlaylist) },
            onResync = { onResyncPlaylist(selectedPlaylist) },
            onDownloadAll = { onDownloadPlaylistOffline(selectedPlaylistTracks) },
            onExportJson = { onExportPlaylist(selectedPlaylist, false) },
            onExportM3u = { onExportPlaylist(selectedPlaylist, true) },
            onShare = { onSharePlaylist(selectedPlaylist) },
            onPlayFromList = onPlayFromList,
            onShuffleList = onShuffleList,
            onToggleLike = onToggleLike,
            onPlayNext = onPlayNext,
            onAddToPlaylist = onAddToPlaylist,
            onToggleDownload = onToggleDownload,
            onShareTrack = onShareTrack,
            onSwitchSource = onSwitchSource,
            onInspectTrack = onInspectTrack,
            onRemoveTrack = { trackId -> onRemoveFromPlaylist(selectedPlaylist.id, trackId) },
        )
        return
    }

    // Tablets, foldables, ChromeOS/desktop: collections become multi-column grids that
    // use the extra width instead of one long stretched list.
    val windowClass = LocalAppWindowClass.current
    val collectionColumns = windowClass.collectionColumns
    val collectionGutter = windowClass.collectionGutter

    var libraryQuery by remember { mutableStateOf("") }
    val q = libraryQuery.trim()
    val filteredPlaylists = remember(playlists, q) {
        if (q.isBlank()) playlists else playlists.filter { it.name.contains(q, ignoreCase = true) || it.origin.contains(q, ignoreCase = true) }
    }
    val filteredAlbums = remember(albums, q) {
        if (q.isBlank()) albums else albums.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
    }
    val filteredArtists = remember(artists, q) {
        if (q.isBlank()) artists else artists.filter { it.name.contains(q, ignoreCase = true) }
    }
    val filteredLiked = remember(likedTracks, q) {
        if (q.isBlank()) likedTracks else likedTracks.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) || it.album.contains(q, ignoreCase = true) }
    }
    val filteredOffline = remember(offlineTracks, q) {
        if (q.isBlank()) offlineTracks else offlineTracks.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) || it.album.contains(q, ignoreCase = true) }
    }
    val filteredHistory = remember(history, q) {
        if (q.isBlank()) history else history.filter { it.track.title.contains(q, ignoreCase = true) || it.track.artist.contains(q, ignoreCase = true) }
    }
    // Row chunking is remembered so scrolling never re-splits the collections.
    val albumRows = remember(filteredAlbums, collectionColumns) { filteredAlbums.chunked(collectionColumns) }
    val artistRows = remember(filteredArtists, collectionColumns) { filteredArtists.chunked(collectionColumns) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item(contentType = "header") {
            GostBrandTopBar(
                subtitle = "${playlists.size} playlists • ${albums.size} albums • ${artists.size} artists",
                onSettingsClick = onOpenSettings,
            )
        }

        if (q.isBlank()) {
            item(contentType = "experience") {
                LibraryExperienceOverview(
                    insights = insights,
                    topArtist = topArtist,
                    memberSince = memberSince,
                    playlistCount = playlists.size,
                    artistCount = artists.size,
                    downloadedCount = offlineTracks.size,
                    localCount = localTrackCount,
                    playlists = playlists,
                    artists = artists,
                    likedCount = likedTracks.size,
                    onOpenDownloads = { onFilterChange(LibraryFilter.OFFLINE) },
                    onOpenLocal = onPickLocalAudio,
                    onOpenLiked = { onFilterChange(LibraryFilter.LIKED) },
                    onOpenPlaylist = onOpenPlaylist,
                    onOpenArtist = onOpenArtist,
                    onShowAllPlaylists = { onFilterChange(LibraryFilter.PLAYLISTS) },
                    onShowAllArtists = { onFilterChange(LibraryFilter.ARTISTS) },
                    onNewPlaylist = onNewPlaylist,
                )
            }
        }

        item(contentType = "actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LibraryActionCard(
                    icon = Icons.Rounded.Add,
                    label = stringResource(R.string.library_new_playlist),
                    accent = GhostAccent,
                    onClick = onNewPlaylist,
                    modifier = Modifier.weight(1f).testTag("library_new_playlist_button"),
                )
                LibraryActionCard(
                    icon = Icons.Outlined.FolderOpen,
                    label = "Local",
                    accent = GhostAccentAlt,
                    onClick = onPickLocalAudio,
                    modifier = Modifier.weight(1f).testTag("library_local_audio_button"),
                )
                LibraryActionCard(
                    icon = Icons.Outlined.FileDownload,
                    label = "Backup",
                    accent = GhostAccentGlow,
                    onClick = onBackupLibrary,
                    modifier = Modifier.weight(1f).testTag("library_backup_button"),
                )
            }
        }

        item(contentType = "library_search") {
            OutlinedTextField(
                value = libraryQuery,
                onValueChange = { libraryQuery = it },
                placeholder = { Text("Search playlists, albums, artists, tracks...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = GhostAccentAlt) },
                trailingIcon = {
                    if (libraryQuery.isNotEmpty()) {
                        IconButton(onClick = { libraryQuery = "" }) {
                            Icon(Icons.Rounded.Close, "Clear search", tint = GhostText)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GhostAccent,
                    unfocusedBorderColor = GhostHairline,
                    focusedTextColor = GhostText,
                    unfocusedTextColor = GhostText,
                    focusedContainerColor = GhostSurface,
                    unfocusedContainerColor = GhostSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("library_search_input"),
            )
        }

        item(contentType = "filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(LibraryFilter.entries, key = { it.name }) { filter ->
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GhostAccentContainer,
                            selectedLabelColor = GhostAccentGlow,
                            containerColor = GhostSurface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = GhostHairline,
                            selectedBorderColor = GhostAccent,
                        ),
                        modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        // Nuclear-inspired Smart Sort Chips for Liked / Offline tracks
        if (activeFilter == LibraryFilter.LIKED || activeFilter == LibraryFilter.OFFLINE) {
            item(contentType = "sort") {
                SortChipRow(activeSort = librarySort, onSortChange = onSortChange)
            }
        }

        when (activeFilter) {
            LibraryFilter.PLAYLISTS -> {
                if (q.isBlank()) {
                    item(contentType = "smart") {
                        SmartCollectionRow(
                            title = stringResource(R.string.library_liked_songs),
                            subtitle = "${likedTracks.size} favorite tracks",
                            icon = Icons.Rounded.Favorite,
                            isPrimary = true,
                            onClick = { onFilterChange(LibraryFilter.LIKED) },
                        )
                        SmartCollectionRow(
                            title = stringResource(R.string.library_offline_vault),
                            subtitle = "${offlineTracks.size} cached & local audio files",
                            icon = Icons.Rounded.DownloadDone,
                            isPrimary = false,
                            onClick = { onFilterChange(LibraryFilter.OFFLINE) },
                        )
                    }
                }
                if (filteredPlaylists.isEmpty()) {
                    item {
                        EmptyLibraryMessage(Icons.Rounded.QueueMusic, if (q.isBlank()) stringResource(R.string.library_empty_playlists) else "No matching playlists")
                    }
                } else {
                    items(filteredPlaylists, key = { it.id }, contentType = { "playlist" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPlaylist(pl) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("playlist_row_${pl.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TrackArtwork(pl.artworkUrl, pl.name, size = 54.dp, cornerRadius = 12.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, color = GhostText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        append("${pl.trackCount} tracks • ${pl.origin}")
                                        if (pl.sourceUrl.isNotBlank()) append(" • Syncable")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (pl.sourceUrl.isNotBlank()) GhostAccentAltGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeletePlaylist(pl) }) {
                                Icon(Icons.Outlined.DeleteOutline, "Delete playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            LibraryFilter.ALBUMS -> {
                if (filteredAlbums.isEmpty()) {
                    item { EmptyLibraryMessage(Icons.Rounded.Album, if (q.isBlank()) "Play, like, or save tracks to build your Albums collection." else "No matching albums") }
                } else {
                    if (collectionColumns <= 1) {
                        items(filteredAlbums, key = { "al_${it.key}" }, contentType = { "album_row" }) { album ->
                            LibraryAlbumRow(album = album, onClick = { onOpenAlbum(album) })
                        }
                    } else {
                        items(
                            items = albumRows,
                            key = { row -> "al_row_${row.first().key}" },
                            contentType = { "album_row_grid" },
                        ) { rowAlbums ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(collectionGutter),
                            ) {
                                rowAlbums.forEach { album ->
                                    LibraryAlbumRow(
                                        album = album,
                                        onClick = { onOpenAlbum(album) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(collectionColumns - rowAlbums.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            LibraryFilter.ARTISTS -> {
                if (filteredArtists.isEmpty()) {
                    item { EmptyLibraryMessage(Icons.Rounded.Person, if (q.isBlank()) "Play, like, or save tracks to explore your Artists here." else "No matching artists") }
                } else {
                    if (collectionColumns <= 1) {
                        items(filteredArtists, key = { "ar_${it.key}" }, contentType = { "artist_row" }) { artist ->
                            LibraryArtistRow(artist = artist, onClick = { onOpenArtist(artist) })
                        }
                    } else {
                        items(
                            items = artistRows,
                            key = { row -> "ar_row_${row.first().key}" },
                            contentType = { "artist_row_grid" },
                        ) { rowArtists ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(collectionGutter),
                            ) {
                                rowArtists.forEach { artist ->
                                    LibraryArtistRow(
                                        artist = artist,
                                        onClick = { onOpenArtist(artist) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(collectionColumns - rowArtists.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            LibraryFilter.LIKED -> {
                if (filteredLiked.isEmpty()) {
                    item { EmptyLibraryMessage(Icons.Rounded.Favorite, if (q.isBlank()) stringResource(R.string.library_empty_liked) else "No matching liked songs") }
                } else {
                    itemsIndexed(filteredLiked, key = { _, t -> "liked_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                            isLiked = true,
                            isDownloading = track.id in downloadingIds,
                            onClick = { onPlayFromList(filteredLiked, idx) },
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

            LibraryFilter.OFFLINE -> {
                if (filteredOffline.isEmpty()) {
                    item { EmptyLibraryMessage(Icons.Rounded.LibraryMusic, if (q.isBlank()) stringResource(R.string.library_empty_downloads) else "No matching offline tracks") }
                } else {
                    itemsIndexed(filteredOffline, key = { _, t -> "off_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isCurrent = playback.currentTrack?.id == track.id,
                            isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                            isLiked = track.id in likedIds || track.isLiked,
                            isDownloading = track.id in downloadingIds,
                            onClick = { onPlayFromList(filteredOffline, idx) },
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

            LibraryFilter.HISTORY -> {
                if (filteredHistory.isEmpty()) {
                    item { EmptyLibraryMessage(Icons.Rounded.History, if (q.isBlank()) stringResource(R.string.library_empty_history) else "No matching history") }
                } else {
                    if (q.isBlank()) {
                        item(contentType = "clear_history") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                OutlinedButton(
                                    onClick = onClearHistory,
                                    border = androidx.compose.foundation.BorderStroke(0.75.dp, GhostHairline),
                                    modifier = Modifier.testTag("clear_history_button"),
                                ) {
                                    Icon(Icons.Outlined.DeleteSweep, null, tint = GhostAccentAlt, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Clear History", style = MaterialTheme.typography.labelMedium, color = GhostText)
                                }
                            }
                        }
                    }
                    val tracks = filteredHistory.map { it.track }
                    itemsIndexed(filteredHistory, key = { _, h -> "hist_${h.track.id}" }, contentType = { _, _ -> "history" }) { idx, item ->
                        Column {
                            TrackRow(
                                track = item.track,
                                isCurrent = playback.currentTrack?.id == item.track.id,
                                isPlaying = playback.isPlaying && playback.currentTrack?.id == item.track.id,
                                isLiked = item.track.id in likedIds || item.track.isLiked,
                                isDownloading = item.track.id in downloadingIds,
                                onClick = { onPlayFromList(tracks, idx) },
                                onToggleLike = { onToggleLike(item.track) },
                                onPlayNext = { onPlayNext(item.track) },
                                onAddToPlaylist = { onAddToPlaylist(item.track) },
                                onToggleDownload = { onToggleDownload(item.track) },
                                onShare = { onShareTrack(item.track) },
                                onSwitchSource = { onSwitchSource(item.track) },
                                onInspect = { onInspectTrack(item.track) },
                            )
                            Text(
                                text = "Played ${item.playCount}×",
                                style = MaterialTheme.typography.labelSmall,
                                color = GhostAccentAlt,
                                modifier = Modifier.padding(start = 78.dp, bottom = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailView(
    playlist: Playlist,
    tracks: List<Track>,
    librarySort: LibrarySort,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    batchDownloadLabel: String?,
    isSyncingPlaylist: Boolean,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSortChange: (LibrarySort) -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onStartRadio: (Track) -> Unit,
    onDelete: () -> Unit,
    onResync: () -> Unit,
    onDownloadAll: () -> Unit,
    onExportJson: () -> Unit,
    onExportM3u: () -> Unit,
    onShare: () -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onShuffleList: (List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShareTrack: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
    onRemoveTrack: (String) -> Unit,
) {
    var filterQuery by remember(playlist.id) { mutableStateOf("") }
    val filteredTracks = remember(tracks, filterQuery) {
        if (filterQuery.isBlank()) tracks
        else tracks.filter {
            it.title.contains(filterQuery, ignoreCase = true) ||
                it.artist.contains(filterQuery, ignoreCase = true) ||
                it.album.contains(filterQuery, ignoreCase = true)
        }
    }
    val syncSourceLabel = when {
        playlist.sourceUrl.contains("youtube", ignoreCase = true) ||
            playlist.origin.contains("YouTube", ignoreCase = true) -> "YT Music"
        playlist.sourceUrl.contains("deezer.com", ignoreCase = true) ||
            playlist.origin.equals("Deezer", ignoreCase = true) -> "Deezer"
        else -> "Spotify"
    }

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
                IconButton(onClick = onBack, modifier = Modifier.testTag("playlist_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = GhostText)
                }
                Spacer(Modifier.weight(1f))
                if (playlist.sourceUrl.isNotBlank()) {
                    IconButton(onClick = onResync, enabled = !isSyncingPlaylist, modifier = Modifier.testTag("playlist_resync_button")) {
                        if (isSyncingPlaylist) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = GhostAccentGlow)
                        } else {
                            Icon(Icons.Outlined.Sync, "Re-sync $syncSourceLabel", tint = GhostAccentGlow)
                        }
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("playlist_edit_button")) {
                    Icon(Icons.Outlined.Edit, "Rename playlist", tint = GhostText)
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.testTag("playlist_duplicate_button")) {
                    Icon(Icons.Outlined.ContentCopy, "Duplicate playlist", tint = GhostAccentAlt)
                }
                IconButton(onClick = onDownloadAll, modifier = Modifier.testTag("playlist_download_all_button")) {
                    Icon(Icons.Outlined.CloudDownload, "Cache playlist offline", tint = GhostAccentAlt)
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Outlined.Share, "Share playlist", tint = GhostText)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete playlist", tint = MaterialTheme.colorScheme.error)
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
                TrackArtwork(
                    artworkUrl = playlist.artworkUrl.ifBlank { tracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty() },
                    title = playlist.name,
                    size = 156.dp,
                    cornerRadius = 20.dp,
                )
                Spacer(Modifier.height(14.dp))
                Text(playlist.name, style = MaterialTheme.typography.headlineMedium, color = GhostText)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${tracks.size} tracks • Origin: ${playlist.origin}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (batchDownloadLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(batchDownloadLabel, style = MaterialTheme.typography.labelMedium, color = GhostAccentAltGlow)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { if (tracks.isNotEmpty()) onPlayFromList(tracks, 0) },
                        enabled = tracks.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = GhostAccent),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_play_all))
                    }
                    OutlinedButton(
                        onClick = { if (tracks.isNotEmpty()) onShuffleList(tracks) },
                        enabled = tracks.isNotEmpty(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GhostHairline),
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, tint = GhostAccentAlt, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_shuffle_all), color = GhostText)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Export JSON",
                        style = MaterialTheme.typography.labelMedium,
                        color = GhostAccentAlt,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onExportJson).padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    Text(
                        text = "Export M3U",
                        style = MaterialTheme.typography.labelMedium,
                        color = GhostAccentAlt,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onExportM3u).padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    if (tracks.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onStartRadio(tracks.first()) }.padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Rounded.Radio, null, tint = GhostAccentGlow, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Radio", style = MaterialTheme.typography.labelMedium, color = GhostAccentGlow)
                        }
                    }
                    if (playlist.sourceUrl.isNotBlank()) {
                        Text(
                            text = if (isSyncingPlaylist) "Syncing..." else "Re-sync",
                            style = MaterialTheme.typography.labelMedium,
                            color = GhostAccentAltGlow,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = !isSyncingPlaylist, onClick = onResync).padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // BitChord-PC / Nuclear-inspired in-playlist search filter
        item(contentType = "filter_input") {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Filter tracks in playlist...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = GhostAccentAlt) },
                trailingIcon = {
                    if (filterQuery.isNotEmpty()) {
                        IconButton(onClick = { filterQuery = "" }) {
                            Icon(Icons.Rounded.Close, "Clear filter", tint = GhostText)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GhostAccent,
                    unfocusedBorderColor = GhostHairline,
                    focusedTextColor = GhostText,
                    unfocusedTextColor = GhostText,
                    focusedContainerColor = GhostSurface,
                    unfocusedContainerColor = GhostSurface,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("playlist_filter_input"),
            )
        }

        item(contentType = "sort") {
            SortChipRow(activeSort = librarySort, onSortChange = onSortChange)
        }

        itemsIndexed(filteredTracks, key = { idx, t -> "pl_${idx}_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
            TrackRow(
                track = track,
                isCurrent = playback.currentTrack?.id == track.id,
                isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                isLiked = track.id in likedIds || track.isLiked,
                isDownloading = track.id in downloadingIds,
                onClick = { onPlayFromList(filteredTracks, idx) },
                onToggleLike = { onToggleLike(track) },
                onPlayNext = { onPlayNext(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onToggleDownload = { onToggleDownload(track) },
                onShare = { onShareTrack(track) },
                onSwitchSource = { onSwitchSource(track) },
                onInspect = { onInspectTrack(track) },
                extraRemoveAction = { onRemoveTrack(track.id) },
            )
        }
    }
}

@Composable
private fun SortChipRow(
    activeSort: LibrarySort,
    onSortChange: (LibrarySort) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(LibrarySort.entries) { sort ->
            val selected = activeSort == sort
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) GhostAccentAltContainer else Color.Transparent)
                    .border(0.5.dp, if (selected) GhostAccentAlt else GhostHairline, RoundedCornerShape(8.dp))
                    .clickable { onSortChange(sort) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = sort.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) GhostAccentAltGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LibraryActionCard(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(GhostContainerHigh)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = GhostText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SmartCollectionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isPrimary: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        if (isPrimary) listOf(GhostAccent, GhostAccentContainer)
                        else listOf(GhostAccentAlt, GhostAccentAltContainer)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = GhostText, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = GhostText)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyLibraryMessage(icon: ImageVector, message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = GhostAccentAlt.copy(alpha = 0.7f), modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "1 song" / "3 songs" — the screenshots call out the singular case. */
fun trackCountLabel(count: Int, singular: String = "song", plural: String = "songs"): String =
    if (count == 1) "1 $singular" else "$count $plural"

/**
 * BitChord-style Library header: "Your listening experience" stat cards, Downloads / Local
 * music entry rows and the Playlists & Artists cover carousels. Every number is derived from
 * local history — nothing is fetched.
 */
@Composable
private fun LibraryExperienceOverview(
    insights: ListeningInsights,
    topArtist: String,
    memberSince: String,
    playlistCount: Int,
    artistCount: Int,
    downloadedCount: Int,
    localCount: Int,
    playlists: List<Playlist>,
    artists: List<LibraryArtist>,
    likedCount: Int,
    onOpenDownloads: () -> Unit,
    onOpenLocal: () -> Unit,
    onOpenLiked: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenArtist: (LibraryArtist) -> Unit,
    onShowAllPlaylists: () -> Unit,
    onShowAllArtists: () -> Unit,
    onNewPlaylist: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ShowcaseSectionHeader(title = "Your listening experience")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("library_experience_row"),
        ) {
            item(key = "exp_minutes") {
                ListeningStatCard(
                    kicker = "Minutes listened",
                    value = insights.estimatedListenMinutes.toString(),
                    label = "Minutes",
                    footnote = if (memberSince.isBlank()) "ON THIS DEVICE" else "MEMBER SINCE $memberSince",
                    accent = GhostAccent,
                )
            }
            item(key = "exp_top_song") {
                val top = insights.favoriteSong
                ListeningStatCard(
                    kicker = "Top song",
                    value = top?.track?.title ?: "No plays yet",
                    label = top?.track?.artist.orEmpty(),
                    footnote = top?.let { "${trackCountLabel(it.playCount, "play", "plays")} • ${it.track.artist}" } ?: "PLAY SOMETHING",
                    accent = GhostAccentAlt,
                )
            }
            item(key = "exp_top_artist") {
                ListeningStatCard(
                    kicker = "Top artist",
                    value = topArtist,
                    label = "Artist",
                    footnote = "${trackCountLabel(insights.uniqueTracksCount, "track", "tracks")} • ${trackCountLabel(insights.totalPlays, "play", "plays")}",
                    accent = GhostAccentGlow,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LibraryEntryRow(
            title = "Downloads",
            subtitle = if (downloadedCount == 0) "Nothing saved offline yet" else trackCountLabel(downloadedCount, "track", "tracks") + " ready offline",
            icon = Icons.Rounded.DownloadDone,
            onClick = onOpenDownloads,
        )
        LibraryEntryRow(
            title = "Local music",
            subtitle = if (localCount == 0) "Import audio files from this device" else trackCountLabel(localCount, "file", "files") + " on this device",
            icon = Icons.Outlined.FolderOpen,
            onClick = onOpenLocal,
        )

        Spacer(Modifier.height(6.dp))

        ShowcaseSectionHeader(
            title = "Playlists",
            actionText = "Show all",
            onAction = onShowAllPlaylists,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "liked_music") {
                LikedMusicCard(count = likedCount, onClick = onOpenLiked)
            }
            itemsIndexed(playlists.take(12), key = { _, pl -> "pl_${pl.id}" }) { _, pl ->
                CollectionCard(
                    title = pl.name,
                    subtitle = trackCountLabel(pl.trackCount, "track", "tracks"),
                    artworkUrl = pl.artworkUrl,
                    onClick = { onOpenPlaylist(pl) },
                )
            }
            item(key = "new_playlist") {
                NewPlaylistCard(onClick = onNewPlaylist)
            }
        }

        if (artists.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            ShowcaseSectionHeader(
                title = "Artists",
                actionText = "Show all",
                onAction = onShowAllArtists,
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(artists.take(12), key = { _, a -> "artist_${a.key}" }) { _, artist ->
                    CollectionCard(
                        title = artist.name,
                        subtitle = trackCountLabel(artist.tracks.size, "track", "tracks"),
                        artworkUrl = artist.artworkUrl,
                        onClick = { onOpenArtist(artist) },
                        size = 112.dp,
                        circular = true,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = "$playlistCount playlists • $artistCount artists",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun LibraryEntryRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("library_entry_${title.lowercase().replace(" ", "_")}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(GhostAccentAltContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = GhostAccentAltGlow, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = GhostText, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun LikedMusicCard(count: Int, onClick: () -> Unit) {
    Column(modifier = Modifier.width(132.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(GhostAccent, GhostAccentContainer, GhostContainerHigh)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Favorite, null, tint = GhostText, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text("Liked Music", style = MaterialTheme.typography.titleSmall, color = GhostText, maxLines = 1)
        Text(trackCountLabel(count), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun NewPlaylistCard(onClick: () -> Unit) {
    Column(modifier = Modifier.width(132.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GhostContainerHigh)
                .border(0.5.dp, GhostHairline, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, null, tint = GhostAccentAltGlow, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text("New playlist", style = MaterialTheme.typography.titleSmall, color = GhostText, maxLines = 1)
        Text("Saved to this device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
