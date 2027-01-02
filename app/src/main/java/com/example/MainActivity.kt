package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import com.example.ui.GostMusicRoot
import com.example.ui.GostViewModel
import com.example.ui.components.LocalAppBackdrop
import com.example.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.example.ui.theme.GhostBlack

class MainActivity : ComponentActivity() {
    private val viewModel: GostViewModel by viewModels()
    private val sharedUrlState = mutableStateOf<String?>(null)

    // Android 13+ needs an explicit grant before the now-playing notification can be shown.
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Denied just means no shade controls; playback is unaffected. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        handleIncomingIntent(intent)
        requestNotificationPermissionIfNeeded()
        setContent {
            // GostMusicRoot applies the user's themed MaterialTheme itself;
            // avoid nesting a second default MaterialTheme around it.
            //
            // The glass surfaces sample this layer, and a layer records only what
            // is drawn into it. The window's background is laid down first so
            // the recording is opaque like the screen rather than transparent —
            // otherwise the glass had nothing to blur and you saw straight
            // through it to the sharp page underneath.
            //
            // The colour is read from the same rule the theme uses rather than
            // from `MaterialTheme.colorScheme.background`: the theme is
            // installed further down, inside GostMusicRoot, so at this point
            // the material scheme is still Material's own default and would
            // paint a purple-grey canvas under a black app.
            val darkTheme = isSystemInDarkTheme()
            val windowBackground = if (darkTheme) GhostBlack else Color.White
            val paintBackdrop: ContentDrawScope.() -> Unit = remember(windowBackground) {
                {
                    drawRect(windowBackground)
                    drawContent()
                }
            }
            val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)
            CompositionLocalProvider(LocalAppBackdrop provides appBackdrop) {
                GostMusicRoot(
                    viewModel = viewModel,
                    incomingSharedUrl = sharedUrlState.value,
                    onConsumedSharedUrl = { sharedUrlState.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent?.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(4096)
            if (!text.isNullOrBlank()) {
                sharedUrlState.value = text
            }
        }
    }
}
