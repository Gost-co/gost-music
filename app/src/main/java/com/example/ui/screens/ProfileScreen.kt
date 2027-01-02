package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ListeningStats
import com.example.data.model.ProfilePresets
import com.example.data.model.UserProfile
import com.example.ui.components.GostBrandTopBar
import com.example.ui.theme.GhostTextMuted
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

private val avatarRingLabels = listOf("Blood", "Rust", "Ember", "Steel")

private fun avatarRingBrush(index: Int): Brush = when (index.coerceIn(0, 3)) {
    0 -> Brush.linearGradient(listOf(GhostAccent, GhostAccentGlow))
    1 -> Brush.linearGradient(listOf(GhostAccentAlt, GhostAccentAltGlow))
    2 -> Brush.linearGradient(listOf(GhostAccent, GhostAccentAlt))
    else -> Brush.linearGradient(listOf(GhostTextMuted, GhostHairline))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    stats: ListeningStats,
    isLoadingForYou: Boolean,
    bottomPadding: Dp,
    onOpenImporter: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInsights: () -> Unit,
    onPickAvatar: () -> Unit,
    onClearAvatar: () -> Unit,
    onSaveMeta: (name: String, handle: String, bio: String) -> Unit,
    onSelectBadge: (Int) -> Unit,
    onToggleCategory: (String) -> Unit,
    onAddCategory: (String) -> Unit,
    onToggleSinger: (String) -> Unit,
    onAddSinger: (String) -> Unit,
    onToggleLanguage: (String) -> Unit,
    onAddLanguage: (String) -> Unit,
    onToggleAutoTune: (Boolean) -> Unit,
    onToggleExplicit: (Boolean) -> Unit,
    onTogglePreferFullLength: (Boolean) -> Unit,
    onPlayTasteMix: () -> Unit,
    onApplyTasteToHome: () -> Unit,
    onShareTasteCard: () -> Unit,
    onResetProfile: () -> Unit,
) {
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }

    val mergedCategories = remember(profile.categories) {
        (profile.categories + ProfilePresets.categories).distinctBy { it.lowercase() }
    }
    val mergedSingers = remember(profile.favoriteSingers) {
        (profile.favoriteSingers + ProfilePresets.singers).distinctBy { it.lowercase() }
    }
    val mergedLanguages = remember(profile.languages) {
        (profile.languages + ProfilePresets.languages).distinctBy { it.lowercase() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
    ) {
        item(key = "topbar") {
            GostBrandTopBar(
                subtitle = "Your sound identity",
                showImportAction = true,
                onImportClick = onOpenImporter,
                onSettingsClick = onOpenSettings,
            )
        }

        // Hero identity & quick actions card
        item(key = "hero") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = GhostSurface,
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(GhostAccent.copy(alpha = 0.65f), GhostAccentAlt.copy(alpha = 0.45f))
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    GhostAccentContainer.copy(alpha = 0.72f),
                                    GhostSurface,
                                    GhostAccentAltContainer.copy(alpha = 0.55f),
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .clickable(onClick = onPickAvatar)
                                    .testTag("profile_avatar_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .border(2.5.dp, avatarRingBrush(profile.avatarBadgeIndex), CircleShape)
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .background(GhostContainerHigh),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val safeAvatar = profile.avatarUri.takeIf {
                                        it.startsWith("content://", ignoreCase = true) ||
                                            it.startsWith("https://", ignoreCase = true)
                                    }
                                    if (safeAvatar != null) {
                                        AsyncImage(
                                            model = Uri.parse(safeAvatar),
                                            contentDescription = "Profile photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(R.drawable.gost_music_logo),
                                            contentDescription = "Default ghost avatar",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(GhostAccent)
                                        .border(1.5.dp, GhostSurface, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Change avatar",
                                        tint = GhostText,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = GhostText,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Text(
                                    text = profile.handle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GhostAccentAltGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (profile.bio.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = profile.bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GhostAccent.copy(alpha = 0.2f))
                                        .border(1.dp, GhostAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = profile.tasteSummaryBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GhostAccentGlow,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.testTag("profile_taste_badge"),
                                    )
                                }
                            }

                            IconButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.testTag("profile_edit_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit profile",
                                    tint = GhostText,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onPlayTasteMix,
                                enabled = !isLoadingForYou,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GhostAccent,
                                    contentColor = GhostText,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_play_taste_mix_button"),
                            ) {
                                if (isLoadingForYou) {
                                    CircularProgressIndicator(
                                        color = GhostText,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Play Taste Mix",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            OutlinedButton(
                                onClick = onApplyTasteToHome,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, GhostAccentAlt.copy(alpha = 0.8f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_apply_home_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = null,
                                    tint = GhostAccentAltGlow,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Apply Home",
                                    color = GhostText,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Listening Stats Strip — opens Listening Insights modal dashboard
        item(key = "stats") {
            Surface(
                onClick = onOpenInsights,
                shape = RoundedCornerShape(18.dp),
                color = GhostSurface,
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(GhostAccent.copy(alpha = 0.55f), GhostAccentAlt.copy(alpha = 0.4f))
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("profile_open_insights_button"),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = GhostAccentGlow,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "LISTENING INSIGHTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = GhostAccentGlow,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Tap to view",
                            style = MaterialTheme.typography.labelSmall,
                            color = GhostAccentAltGlow,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Listening Insights",
                            tint = GhostAccentAltGlow,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatTile(
                            icon = Icons.Rounded.GraphicEq,
                            label = "Plays",
                            value = stats.totalPlays.toString(),
                            accent = GhostAccentGlow,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            icon = Icons.Rounded.Favorite,
                            label = "Liked",
                            value = stats.likedCount.toString(),
                            accent = GhostAccent,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            icon = Icons.Rounded.OfflinePin,
                            label = "Offline",
                            value = stats.offlineCount.toString(),
                            accent = GhostAccentAltGlow,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            icon = Icons.Outlined.Person,
                            label = "Top",
                            value = stats.topArtist.ifBlank { "—" },
                            accent = GhostText,
                            modifier = Modifier.weight(1.35f),
                        )
                    }
                }
            }
        }

        // Categories / Genres Selector
        item(key = "categories") {
            TasteSelectorCard(
                icon = Icons.Outlined.Category,
                title = "Categories & Genres",
                subtitle = "Pick the sounds that fuel your mix (${profile.categories.size} selected)",
                placeholder = "Add category (e.g. Drill, Qawwali)...",
                items = mergedCategories,
                selectedItems = profile.categories,
                accentColor = GhostAccent,
                testTagPrefix = "profile_cat",
                onToggle = onToggleCategory,
                onAddCustom = onAddCategory,
            )
        }

        // Favorite Singers Selector
        item(key = "singers") {
            TasteSelectorCard(
                icon = Icons.Rounded.Mic,
                title = "Favorite Singers",
                subtitle = "Artists prioritized in your feed & Taste Mix (${profile.favoriteSingers.size} selected)",
                placeholder = "Add singer (e.g. Honey Singh, Babbu Maan)...",
                items = mergedSingers,
                selectedItems = profile.favoriteSingers,
                accentColor = GhostAccentAlt,
                testTagPrefix = "profile_singer",
                onToggle = onToggleSinger,
                onAddCustom = onAddSinger,
            )
        }

        // Languages Selector
        item(key = "languages") {
            TasteSelectorCard(
                icon = Icons.Outlined.Language,
                title = "Song Languages",
                subtitle = "Languages used to tune your discovery shelves (${profile.languages.size} selected)",
                placeholder = "Add language (e.g. Punjabi, Rajasthani)...",
                items = mergedLanguages,
                selectedItems = profile.languages,
                accentColor = GhostAccentGlow,
                testTagPrefix = "profile_lang",
                onToggle = onToggleLanguage,
                onAddCustom = onAddLanguage,
            )
        }

        // Discovery Preferences Card
        item(key = "discovery_prefs") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GhostSurface,
                border = BorderStroke(1.dp, GhostHairline.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GhostAccentAltContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Tune, null, tint = GhostAccentAltGlow, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Discovery Preferences",
                                style = MaterialTheme.typography.titleMedium,
                                color = GhostText,
                            )
                            Text(
                                text = "Controls how your profile tunes live audio feeds",
                                style = MaterialTheme.typography.bodySmall,
                                color = GhostTextMuted,
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = GhostHairline.copy(alpha = 0.5f))

                    ProfileSwitchRow(
                        title = "Auto-Tune Home Feed",
                        subtitle = "Refresh \"Picked For You\" shelf on Home from your taste",
                        checked = profile.autoTuneHome,
                        onCheckedChange = onToggleAutoTune,
                        testTag = "profile_switch_autotune",
                    )
                    HorizontalDivider(color = GhostHairline.copy(alpha = 0.35f))
                    ProfileSwitchRow(
                        title = "Prefer Full-Length Open Streams",
                        subtitle = "Rank full Audius tracks ahead of catalog previews",
                        checked = profile.preferFullLength,
                        onCheckedChange = onTogglePreferFullLength,
                        testTag = "profile_switch_fulllength",
                    )
                    HorizontalDivider(color = GhostHairline.copy(alpha = 0.35f))
                    ProfileSwitchRow(
                        title = "Include Explicit Tracks",
                        subtitle = "Turn off to hide tracks tagged as explicit",
                        checked = profile.includeExplicit,
                        onCheckedChange = onToggleExplicit,
                        testTag = "profile_switch_explicit",
                    )
                }
            }
        }

        // Import & Sync Playlists Card (moved exclusively into Profile)
        item(key = "import_playlists") {
            Surface(
                onClick = onOpenImporter,
                shape = RoundedCornerShape(20.dp),
                color = GhostSurface,
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(GhostAccent.copy(alpha = 0.65f), GhostAccentAlt.copy(alpha = 0.55f))
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("profile_import_playlists_card"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(GhostAccentContainer.copy(alpha = 0.6f), GhostContainerHigh, GhostAccentAltContainer.copy(alpha = 0.55f))
                            )
                        )
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GhostAccent.copy(alpha = 0.22f))
                                .border(1.dp, GhostAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryAdd,
                                contentDescription = null,
                                tint = GhostAccentGlow,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import & Sync Playlists",
                                style = MaterialTheme.typography.titleSmall,
                                color = GhostText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Spotify public links, YouTube Music playlists, CSV, M3U & JSON",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(GhostAccent)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.action_import),
                                style = MaterialTheme.typography.labelLarge,
                                color = GhostText,
                            )
                        }
                    }
                }
            }
        }

        // Share & Reset Footer Actions
        item(key = "footer_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onShareTasteCard,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GhostContainerHigh,
                        contentColor = GhostText,
                    ),
                    border = BorderStroke(1.dp, GhostAccent.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_share_taste_button"),
                ) {
                    Icon(Icons.Outlined.Share, null, tint = GhostAccentGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share Taste Card", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    border = BorderStroke(1.dp, GhostHairline),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("profile_reset_button"),
                ) {
                    Icon(Icons.Outlined.RestartAlt, null, tint = GhostTextMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset", color = GhostText, maxLines = 1)
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio, badgeIdx ->
                onSaveMeta(name, handle, bio)
                onSelectBadge(badgeIdx)
                showEditDialog = false
            },
            onPickAvatar = onPickAvatar,
            onClearAvatar = onClearAvatar,
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = GhostSurface,
            titleContentColor = GhostText,
            textContentColor = GhostTextMuted,
            title = { Text("Reset Profile?") },
            text = { Text("This will restore your display info, avatar, categories, favorite singers, and languages to defaults.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetProfile()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GhostAccent),
                    modifier = Modifier.testTag("profile_reset_confirm_button"),
                ) {
                    Text("Reset", color = GhostText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = GhostTextMuted)
                }
            },
        )
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GhostSurface,
        border = BorderStroke(0.8.dp, GhostHairline.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = GhostText,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = GhostTextMuted,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TasteSelectorCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    placeholder: String,
    items: List<String>,
    selectedItems: List<String>,
    accentColor: Color,
    testTagPrefix: String,
    onToggle: (String) -> Unit,
    onAddCustom: (String) -> Unit,
) {
    var customInput by rememberSaveable { mutableStateOf("") }

    fun submitCustom() {
        val clean = customInput.trim()
        if (clean.isNotBlank()) {
            onAddCustom(clean)
            customInput = ""
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GhostSurface,
        border = BorderStroke(1.dp, GhostHairline.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = GhostText,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = GhostTextMuted,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items.forEach { label ->
                    val selected = selectedItems.any { it.equals(label, ignoreCase = true) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accentColor.copy(alpha = 0.24f) else GhostContainerHigh,
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.8.dp,
                            color = if (selected) accentColor else GhostHairline.copy(alpha = 0.65f),
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggle(label) }
                            .testTag("${testTagPrefix}_${label.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = GhostText,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) GhostText else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    placeholder = {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = GhostTextMuted.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitCustom() }),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = GhostHairline,
                        focusedTextColor = GhostText,
                        unfocusedTextColor = GhostText,
                        cursorColor = accentColor,
                        focusedContainerColor = GhostContainerHigh,
                        unfocusedContainerColor = GhostContainerHigh.copy(alpha = 0.7f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${testTagPrefix}_custom_input"),
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = ::submitCustom,
                    enabled = customInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = GhostText,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_add_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
    }
}

@Composable
private fun ProfileSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = GhostText)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GhostTextMuted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = GhostText,
                checkedTrackColor = GhostAccent,
                uncheckedThumbColor = GhostTextMuted,
                uncheckedTrackColor = GhostContainerHigh,
            ),
        )
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (name: String, handle: String, bio: String, badgeIndex: Int) -> Unit,
    onPickAvatar: () -> Unit,
    onClearAvatar: () -> Unit,
) {
    var name by remember { mutableStateOf(profile.displayName) }
    var handle by remember { mutableStateOf(profile.handle) }
    var bio by remember { mutableStateOf(profile.bio) }
    var badgeIdx by remember { mutableIntStateOf(profile.avatarBadgeIndex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GhostSurface,
        titleContentColor = GhostText,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = GhostAccentGlow, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Edit Profile")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GhostAccent,
                        unfocusedBorderColor = GhostHairline,
                        focusedTextColor = GhostText,
                        unfocusedTextColor = GhostText,
                        focusedLabelColor = GhostAccentGlow,
                        unfocusedLabelColor = GhostTextMuted,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("profile_dialog_name"),
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Handle") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GhostAccent,
                        unfocusedBorderColor = GhostHairline,
                        focusedTextColor = GhostText,
                        unfocusedTextColor = GhostText,
                        focusedLabelColor = GhostAccentGlow,
                        unfocusedLabelColor = GhostTextMuted,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("profile_dialog_handle"),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GhostAccent,
                        unfocusedBorderColor = GhostHairline,
                        focusedTextColor = GhostText,
                        unfocusedTextColor = GhostText,
                        focusedLabelColor = GhostAccentGlow,
                        unfocusedLabelColor = GhostTextMuted,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("profile_dialog_bio"),
                )

                Text(
                    text = "Avatar Ring Style",
                    style = MaterialTheme.typography.labelLarge,
                    color = GhostTextMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    avatarRingLabels.forEachIndexed { idx, label ->
                        val selected = badgeIdx == idx
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { badgeIdx = idx }
                                .padding(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(avatarRingBrush(idx))
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) GhostText else Color.Transparent,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = GhostText, modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) GhostText else GhostTextMuted)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onPickAvatar,
                        border = BorderStroke(1.dp, GhostHairline),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, null, tint = GhostText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photo", color = GhostText, maxLines = 1)
                    }
                    if (profile.avatarUri.isNotBlank()) {
                        OutlinedButton(
                            onClick = onClearAvatar,
                            border = BorderStroke(1.dp, GhostAccent.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = GhostAccentGlow, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = GhostAccentGlow, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, handle, bio, badgeIdx) },
                colors = ButtonDefaults.buttonColors(containerColor = GhostAccent),
                modifier = Modifier.testTag("profile_dialog_save"),
            ) {
                Text("Save", color = GhostText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = GhostTextMuted)
            }
        },
    )
}
