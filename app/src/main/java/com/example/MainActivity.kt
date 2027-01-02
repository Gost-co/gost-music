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

    /**
     * Last link handed to the importer. Cleared once the UI reports it consumed, so re-sharing the
     * same URL still works while an un-consumed intent re-delivery (config change, process death)
     * cannot reopen the sheet behind the user.
     */
    private var consumedUrl: String? = null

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
                onConsumedSharedUrl = {
                    sharedUrlState.value = null
                    consumedUrl = null
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Make the delivered intent the activity's current one, so a later config change or
        // save/restore cycle does not re-dispatch the link that was already handled.
        setIntent(intent)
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

    /**
     * Accepts a playlist link from two paths: the share sheet (`ACTION_SEND` text/plain, which
     * carries the URL inside the message body) and tapping a supported link directly
     * (`ACTION_VIEW`, which carries it as the intent data). Both end up pre-filling the importer.
     */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val candidate = when (intent.action) {
            Intent.ACTION_SEND -> if (intent.type == "text/plain") {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.extractUrl()
            } else {
                null
            }
            Intent.ACTION_VIEW -> intent.dataString?.extractUrl()
            else -> null
        }
        if (!candidate.isNullOrBlank()) {
            // Android re-delivers the launching intent after process death, which would otherwise
            // pop the import sheet open again on every restore.
            if (candidate == consumedUrl) return
            consumedUrl = candidate
            sharedUrlState.value = candidate
        }
    }

    /**
     * Shared text is often prose wrapped around a link ("listen to this: https://…"), and the
     * VIEW data can carry a non-http scheme, so pull out the first URL-ish token and drop anything
     * past the length the importer can handle.
     */
    private fun String.extractUrl(): String? =
        Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
            .find(this)
            ?.value
            ?.trimEnd('.', ',', ')', ']')
            ?.take(4096)
            ?.takeIf { it.isNotBlank() }
}
