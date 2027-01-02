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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BrowseGenre
import com.example.data.model.SearchFilter
import com.example.data.model.Track
import com.example.player.PlaybackState
import com.example.ui.SearchUiState
import com.example.ui.components.GostBrandTopBar
import com.example.ui.components.TrackRow
import com.example.ui.theme.GhostAccentContainer
import com.example.ui.theme.GhostAccent
import com.example.ui.theme.GhostAccentGlow
import com.example.ui.theme.GhostText
import com.example.ui.theme.GhostContainerHigh
import com.example.ui.theme.GhostSurface
import com.example.ui.theme.GhostAccentAlt
import com.example.ui.theme.GhostHairline

@Composable
fun SearchScreen(
    searchState: SearchUiState,
    genres: List<BrowseGenre>,
    playback: PlaybackState,
    likedIds: Set<String>,
    downloadingIds: Set<String>,
    bottomPadding: Dp,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onGenreClick: (BrowseGenre) -> Unit,
    onOpenSettings: () -> Unit,
    onPlayFromList: (List<Track>, Int) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onToggleDownload: (Track) -> Unit,
    onShare: (Track) -> Unit,
    onSwitchSource: (Track) -> Unit,
    onInspectTrack: (Track) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val genreRows = remember(genres) { genres.chunked(3) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
    ) {
        item {
            GostBrandTopBar(
                subtitle = "Audius, Deezer, Live Radio, Archive & iTunes",
                onSettingsClick = onOpenSettings,
            )
        }

        item {
            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        stringResource(R.string.search_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = GhostAccentAlt)
                },
                trailingIcon = {
                    if (searchState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GhostContainerHigh,
                    unfocusedContainerColor = GhostSurface,
                    focusedBorderColor = GhostAccent,
                    unfocusedBorderColor = GhostHairline,
                    focusedTextColor = GhostText,
                    unfocusedTextColor = GhostText,
                    cursorColor = GhostAccent,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("search_input"),
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = SearchFilter.entries,
                    key = { it.name },
                    contentType = { "filter" },
                ) { filter ->
                    val selected = searchState.filter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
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
                        modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        if (searchState.isSearching) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = GhostAccent, strokeWidth = 2.5.dp)
                }
            }
        } else if (searchState.hasSearched) {
            if (searchState.results.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = GhostAccentAlt.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.search_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                item {
                    Text(
                        text = "${searchState.results.size} audio matches",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                itemsIndexed(searchState.results, key = { idx, t -> "sr_${idx}_${t.id}" }, contentType = { _, _ -> "track" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.id == track.id,
                        isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                        isLiked = track.id in likedIds || track.isLiked,
                        isDownloading = track.id in downloadingIds,
                        onClick = { onPlayFromList(searchState.results, idx) },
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
        } else {
            item {
                Text(
                    text = stringResource(R.string.search_browse_moods),
                    style = MaterialTheme.typography.titleLarge,
                    color = GhostText,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                )
            }
            items(
                items = genreRows,
                key = { pair -> pair.joinToString("_") { it.name } },
                contentType = { "genre_row" },
            ) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { genre ->
                        val accent = remember(genre.accentHex) { Color(genre.accentHex) }
                        val tileBrush = remember(genre.accentHex) {
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = 0.05f),
                                    GhostContainerHigh.copy(alpha = 0.72f),
                                )
                            )
                        }
                        val tileBorder = remember(genre.accentHex) {
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.24f), accent.copy(alpha = 0.55f))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(86.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(tileBrush)
                                .border(0.85.dp, tileBorder, RoundedCornerShape(18.dp))
                                .clickable { onGenreClick(genre) }
                                .padding(14.dp)
                                .testTag("genre_tile_${genre.name.lowercase().replace(" ", "_")}"),
                        ) {
                            Text(
                                text = genre.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = GhostText,
                                modifier = Modifier.align(Alignment.BottomStart),
                            )
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = accent.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(22.dp),
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
