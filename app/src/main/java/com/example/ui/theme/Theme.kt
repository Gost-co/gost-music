package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemePreset

private fun buildColorScheme(preset: ThemePreset) = darkColorScheme(
    primary = Color(preset.primaryHex),
    onPrimary = OnBlood,
    primaryContainer = Color(preset.primaryHex).copy(alpha = 0.28f),
    onPrimaryContainer = Color(preset.glowHex),
    secondary = Color(preset.secondaryHex),
    onSecondary = OnRust,
    secondaryContainer = Color(preset.secondaryHex).copy(alpha = 0.28f),
    onSecondaryContainer = RustGlow,
    tertiary = BurntAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = BurntAmber,
    background = ObsidianVoid,
    onBackground = BoneWhite,
    surface = EmberSurface,
    onSurface = BoneWhite,
    surfaceVariant = EmberSurfaceVariant,
    onSurfaceVariant = AshRose,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = EmberSurface,
    surfaceContainer = EmberSurfaceVariant,
    surfaceContainerHigh = EmberContainerHigh,
    surfaceContainerHighest = EmberContainerHighest,
    outline = RustHairline,
    outlineVariant = SubtleBorder,
    error = DangerRed,
    onError = ObsidianVoid,
)

private val GostShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GostMusicTheme(
    themePreset: ThemePreset = ThemePreset.BLOOD_RUST,
    content: @Composable () -> Unit,
) {
    val scheme = remember(themePreset) { buildColorScheme(themePreset) }
    MaterialTheme(
        colorScheme = scheme,
        typography = GostTypography,
        shapes = GostShapes,
        content = content,
    )
}

