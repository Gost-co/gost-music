package com.example.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemePreset

/**
 * Ghost Music palette.
 *
 * The colour system is BitChord's, carried over unchanged so the app wears the
 * same skin: pure black and white, Apple's greys for secondary text, and the
 * iOS system fills. The one accent that survives is BitChord's own red
 * ([AccentRed]), kept for the spots that want that exact hue regardless of
 * theme — the Replay rank badge, the Android Auto highlight.
 *
 * The old "Blood & Rust" palette (obsidian canvas, crimson and oxidised rust)
 * is gone: it was the Gost Music emblem's palette, and the point of this port
 * is that the app now looks like the thing it was modelled on.
 *
 * The accent ramp is still swappable from Settings, so it lives in
 * [GhostPalette] rather than as constants: the ramp is read on nearly every
 * surface in the app, and a preset that only recoloured the Material scheme
 * would leave the rest of it in the old hue.
 */

/**
 * Apple Music's signature red. Kept for the spots that want that specific red
 * regardless of theme
 */
val AccentRed = Color(0xFFFA2D48)

// --- Dark theme: black canvas, near-black surfaces, iOS system greys. ---

val GhostBlack = Color(0xFF000000)
val GhostSurface = Color(0xFF0D0D0F)
val GhostSurfaceVariant = Color(0xFF1C1C1E)
val GhostContainerHigh = Color(0xFF2C2C2E)
val GhostContainerHighest = Color(0xFF3A3A3C)
val GhostGlassSurface = Color(0xE6121214)

// --- Light theme: white canvas, iOS grouped-background greys. ---

val GhostLightSurface = Color(0xFFF7F7F9)
val GhostLightSurfaceVariant = Color(0xFFF2F2F7)

// --- Text and borders. ---

val GhostText = Color(0xFFFFFFFF)
val GhostTextMuted = Color(0xFF8E8E93)
val GhostTextFaint = Color(0xFF6E6E73)
val GhostHairline = Color(0xFF2C2C2E)
val GhostBorder = Color(0xFF1C1C1E)

// --- Status. ---

val GhostDanger = Color(0xFFFF5266)
val GhostSuccess = Color(0xFF30D158)

// --- Glass. ---

/** The glass tint painted over a sampled backdrop, per theme. */
val GlassTintDark = Color(0xFF121212)
val GlassTintLight = Color(0xFFFAFAFA)

/** The hairline along a glass surface's edge. */
val GlassEdgeColor = Color.White.copy(alpha = 0.10f)

/**
 * The accent ramp, as a set of colours that can be swapped at runtime.
 *
 * Every accent in the app reads through here rather than off a constant, so
 * choosing a different preset in Settings recolours the whole app and not just
 * the Material components. The values are snapshot state, so a change
 * recomposes the surfaces that read them.
 */
object GhostPalette {
    /** The accent the app's own surfaces tint toward. */
    var accent by mutableStateOf(AccentRed)

    /** The brightened edge of an accent fill — what text on it reads against. */
    var accentGlow by mutableStateOf(Color(0xFFFF5C73))

    /** The shadowed side of an accent fill. */
    var accentDeep by mutableStateOf(Color(0xFF8E0E24))

    /** The accent at low opacity, for filled chips and rails behind content. */
    var accentContainer by mutableStateOf(Color(0xFF3E0A14))

    /** Text drawn on top of [accent]. */
    var onAccent by mutableStateOf(Color(0xFFFFFFFF))

    /** The secondary accent — the same hue a step cooler, for pairing. */
    var accentAlt by mutableStateOf(Color(0xFFFA2D48))

    /** The secondary accent's brightened edge. */
    var accentAltGlow by mutableStateOf(Color(0xFFFF6B7F))

    /** The secondary accent's shadowed side. */
    var accentAltDeep by mutableStateOf(Color(0xFF7A1119))

    /** The secondary accent at low opacity. */
    var accentAltContainer by mutableStateOf(Color(0xFF38100F))

    /** Text drawn on top of [accentAlt]. */
    var onAccentAlt by mutableStateOf(Color(0xFFFFF1EB))

    /** The tertiary accent — the amber used for ratings and warnings. */
    var tertiary by mutableStateOf(Color(0xFFD99559))

    /** The tertiary accent at low opacity. */
    var tertiaryContainer by mutableStateOf(Color(0xFF332110))

    /**
     * Applies a preset's ramp.
     *
     * The ramps are written out per preset rather than derived from the
     * preset's three headline colours, so that Ghost Red is BitChord's own
     * red to the digit — it is what the app ships looking like, and it should
     * not be a computed approximation of itself.
     */
    fun apply(preset: ThemePreset) {
        when (preset) {
            ThemePreset.GHOST_RED -> {
                accent = Color(0xFFFA2D48)
                accentGlow = Color(0xFFFF5C73)
                accentDeep = Color(0xFF8E0E24)
                accentContainer = Color(0xFF3E0A14)
                onAccent = Color(0xFFFFFFFF)

                accentAlt = Color(0xFFFA2D48)
                accentAltGlow = Color(0xFFFF6B7F)
                accentAltDeep = Color(0xFF7A1119)
                accentAltContainer = Color(0xFF38100F)
                onAccentAlt = Color(0xFFFFF1EB)
            }

            ThemePreset.BLOOD_RUST -> {
                accent = Color(0xFFE5193B)
                accentGlow = Color(0xFFFF4D67)
                accentDeep = Color(0xFF8E0E24)
                accentContainer = Color(0xFF3E0A14)
                onAccent = Color(0xFFFFFFFF)

                accentAlt = Color(0xFFC85A32)
                accentAltGlow = Color(0xFFE57449)
                accentAltDeep = Color(0xFF7A3117)
                accentAltContainer = Color(0xFF381A10)
                onAccentAlt = Color(0xFFFFF1EB)
            }

            ThemePreset.CRIMSON_NOIR -> {
                accent = Color(0xFFD91E36)
                accentGlow = Color(0xFFFF5C73)
                accentDeep = Color(0xFF7C1424)
                accentContainer = Color(0xFF3A0A14)
                onAccent = Color(0xFFFFFFFF)

                accentAlt = Color(0xFF8C2D42)
                accentAltGlow = Color(0xFFC05671)
                accentAltDeep = Color(0xFF4E1624)
                accentAltContainer = Color(0xFF2A1018)
                onAccentAlt = Color(0xFFFFF1EB)
            }

            ThemePreset.OXIDIZED_COPPER -> {
                accent = Color(0xFFD45D2A)
                accentGlow = Color(0xFFFF8F66)
                accentDeep = Color(0xFF7C3312)
                accentContainer = Color(0xFF3A1A0E)
                onAccent = Color(0xFFFFFFFF)

                accentAlt = Color(0xFF9E6B43)
                accentAltGlow = Color(0xFFC79A6E)
                accentAltDeep = Color(0xFF563921)
                accentAltContainer = Color(0xFF2A1D10)
                onAccentAlt = Color(0xFFFFF1EB)
            }

            ThemePreset.OBSIDIAN_GHOST -> {
                accent = Color(0xFFE03A52)
                accentGlow = Color(0xFFFF7A8C)
                accentDeep = Color(0xFF7E1B28)
                accentContainer = Color(0xFF3A0D13)
                onAccent = Color(0xFFFFFFFF)

                accentAlt = Color(0xFF9B8793)
                accentAltGlow = Color(0xFFC3B3BC)
                accentAltDeep = Color(0xFF534750)
                accentAltContainer = Color(0xFF271F24)
                onAccentAlt = Color(0xFFFFF1EB)
            }
        }

        tertiary = Color(0xFFD99559)
        tertiaryContainer = Color(0xFF332110)
    }
}

/** The accent the app's own surfaces tint toward; BitChord's red. */
val GhostAccent: Color get() = GhostPalette.accent
val GhostAccentGlow: Color get() = GhostPalette.accentGlow
val GhostAccentDeep: Color get() = GhostPalette.accentDeep
val GhostAccentContainer: Color get() = GhostPalette.accentContainer
val OnGhostAccent: Color get() = GhostPalette.onAccent

/** The secondary accent — the same red, a step cooler, for pairing. */
val GhostAccentAlt: Color get() = GhostPalette.accentAlt
val GhostAccentAltGlow: Color get() = GhostPalette.accentAltGlow
val GhostAccentAltDeep: Color get() = GhostPalette.accentAltDeep
val GhostAccentAltContainer: Color get() = GhostPalette.accentAltContainer
val OnGhostAccentAlt: Color get() = GhostPalette.onAccentAlt

/** The tertiary accent — the amber used for ratings and warnings. */
val GhostTertiary: Color get() = GhostPalette.tertiary
val GhostTertiaryContainer: Color get() = GhostPalette.tertiaryContainer
