package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sync.LanSyncState
import com.example.ui.theme.AshRose
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BloodGlow
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.EmberContainerHigh
import com.example.ui.theme.EmberSurface
import com.example.ui.theme.OxidizedRust
import com.example.ui.theme.RustGlow
import com.example.ui.theme.RustHairline

/**
 * "Listen together" / "Connect to PC" — a zero-cloud LAN bridge.
 *
 * The phone hosts a tiny JSON server on the local network; a desktop companion (for example
 * BitChord-style remote clients such as https://github.com/Bntagaaa/BitChord-Android-Connect)
 * or any web player can pair with the shown code and drive playback. Nothing leaves the LAN.
 */
@Composable
fun LanSyncDialog(
    state: LanSyncState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    snackbarHostState: SnackbarHostState = SnackbarHostState(),
) {
    val clipboard = LocalClipboardManager.current

    fun copy(label: String, text: String) {
        clipboard.setText(AnnotatedString(text))
        onCopy("$label copied")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmberSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Podcasts, null, tint = BloodGlow, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Listen together",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = BoneWhite,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Sync this phone with a PC or another device on the same Wi-Fi. No accounts, no cloud, no API keys — the phone hosts a small local endpoint.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AshRose,
                )
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(EmberContainerHigh)
                        .border(0.5.dp, RustHairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isRunning) "Server running" else "Server off",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.isRunning) BloodGlow else AshRose,
                        )
                        Text(
                            text = if (state.isRunning) {
                                "${state.clients} device(s) connected · ${state.lastEvent}"
                            } else {
                                "Turn this on to accept remote playback commands"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AshRose,
                        )
                    }
                    Switch(
                        checked = state.isRunning,
                        onCheckedChange = { enabled -> if (enabled) onStart() else onStop() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BoneWhite,
                            checkedTrackColor = BloodCrimson,
                            uncheckedThumbColor = AshRose,
                            uncheckedTrackColor = EmberContainerHigh,
                        ),
                        modifier = Modifier.testTag("lan_sync_switch"),
                    )
                }

                if (state.isRunning) {
                    Spacer(Modifier.height(12.dp))
                    InfoRow(
                        label = "Endpoint",
                        value = state.endpoint.ifBlank { "Waiting for Wi-Fi…" },
                        onCopy = { copy("Endpoint", state.endpoint) },
                    )
                    InfoRow(
                        label = "Pairing code",
                        value = state.pairCode,
                        onCopy = { copy("Pairing code", state.pairCode) },
                    )
                }

                state.error?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Desktop client",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BoneWhite,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    // The endpoint is a raw TCP socket with one JSON object per line — a browser
                    // page cannot open it directly, so don't imply that pasting the address works.
                    text = "The endpoint is a plain TCP socket (not a web server): one JSON line in, one JSON line out. Point a desktop companion at it and send PAIR <code> first, then STATE, PLAY, PAUSE, NEXT, PREV or SEEK <ms>. A browser page needs a small local bridge to forward those lines.\n\nClient project: github.com/Bntagaaa/BitChord-Android-Connect",
                    style = MaterialTheme.typography.bodySmall,
                    color = AshRose,
                )

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Computer, null, tint = OxidizedRust, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Both devices must share the same Wi-Fi network.",
                        style = MaterialTheme.typography.labelMedium,
                        color = RustGlow,
                    )
                }
                Spacer(Modifier.height(12.dp))
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        confirmButton = {
            if (state.isRunning) {
                OutlinedButton(onClick = onStop) { Text("Stop server") }
            } else {
                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson),
                    modifier = Modifier.testTag("lan_sync_start"),
                ) {
                    Text("Start server")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    // Convenience: also expose the endpoint through the Android share sheet flow.
                    if (state.endpoint.isNotBlank()) {
                        copy("Endpoint", state.endpoint)
                    }
                    onDismiss()
                },
            ) {
                Text("Close", color = AshRose)
            }
        },
    )
}

@Composable
private fun InfoRow(label: String, value: String, onCopy: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(EmberContainerHigh.copy(alpha = 0.7f))
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = AshRose)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BoneWhite,
            )
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Rounded.ContentCopy, "Copy $label", tint = AshRose, modifier = Modifier.size(17.dp))
        }
    }
}
