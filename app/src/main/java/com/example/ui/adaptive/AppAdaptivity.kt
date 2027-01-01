package com.example.ui.adaptive

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Window size classes used across the app so one binary feels native everywhere:
 * phones in portrait/landscape, foldables and split-screen, tablets, ChromeOS/desktop
 * freeform windows, and Android desktop modes.
 *
 * Breakpoints follow the Material 3 window size classes:
 *  - COMPACT  : < 600 dp   (phones, small split-screen panes)
 *  - MEDIUM   : 600-899 dp (large phones, foldables, small tablets, resized desktop windows)
 *  - EXPANDED : 900-1279 dp (tablets landscape, desktop)
 *  - LARGE    : >= 1280 dp (full desktop / ChromeOS monitors)
 */
enum class AppWindowClass(val minWidth: Dp) {
    COMPACT(0.dp),
    MEDIUM(600.dp),
    EXPANDED(900.dp),
    LARGE(1280.dp),
    ;

    val isCompact: Boolean get() = this == COMPACT
    val isAtLeastMedium: Boolean get() = this >= MEDIUM
    val isAtLeastExpanded: Boolean get() = this >= EXPANDED

    /**
     * Widest comfortable column for long lists of text. Beyond this the content is
     * centred instead of stretched, which keeps line lengths readable on desktop.
     */
    val contentMaxWidth: Dp
        get() = when (this) {
            COMPACT -> Dp.Infinity
            MEDIUM -> 880.dp
            EXPANDED -> 1080.dp
            LARGE -> 1320.dp
        }

    /** Cap for the full-screen player panel on wide windows. */
    val playerMaxWidth: Dp
        get() = when (this) {
            COMPACT -> Dp.Infinity
            MEDIUM -> 760.dp
            EXPANDED -> 880.dp
            LARGE -> 980.dp
        }

    /** Columns for album / artist collections; single column stays a classic list. */
    val collectionColumns: Int
        get() = when (this) {
            COMPACT -> 1
            MEDIUM -> 2
            EXPANDED -> 3
            LARGE -> 4
        }

    /** Horizontal gutter for card collections, wider on bigger canvases. */
    val collectionGutter: Dp
        get() = when (this) {
            COMPACT -> 12.dp
            MEDIUM -> 14.dp
            EXPANDED -> 16.dp
            LARGE -> 20.dp
        }

    companion object {
        fun fromWidth(width: Dp): AppWindowClass = when {
            width >= LARGE.minWidth -> LARGE
            width >= EXPANDED.minWidth -> EXPANDED
            width >= MEDIUM.minWidth -> MEDIUM
            else -> COMPACT
        }
    }
}

/**
 * Device capability profile. Every device gets the same features, but the expensive
 * *decoration* (continuously animating full-screen orbs, large bitmap caches) is
 * scaled down on low-RAM phones and when the system asks for reduced motion.
 */
@Immutable
data class PerformanceProfile(
    val lowRamDevice: Boolean = false,
    val systemAnimationsEnabled: Boolean = true,
    /** Continuous full-screen ambient motion; skipped on low-RAM hardware or reduced motion. */
    val ambientMotionEnabled: Boolean = true,
    val artworkCrossfade: Boolean = true,
    val coilMemoryCachePercent: Double = 0.20,
    val coilDiskCacheBytes: Long = 80L * 1024L * 1024L,
) {
    companion object {
        fun detect(context: Context): PerformanceProfile {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val lowRam = activityManager?.isLowRamDevice == true
            val animationsEnabled = runCatching {
                // Respect "Remove animations" / animator duration scale 0 (accessibility + battery).
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                ) > 0f
            }.getOrDefault(true)
            return PerformanceProfile(
                lowRamDevice = lowRam,
                systemAnimationsEnabled = animationsEnabled,
                ambientMotionEnabled = animationsEnabled && !lowRam,
                artworkCrossfade = animationsEnabled && !lowRam,
                coilMemoryCachePercent = if (lowRam) 0.10 else 0.20,
                coilDiskCacheBytes = if (lowRam) 40L * 1024L * 1024L else 80L * 1024L * 1024L,
            )
        }
    }
}

/** Current window size class, provided once at the app root. */
val LocalAppWindowClass = staticCompositionLocalOf { AppWindowClass.COMPACT }

/** Device/perf capabilities, provided once at the app root. */
val LocalPerformanceProfile = staticCompositionLocalOf { PerformanceProfile() }

/**
 * Caps a content column at the comfortable reading width for the current window class.
 * Infinite on phones, so the compact layout is unchanged.
 */
fun Modifier.contentWidthLimit(windowClass: AppWindowClass): Modifier {
    val max = windowClass.contentMaxWidth
    return if (max == Dp.Infinity) this else widthIn(max = max)
}
