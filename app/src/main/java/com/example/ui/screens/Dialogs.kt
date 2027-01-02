package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.example.data.local.AudioSettings
import com.example.data.model.ImportStatus
import com.example.data.model.ListeningStats
import com.example.data.model.Playlist
import com.example.data.model.SourceHealth
import com.example.data.model.SourcePlugin
import com.example.data.model.SourcePriority
import com.example.data.model.ThemePreset
import com.example.data.model.Track
import com.example.ui.SourceSwitcherState
import com.example.ui.components.SourceBadge
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatTime
import com.example.ui.theme.AshRose
import com.example.ui.theme.BloodContainer
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BloodGlow
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.EmberContainerHigh
import com.example.ui.theme.EmberSurface
import com.example.ui.theme.OxidizedRust
import com.example.ui.theme.RustContainer
import com.example.ui.theme.RustGlow
import com.example.ui.theme.RustHairline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportPlaylistSheet(
    prefillUrl: String,
    importStatus: ImportStatus,
    onDismiss: () -> Unit,
    onImportSpotifyUrl: (String, String) -> Unit,
    onImportYouTubeUrl: (String, String) -> Unit,
    onImportDeezerUrl: (String, String) -> Unit,
    onPickPlaylistFile: (String) -> Unit,
    onImportLines: (String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialIsYt = prefillUrl.contains("youtube", ignoreCase = true) || prefillUrl.contains("youtu.be", ignoreCase = true)
    val initialIsDeezer = prefillUrl.contains("deezer.com", ignoreCase = true)
    var url by remember(prefillUrl) { mutableStateOf(if (!initialIsYt && !initialIsDeezer) prefillUrl else "") }
    var ytUrl by remember(prefillUrl) { mutableStateOf(if (initialIsYt) prefillUrl else "") }
    var deezerUrl by remember(prefillUrl) { mutableStateOf(if (initialIsDeezer) prefillUrl else "") }
    var playlistName by remember { mutableStateOf("") }
    var rawLines by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EmberSurface,
        contentColor = BoneWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.importer_title), style = MaterialTheme.typography.headlineMedium, color = BoneWhite, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = AshRose) }
            }
            Text(stringResource(R.string.importer_subtitle), style = MaterialTheme.typography.bodySmall, color = AshRose)

            OutlinedTextField(
                value = playlistName,
                onValueChange = { playlistName = it },
                label = { Text(stringResource(R.string.importer_playlist_name_label)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OxidizedRust,
                    unfocusedBorderColor = RustHairline,
                    focusedTextColor = BoneWhite,
                    unfocusedTextColor = BoneWhite,
                ),
                modifier = Modifier.fillMaxWidth().testTag("import_name_input"),
            )

            // 1. Spotify Public Link Import (saves sourceUrl for 1-tap re-sync!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EmberContainerHigh)
                    .border(0.5.dp, RustHairline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Link, null, tint = BloodGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Spotify Public Playlist / Album Link", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text(stringResource(R.string.importer_url_hint)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BloodCrimson,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("import_spotify_url_input"),
                )
                Button(
                    onClick = { onImportSpotifyUrl(url, playlistName) },
                    enabled = url.isNotBlank() && !importStatus.isImporting,
                    colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson),
                    modifier = Modifier.fillMaxWidth().testTag("import_spotify_button"),
                ) {
                    Text(stringResource(R.string.importer_action_url))
                }
                Text(
                    text = "Zero API key or Spotify login required — works with public playlist and album links.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AshRose,
                )
            }

            // 2. YouTube Music / YouTube Public Playlist Import (BitChord-PC + Nuclear!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EmberContainerHigh)
                    .border(0.5.dp, OxidizedRust.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Link, null, tint = RustGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("YouTube Music Public Playlist (Audio-Only)", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                }
                OutlinedTextField(
                    value = ytUrl,
                    onValueChange = { ytUrl = it },
                    placeholder = { Text("https://music.youtube.com/playlist?list=...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OxidizedRust,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("import_yt_url_input"),
                )
                Button(
                    onClick = { onImportYouTubeUrl(ytUrl, playlistName) },
                    enabled = ytUrl.isNotBlank() && !importStatus.isImporting,
                    colors = ButtonDefaults.buttonColors(containerColor = OxidizedRust),
                    modifier = Modifier.fillMaxWidth().testTag("import_yt_button"),
                ) {
                    Text("Connect & Import YT Music", color = BoneWhite)
                }
            }

            // 3. Deezer Public Playlist / Album Import (Zero API Key!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EmberContainerHigh)
                    .border(0.5.dp, RustHairline, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Link, null, tint = BloodGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Deezer Public Playlist / Album Link", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                }
                OutlinedTextField(
                    value = deezerUrl,
                    onValueChange = { deezerUrl = it },
                    placeholder = { Text("https://www.deezer.com/playlist/...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BloodCrimson,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("import_deezer_url_input"),
                )
                Button(
                    onClick = { onImportDeezerUrl(deezerUrl, playlistName) },
                    enabled = deezerUrl.isNotBlank() && !importStatus.isImporting,
                    colors = ButtonDefaults.buttonColors(containerColor = BloodContainer),
                    modifier = Modifier.fillMaxWidth().testTag("import_deezer_button"),
                ) {
                    Text("Import Deezer Link", color = BoneWhite)
                }
            }

            OutlinedButton(
                onClick = { onPickPlaylistFile(playlistName) },
                enabled = !importStatus.isImporting,
                border = androidx.compose.foundation.BorderStroke(1.dp, OxidizedRust),
                modifier = Modifier.fillMaxWidth().testTag("import_file_button"),
            ) {
                Icon(Icons.Outlined.Description, null, tint = OxidizedRust, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.importer_action_file), color = BoneWhite)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EmberContainerHigh)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.importer_text_label), style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                OutlinedTextField(
                    value = rawLines,
                    onValueChange = { rawLines = it },
                    placeholder = { Text("Daft Punk - Harder Better Faster Stronger\nCarpenter Brut - Turbo Killer") },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OxidizedRust,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("import_lines_input"),
                )
                OutlinedButton(
                    onClick = { onImportLines(rawLines, playlistName) },
                    enabled = rawLines.isNotBlank() && !importStatus.isImporting,
                    modifier = Modifier.fillMaxWidth().testTag("import_lines_button"),
                ) {
                    Text(stringResource(R.string.importer_action_text), color = RustGlow)
                }
            }

            if (importStatus.isImporting) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = {
                            if (importStatus.totalCount > 0) importStatus.matchedCount.toFloat() / importStatus.totalCount.toFloat() else 0.15f
                        },
                        color = BloodCrimson,
                        trackColor = RustHairline,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(importStatus.message, style = MaterialTheme.typography.bodySmall, color = AshRose)
                }
            } else if (importStatus.error != null) {
                Text(importStatus.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else if (importStatus.createdPlaylistName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RustContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = RustGlow, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(importStatus.message, style = MaterialTheme.typography.bodySmall, color = BoneWhite)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsPluginsSheet(
    settings: AudioSettings,
    plugins: List<SourcePlugin>,
    healthMap: Map<String, SourceHealth>,
    resonanceHealth: SourceHealth?,
    lastFmTestStatus: String?,
    stats: ListeningStats,
    cacheSizeMb: Double,
    richPresenceText: String,
    onDismiss: () -> Unit,
    onPingSources: () -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onSelectSourcePriority: (SourcePriority) -> Unit,
    onSelectThemePreset: (ThemePreset) -> Unit,
    onSaveListenBrainz: (String, Boolean) -> Unit,
    onSyncPendingScrobbles: () -> Unit,
    onSaveLastFm: (String, String, Boolean) -> Unit,
    onTestLastFm: (String, String) -> Unit,
    onSaveResonance: (String, String, Boolean) -> Unit,
    onPingResonance: (String) -> Unit,
    onBackupLibrary: () -> Unit,
    onClearCache: () -> Unit,
    onToggleEndlessRadio: (Boolean) -> Unit,
    onToggleSkipSilence: (Boolean) -> Unit,
    onToggleNormalization: (Boolean) -> Unit,
    onTogglePrefetchNext: (Boolean) -> Unit,
    onOpenImporter: () -> Unit = {},
    onCopyFeedback: (String) -> Unit,
    lanSyncRunning: Boolean = false,
    onOpenLanSync: () -> Unit = {},
    onOpenRecommendations: () -> Unit = {},
    recommendationsSummary: String = "On-device · no API",
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var lbToken by remember(settings.listenBrainzToken) { mutableStateOf(settings.listenBrainzToken) }
    var lbEnabled by remember(settings.listenBrainzEnabled) { mutableStateOf(settings.listenBrainzEnabled) }
    var lfmKey by remember(settings.lastFmApiKey) { mutableStateOf(settings.lastFmApiKey) }
    var lfmUser by remember(settings.lastFmUsername) { mutableStateOf(settings.lastFmUsername) }
    var lfmEnabled by remember(settings.lastFmEnabled) { mutableStateOf(settings.lastFmEnabled) }
    var resUrl by remember(settings.resonanceServerUrl) { mutableStateOf(settings.resonanceServerUrl) }
    var resToken by remember(settings.resonanceToken) { mutableStateOf(settings.resonanceToken) }
    var resEnabled by remember(settings.resonanceEnabled) { mutableStateOf(settings.resonanceEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EmberSurface,
        contentColor = BoneWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, color = BoneWhite, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), tint = AshRose) }
            }

            SettingsConnectRow(
                icon = Icons.Rounded.Podcasts,
                title = "Listen together",
                subtitle = if (lanSyncRunning) "LAN sync is on — tap to manage devices" else "Sync playback with a PC or another device on your Wi-Fi",
                badge = if (lanSyncRunning) "ACTIVE" else "LOCAL",
                onClick = onOpenLanSync,
            )
            SettingsConnectRow(
                icon = Icons.Rounded.Computer,
                title = "Connect to PC",
                subtitle = "Pair a BitChord-style desktop client — pair code only, no account",
                badge = "LAN",
                onClick = onOpenLanSync,
            )
            SettingsConnectRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Recommendations",
                subtitle = "Top picks, mixes and Radio are ranked on this device from your own history",
                badge = "ON-DEVICE",
                onClick = onOpenRecommendations,
            )

            // BitChord-style Listening Stats Snapshot Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BloodContainer.copy(alpha = 0.35f))
                    .border(0.5.dp, BloodCrimson.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("LISTENING SNAPSHOT", style = MaterialTheme.typography.labelSmall, color = BloodGlow)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatCell("Plays", stats.totalPlays.toString())
                    StatCell("Liked", stats.likedCount.toString())
                    StatCell("Offline", stats.offlineCount.toString())
                    StatCell("Full-Len", stats.fullLengthCount.toString())
                }
                Text("Top Artist: ${stats.topArtist}", style = MaterialTheme.typography.bodySmall, color = BoneWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // Performance Engine Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmberContainerHigh)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Speed, null, tint = RustGlow, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("High-FPS Audio-Only Engine", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                    Text("Isolated 120fps clock • 20MB HTTP cache • 80MB art cache • Zero video", style = MaterialTheme.typography.bodySmall, color = AshRose)
                }
            }

            // Playlist Importer shortcut (exclusive to Profile / Profile Settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BloodContainer.copy(alpha = 0.45f))
                    .border(0.75.dp, BloodCrimson.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .clickable {
                        onDismiss()
                        onOpenImporter()
                    }
                    .padding(14.dp)
                    .testTag("settings_import_playlists_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(BloodCrimson.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.LibraryAdd, null, tint = BloodGlow, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Import & Sync Playlists", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                    Text("Spotify, YouTube Music, CSV, M3U & JSON", style = MaterialTheme.typography.bodySmall, color = AshRose)
                }
                Icon(Icons.Rounded.ChevronRight, "Open playlist importer", tint = RustGlow, modifier = Modifier.size(20.dp))
            }

            // Nuclear-style Multi-Source Plugin Registry + Live Latency Ping
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Extension, null, tint = OxidizedRust, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_sources), style = MaterialTheme.typography.titleMedium, color = BoneWhite, modifier = Modifier.weight(1f))
                TextButton(onClick = onPingSources, modifier = Modifier.testTag("ping_sources_button")) {
                    Icon(Icons.Outlined.NetworkCheck, null, tint = RustGlow, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test All", color = RustGlow, style = MaterialTheme.typography.labelLarge)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plugins.forEach { plugin ->
                    val health = healthMap[plugin.id]
                    val statusColor = when {
                        health == null -> AshRose
                        health.isChecking -> RustGlow
                        health.isOnline && health.latencyMs < 600 -> Color(0xFF6EE7B7)
                        health.isOnline -> Color(0xFFFBBF24)
                        else -> BloodGlow
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(EmberContainerHigh)
                            .border(0.5.dp, RustHairline, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = plugin.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BoneWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (plugin.zeroApiKey) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(RustContainer)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text("NO KEY", style = MaterialTheme.typography.labelSmall, color = RustGlow)
                                    }
                                }
                                if (health != null && !health.isChecking && health.isOnline) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("${health.latencyMs}ms", style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("${plugin.originProject} • ${plugin.description}", style = MaterialTheme.typography.bodySmall, color = AshRose)
                            if (plugin.repoUrl.startsWith("https://github.com/")) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(BloodContainer.copy(alpha = 0.35f))
                                        .border(0.5.dp, BloodCrimson.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(plugin.repoUrl)).apply {
                                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                                    }
                                                )
                                            }.onFailure {
                                                onCopyFeedback("No browser available to open repository")
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("plugin_repo_${plugin.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Outlined.OpenInNew, null, tint = BloodGlow, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("GitHub Repo", style = MaterialTheme.typography.labelSmall, color = BloodGlow)
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = plugin.enabled,
                            enabled = plugin.id != "local",
                            onCheckedChange = { onTogglePlugin(plugin.id, it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = BloodCrimson),
                        )
                    }
                }
            }

            HorizontalDivider(color = RustHairline)

            // Spotube-style Source Priority Selector
            Text("Audio Source Priority", style = MaterialTheme.typography.titleMedium, color = BoneWhite)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SourcePriority.entries.forEach { priority ->
                    val selected = settings.sourcePriority == priority
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSourcePriority(priority) },
                        label = { Text(priority.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BloodContainer,
                            selectedLabelColor = BloodGlow,
                            containerColor = EmberContainerHigh,
                            labelColor = AshRose,
                        ),
                    )
                }
            }

            // Nuclear-style Custom Accent Theme Presets
            Text("Blood & Rust Accent Theme", style = MaterialTheme.typography.titleMedium, color = BoneWhite)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemePreset.entries.forEach { preset ->
                    val selected = settings.themePreset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectThemePreset(preset) },
                        label = { Text(preset.label) },
                        leadingIcon = {
                            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(preset.primaryHex)))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(preset.primaryHex).copy(alpha = 0.25f),
                            selectedLabelColor = BoneWhite,
                            containerColor = EmberContainerHigh,
                            labelColor = AshRose,
                        ),
                    )
                }
            }

            HorizontalDivider(color = RustHairline)

            // Playback Flags (BitChord + Nuclear)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmberContainerHigh)
                    .padding(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Endless Autoplay Radio", style = MaterialTheme.typography.titleSmall, color = BoneWhite, modifier = Modifier.weight(1f))
                    Switch(checked = settings.endlessRadioEnabled, onCheckedChange = onToggleEndlessRadio, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = BloodCrimson))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Skip Silence (Audio-Only)", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                        // The platform MediaPlayer exposes no silence-trimming API, so this toggle
                        // only persists a preference today. Say so instead of pretending it works —
                        // silently inert settings rows are the fastest way to lose user trust.
                        Text(
                            "Saved for a future player engine · no effect on playback yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = AshRose,
                        )
                    }
                    Switch(checked = settings.skipSilenceEnabled, onCheckedChange = onToggleSkipSilence, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = OxidizedRust))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Loudness Normalization (Nuclear)", style = MaterialTheme.typography.titleSmall, color = BoneWhite, modifier = Modifier.weight(1f))
                    Switch(checked = settings.normalizationEnabled, onCheckedChange = onToggleNormalization, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = BloodCrimson))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Prefetch Next Stream (Nuclear)", style = MaterialTheme.typography.titleSmall, color = BoneWhite, modifier = Modifier.weight(1f))
                    Switch(checked = settings.prefetchNextEnabled, onCheckedChange = onTogglePrefetchNext, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = OxidizedRust))
                }
            }

            // Scrobbling & Connected Services (BitChord-PC + Nuclear)
            Text(stringResource(R.string.settings_scrobbling), style = MaterialTheme.typography.titleMedium, color = BoneWhite)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmberContainerHigh)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(richPresenceText))
                        onCopyFeedback("Now Playing status copied")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, OxidizedRust.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, tint = OxidizedRust, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Rich Presence Status", color = BoneWhite)
                }
                OutlinedTextField(
                    value = lbToken,
                    onValueChange = { lbToken = it },
                    label = { Text("ListenBrainz User Token (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OxidizedRust,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable live scrobbling", style = MaterialTheme.typography.bodyMedium, color = BoneWhite, modifier = Modifier.weight(1f))
                    Switch(checked = lbEnabled, onCheckedChange = { lbEnabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = BloodCrimson))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSaveListenBrainz(lbToken, lbEnabled) },
                        modifier = Modifier.weight(1f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RustHairline),
                    ) {
                        Text("Save LB", color = BoneWhite)
                    }
                    OutlinedButton(
                        onClick = onSyncPendingScrobbles,
                        enabled = settings.pendingScrobbles.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BloodCrimson.copy(alpha = 0.6f)),
                    ) {
                        Text("Sync (${settings.pendingScrobbles.size})", color = if (settings.pendingScrobbles.isNotEmpty()) BloodGlow else AshRose)
                    }
                }
            }

            // Last.fm Connection Card (BitChord-PC + Nuclear)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmberContainerHigh)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Last.fm Scrobbler", style = MaterialTheme.typography.titleSmall, color = BoneWhite, modifier = Modifier.weight(1f))
                    if (!lastFmTestStatus.isNullOrBlank()) {
                        Text(lastFmTestStatus, style = MaterialTheme.typography.labelSmall, color = RustGlow)
                    }
                }
                OutlinedTextField(
                    value = lfmUser,
                    onValueChange = { lfmUser = it },
                    label = { Text("Last.fm Username") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OxidizedRust, unfocusedBorderColor = RustHairline, focusedTextColor = BoneWhite, unfocusedTextColor = BoneWhite),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = lfmKey,
                    onValueChange = { lfmKey = it },
                    label = { Text("Last.fm API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OxidizedRust, unfocusedBorderColor = RustHairline, focusedTextColor = BoneWhite, unfocusedTextColor = BoneWhite),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Last.fm", style = MaterialTheme.typography.bodyMedium, color = BoneWhite)
                        // Only the key/username verification call reads this flag today; listens are
                        // scrobbled to ListenBrainz only. Say so rather than promising a scrobble.
                        Text("Verify only · plays are not scrobbled to Last.fm yet", style = MaterialTheme.typography.labelSmall, color = AshRose)
                    }
                    Switch(checked = lfmEnabled, onCheckedChange = { lfmEnabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = BloodCrimson))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onSaveLastFm(lfmKey, lfmUser, lfmEnabled) }, modifier = Modifier.weight(1f), border = androidx.compose.foundation.BorderStroke(1.dp, RustHairline)) {
                        Text("Save", color = BoneWhite)
                    }
                    OutlinedButton(onClick = { onTestLastFm(lfmKey, lfmUser) }, enabled = lfmKey.isNotBlank(), modifier = Modifier.weight(1f), border = androidx.compose.foundation.BorderStroke(1.dp, OxidizedRust)) {
                        Text("Verify", color = RustGlow)
                    }
                }
            }

            // Resonance / Custom Self-Hosted Server Card (BitChord-PC)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmberContainerHigh)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Resonance / Self-Hosted Server", style = MaterialTheme.typography.titleSmall, color = BoneWhite, modifier = Modifier.weight(1f))
                    if (resonanceHealth != null && !resonanceHealth.isChecking) {
                        val txt = if (resonanceHealth.isOnline) "${resonanceHealth.latencyMs}ms" else "Offline"
                        val clr = if (resonanceHealth.isOnline) Color(0xFF6EE7B7) else BloodGlow
                        Text(txt, style = MaterialTheme.typography.labelSmall, color = clr)
                    }
                }
                OutlinedTextField(
                    value = resUrl,
                    onValueChange = { resUrl = it },
                    label = { Text("Server URL (https://...)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OxidizedRust, unfocusedBorderColor = RustHairline, focusedTextColor = BoneWhite, unfocusedTextColor = BoneWhite),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = resToken,
                    onValueChange = { resToken = it },
                    label = { Text("Access Token (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OxidizedRust, unfocusedBorderColor = RustHairline, focusedTextColor = BoneWhite, unfocusedTextColor = BoneWhite),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Server Sync", style = MaterialTheme.typography.bodyMedium, color = BoneWhite)
                        // The saved URL/token are used by the manual Ping only; no library data is
                        // pushed to the server automatically.
                        Text("Reachability check only · nothing syncs automatically", style = MaterialTheme.typography.labelSmall, color = AshRose)
                    }
                    Switch(checked = resEnabled, onCheckedChange = { resEnabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = BoneWhite, checkedTrackColor = BloodCrimson))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onSaveResonance(resUrl, resToken, resEnabled) }, modifier = Modifier.weight(1f), border = androidx.compose.foundation.BorderStroke(1.dp, RustHairline)) {
                        Text("Save", color = BoneWhite)
                    }
                    OutlinedButton(onClick = { onPingResonance(resUrl) }, enabled = resUrl.isNotBlank(), modifier = Modifier.weight(1f), border = androidx.compose.foundation.BorderStroke(1.dp, BloodCrimson.copy(alpha = 0.6f))) {
                        Text("Ping", color = BloodGlow)
                    }
                }
            }

            // Full Library Backup (JSON) — Nuclear feature
            OutlinedButton(
                onClick = onBackupLibrary,
                border = androidx.compose.foundation.BorderStroke(1.dp, OxidizedRust),
                modifier = Modifier.fillMaxWidth().testTag("settings_backup_library_button"),
            ) {
                Text("Export Full Library Backup (JSON)", color = BoneWhite)
            }

            // Offline Vault Storage
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmberContainerHigh)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CloudDownload, null, tint = OxidizedRust)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_storage), style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                    Text("%.2f MB cached audio • Zero telemetry".format(cacheSizeMb), style = MaterialTheme.typography.bodySmall, color = AshRose)
                }
                TextButton(onClick = onClearCache) {
                    Icon(Icons.Outlined.DeleteSweep, null, tint = BloodGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear", color = BloodGlow)
                }
            }

            // About Gost Music
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BloodContainer.copy(alpha = 0.35f))
                    .border(0.5.dp, BloodCrimson.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.gost_music_logo),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Gost Music v1.1.0 • MIT Open Source", style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                    Text("UI inspired by BitChord • Plugins & lyrics from Nuclear • Spotify import & source-matching from Spotube.", style = MaterialTheme.typography.bodySmall, color = AshRose)
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = BoneWhite)
        Text(label, style = MaterialTheme.typography.labelSmall, color = AshRose)
    }
}

@Composable
fun SourceSwitcherDialog(
    state: SourceSwitcherState,
    onDismiss: () -> Unit,
    onSelect: (Track, Track) -> Unit,
) {
    val target = state.targetTrack ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmberSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SwapHoriz, null, tint = BloodGlow, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Switch Audio Source", color = BoneWhite, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Current: ${target.title} (${target.source.label})", style = MaterialTheme.typography.bodySmall, color = AshRose)
                when {
                    state.isLoading -> {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = BloodCrimson, strokeWidth = 2.dp)
                        }
                    }
                    state.alternates.isEmpty() -> {
                        Text("No alternate audio matches found right now.", style = MaterialTheme.typography.bodyMedium, color = AshRose)
                    }
                    else -> {
                        state.alternates.forEach { alt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EmberContainerHigh)
                                    .border(0.5.dp, RustHairline, RoundedCornerShape(12.dp))
                                    .clickable { onSelect(target, alt) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TrackArtwork(alt.artworkUrl, alt.title, size = 40.dp, cornerRadius = 8.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(alt.title, style = MaterialTheme.typography.titleSmall, color = BoneWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        SourceBadge(alt)
                                        Spacer(Modifier.width(6.dp))
                                        Text("${alt.artist} • ${formatTime(alt.durationMs)}", style = MaterialTheme.typography.bodySmall, color = AshRose, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = BoneWhite) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackInspectorDialog(
    track: Track,
    onDismiss: () -> Unit,
    onSwitchSource: () -> Unit,
    onExploreArtist: (String) -> Unit = {},
) {
    val splitArtists = remember(track.artist) {
        track.artist
            .split(Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?|\bx\b)\s*""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmberSurface,
        title = { Text("Track Details", color = BoneWhite, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(track.artworkUrl, track.title, size = 56.dp, cornerRadius = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                        Text(track.artist, style = MaterialTheme.typography.bodySmall, color = AshRose)
                    }
                }
                HorizontalDivider(color = RustHairline)
                InspectorRow("Album", track.album.ifBlank { "—" })
                InspectorRow("Genre", track.genre.ifBlank { "—" })
                InspectorRow("Provider", track.source.label)
                InspectorRow("Codec / Rate", "${track.codec} • ${if (track.bitrateKbps > 0) "${track.bitrateKbps} kbps" else "Native"}")
                InspectorRow("Duration", if (track.durationMs > 0) formatTime(track.durationMs) else "Stream")
                InspectorRow("Offline Vault", if (track.isOfflineAvailable) "Cached locally" else "Streaming")
                if (splitArtists.isNotEmpty()) {
                    HorizontalDivider(color = RustHairline.copy(alpha = 0.6f))
                    Text("Explore Artist", style = MaterialTheme.typography.labelMedium, color = RustGlow)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        splitArtists.forEach { artistName ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onDismiss()
                                    onExploreArtist(artistName)
                                },
                                label = { Text(artistName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = EmberContainerHigh,
                                    labelColor = BoneWhite,
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDismiss(); onSwitchSource() }, colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson)) {
                Text("Switch Source")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AshRose) }
        },
    )
}

@Composable
private fun InspectorRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AshRose)
        Text(value, style = MaterialTheme.typography.bodySmall, color = BoneWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmberSurface,
        title = { Text("New Playlist", color = BoneWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BloodCrimson,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.testTag("create_playlist_name_input"),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OxidizedRust,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, desc); onDismiss() },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson),
                modifier = Modifier.testTag("create_playlist_confirm"),
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AshRose) }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNew: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmberSurface,
        title = { Text("Add \"${track.title}\"", color = BoneWhite, maxLines = 1) },
        text = {
            if (playlists.isEmpty()) {
                Text("No playlists yet. Create your first one below.", color = AshRose)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(EmberContainerHigh)
                                .clickable { onSelectPlaylist(pl); onDismiss() }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.QueueMusic, null, tint = OxidizedRust, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(pl.name, style = MaterialTheme.typography.titleSmall, color = BoneWhite)
                                Text("${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = AshRose)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onCreateNew() }) { Text("+ New Playlist", color = BloodGlow) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = AshRose) }
        },
    )
}

@Composable
fun EditPlaylistDialog(
    playlist: Playlist,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    var desc by remember(playlist.id) { mutableStateOf(playlist.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmberSurface,
        title = { Text("Edit Playlist", color = BoneWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BloodCrimson,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                    modifier = Modifier.testTag("edit_playlist_name_input"),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OxidizedRust,
                        unfocusedBorderColor = RustHairline,
                        focusedTextColor = BoneWhite,
                        unfocusedTextColor = BoneWhite,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, desc); onDismiss() },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson),
                modifier = Modifier.testTag("edit_playlist_save"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AshRose) }
        },
    )
}

/** Compact settings row used by the Connect / Recommendations section. */
@Composable
private fun SettingsConnectRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EmberContainerHigh)
            .border(0.5.dp, RustHairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(RustContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = RustGlow, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = BoneWhite, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(BloodCrimson.copy(alpha = 0.18f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(badge, style = MaterialTheme.typography.labelSmall, color = BloodGlow)
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AshRose, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = AshRose, modifier = Modifier.size(18.dp))
    }
}
