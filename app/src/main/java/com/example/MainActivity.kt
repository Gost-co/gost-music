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
import androidx.compose.runtime.mutableStateOf
import com.example.ui.GostMusicRoot
import com.example.ui.GostViewModel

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
            GostMusicRoot(
                viewModel = viewModel,
                incomingSharedUrl = sharedUrlState.value,
                onConsumedSharedUrl = { sharedUrlState.value = null },
            )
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
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.take(4096)
            if (!text.isNullOrBlank()) {
                sharedUrlState.value = text
            }
        }
    }
}
