package com.example.ui.theme

import androidx.compose.ui.graphics.Color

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
 */

/**
 * Apple Music's signature red. Kept for the spots that want that specific red
 * regardless of theme.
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

// --- Accents. ---

/** The accent the app's own surfaces tint toward; BitChord's red. */
val GhostAccent = AccentRed
val GhostAccentGlow = Color(0xFFFF5C73)
val GhostAccentDeep = Color(0xFF8E0E24)
val GhostAccentContainer = Color(0xFF3E0A14)
val OnGhostAccent = Color(0xFFFFFFFF)

/** The secondary accent — the same red, a step cooler, for pairing. */
val GhostAccentAlt = Color(0xFFFA2D48)
val GhostAccentAltGlow = Color(0xFFFF6B7F)
val GhostAccentAltDeep = Color(0xFF7A1119)
val GhostAccentAltContainer = Color(0xFF38100F)
val OnGhostAccentAlt = Color(0xFFFFF1EB)

/** The tertiary accent — the amber used for ratings and warnings. */
val GhostTertiary = Color(0xFFD99559)
val GhostTertiaryContainer = Color(0xFF332110)

// --- Status. ---

val GhostDanger = Color(0xFFFF5266)
val GhostSuccess = Color(0xFF30D158)

// --- Glass. ---

/** The glass tint painted over a sampled backdrop, per theme. */
val GlassTintDark = Color(0xFF121212)
val GlassTintLight = Color(0xFFFAFAFA)

/** The hairline along a glass surface's edge. */
val GlassEdgeColor = Color.White.copy(alpha = 0.10f)
