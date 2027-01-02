package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemePreset

/**
 * BitChord's dark scheme: a pure black canvas, near-black surfaces, and
 * Apple's system greys for anything secondary.
 *
 * The accent slots are left at the Material defaults on purpose — BitChord
 * keeps its red out of the scheme and uses it directly at the call sites that
 * want it. Ghost Music's accent ramp lives in [GhostPalette] instead.
 */
private val DarkColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0D0D0F),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFF2C2C2E),
)

/** BitChord's light scheme: a white canvas on iOS grouped-background greys. */
private val LightColors = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color(0xFFF7F7F9),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6E6E73),
    outline = Color(0xFFE5E5EA),
)

/**
 * Shapes, cut the way iOS cuts them.
 *
 * The corners here are the plain rounded rectangle of Material. The continuous
 * squircle — the curve that ramps in over a cubic either side of a shorter arc
 * — is applied per-surface by the glass components, where it matters most;
 * see [com.example.ui.components.ContinuousCornerShape].
 */
private val GhostShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * The app's theme: BitChord's palette, with Ghost Music's accent ramp applied
 * on top of it.
 *
 * The ramp is applied through [GhostPalette] rather than through the Material
 * scheme, because the accent is used directly at several hundred call sites
 * across the app — the chips, the rails, the now-playing artwork wash — and a
 * scheme change would leave all of them in the old hue.
 */
@Composable
fun GostMusicTheme(
    themePreset: ThemePreset = ThemePreset.GHOST_RED,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Applied after the composition succeeds rather than during it: the ramp is
    // snapshot state, and writing it mid-composition would be a read of a
    // value the current snapshot has not caught up with. The palette's own
    // defaults are already Ghost Red, so the first frame is correct before
    // this ever runs.
    SideEffect { GhostPalette.apply(themePreset) }

    val scheme = remember(darkTheme) { if (darkTheme) DarkColors else LightColors }
    MaterialTheme(
        colorScheme = scheme,
        typography = GhostTypography,
        shapes = GhostShapes,
        content = content,
    )
}
