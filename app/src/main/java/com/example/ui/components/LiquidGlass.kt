/*
 * The glass rendering itself is Kyant0/backdrop (Apache-2.0), vendored at
 * [com.example.ui.components.backdrop] — see that package for the upstream
 * attribution. This file is the integration glue, carried over from BitChord
 * so the app's glass behaves the same way: the same vibrancy, the same blur
 * radius, the same lens refraction, the same hairline rim.
 */
package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AccentRed
import kotlin.math.cos
import kotlin.math.sin
import com.example.ui.components.backdrop.Backdrop
import com.example.ui.components.backdrop.backdrops.LayerBackdrop
import com.example.ui.components.backdrop.drawBackdrop
import com.example.ui.components.backdrop.effects.blur
import com.example.ui.components.backdrop.effects.colorControls
import com.example.ui.components.backdrop.effects.lens
import com.example.ui.components.backdrop.highlight.Highlight
import com.example.ui.components.backdrop.highlight.HighlightElement
import com.example.ui.components.backdrop.internal.ShapeProvider
import com.example.ui.components.backdrop.shadow.Shadow

/**
 * Where a [liquidGlass] surface composed under it also records the glass it
 * draws — the sampled, blurred and tinted backdrop, without its rim or shadow —
 * so a lens above it can refract that surface rather than the page behind it.
 */
internal val LocalGlassExport = compositionLocalOf<LayerBackdrop?> { null }

/**
 * The backdrop content (the app UI) that a liquid glass surface samples from.
 *
 * Typed as a [LayerBackdrop] rather than the [Backdrop] interface: the app's
 * backdrop is always a layer — the page is recorded into a graphics layer so
 * the glass can read it back — and the modifier that records into it needs
 * the concrete type to do so.
 */
val LocalAppBackdrop = staticCompositionLocalOf<LayerBackdrop> { error("No AppBackdrop provided") }

/**
 * The backdrop blur pipeline requires [android.graphics.RenderEffect] on a
 * [android.graphics.RenderNode], available from Android 12 (API 31).
 */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

/** Apple-matched defaults, fixed rather than user sliders. */
private const val VIBRANCY = 1f
private const val BLUR_RADIUS_DP = 8f
private const val LENS_HEIGHT = 0.5f
private const val LENS_AMOUNT = 0.5f
private const val LENS_MAX_DP = 48f
private const val SURFACE_OPACITY = 0.4f

/**
 * Resolution fraction the glass surface records and processes its backdrop at.
 *
 * A third, which is what this blur radius comes to. It is nine times fewer
 * pixels than full resolution through the colour matrix, the blur and the lens
 * shader, on as many as six surfaces at once in the middle of a fold, and the
 * blur is what hides the upscale.
 */
private const val GLASS_RESOLUTION_SCALE = 0.33f

/**
 * The hairline along a bar's edge, and what stands in for the glass rim
 * wherever the glass itself is not drawn.
 */
internal val GLASS_EDGE_WIDTH = 0.5.dp
internal val GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.10f)

/**
 * Icon and label colour for content sitting on a glass surface.
 *
 * Glass shows whatever is behind it rather than the theme's surface colour, so
 * the usual onSurface greys have nothing dependable to sit against. Pure black
 * or white off the theme's luminance is the only tint that holds against
 * arbitrary artwork.
 */
@Composable
fun glassContentColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

/**
 * Selected-tab indicator colour for a glass surface: white in both themes.
 *
 * In light theme that is the inverse of [glassContentColor], a bright lift
 * behind a dark glyph. In dark theme it is a faint white lift over the bar's
 * dark glass rather than a black scrim pressed into it — the selected tab is
 * raised out of the bar, as on iOS, not sunk.
 */
@Composable
fun glassIndicatorColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.White.copy(alpha = 0.5f)
    } else {
        Color.White.copy(alpha = DARK_INDICATOR_OPACITY)
    }

/** The selected tab's pill in dark theme, a step whiter than the bar. */
private const val DARK_INDICATOR_OPACITY = 0.14f

/**
 * A lightweight visual match for liquid glass over a stable background.
 *
 * This keeps the same translucent tint, directional highlight and hairline as
 * [liquidGlass], but intentionally performs no backdrop capture, blur, lens
 * refraction or shadow rendering.
 */
@Composable
fun Modifier.lightweightLiquidGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val glassTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val shapeProvider = ShapeProvider { shape }

    return clip(shape)
        .background(
            color = glassTint.copy(alpha = SURFACE_OPACITY),
            shape = shape,
        )
        .then(
            HighlightElement(
                shapeProvider = shapeProvider,
                highlight = { Highlight.Default },
            ),
        )
        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
}

/**
 * Just the rim of liquid glass — the directional [Highlight] that catches the
 * light along a glass edge — for a control that keeps its own fill.
 *
 * Over a flat, stable page the blur and lens of [liquidGlass] would sample a
 * single colour and change nothing a reader could see; the rim is the part
 * that reads as glass.
 */
@Composable
fun Modifier.liquidGlassRim(shape: CornerBasedShape): Modifier {
    val shapeProvider = remember(shape) { ShapeProvider { shape } }
    return then(
        HighlightElement(
            shapeProvider = shapeProvider,
            highlight = { Highlight.Default },
        ),
    )
}

/**
 * Renders this composable as a liquid glass surface sampling [LocalAppBackdrop]:
 * vibrancy, blur and lens refraction, then a theme-adaptive surface tint (light
 * glass on light theme, dark on dark). Returns the receiver unchanged on devices
 * without RenderEffect support.
 *
 * [shape] is restricted to [CornerBasedShape] because the backdrop's lens effect
 * throws for any other shape type.
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    /** Drawn over the glass in place of the theme's default tint, when set. */
    surfaceTint: Color? = null,
): Modifier {
    if (!isGlassSupported()) return this
    val backdrop = LocalAppBackdrop.current
    val exportedBackdrop = LocalGlassExport.current
    val density = LocalDensity.current
    val resolutionScale = GLASS_RESOLUTION_SCALE
    val blurPx = with(density) { BLUR_RADIUS_DP.dp.toPx() } * resolutionScale
    val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val themeTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val surfaceTintColor = surfaceTint ?: themeTint.copy(alpha = SURFACE_OPACITY)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1f + 0.5f * VIBRANCY)
            blur(blurPx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    chromaticAberration = true,
                )
            }
        },
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        onDrawSurface = {
            drawRect(color = surfaceTintColor, size = size)
        },
        exportedBackdrop = exportedBackdrop,
        backdropScale = resolutionScale,
    )
}

/**
 * Provides the backdrop every glass surface in this subtree samples.
 *
 * The content is recorded into a graphics layer, which the glass modifiers
 * then read back, blur and refract.
 */
@Composable
fun ProvideAppBackdrop(
    backdrop: LayerBackdrop,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        content()
    }
}

/**
 * A glass surface: the sampled, blurred and refracted backdrop behind a
 * translucent tint, with the hairline rim along its edge.
 *
 * On a device without `RenderEffect` support the surface falls back to the
 * same translucent fill and rim without the blur, so it still reads as glass.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = ContinuousCornerShape(28),
    tintColor: Color = Color(0xE6121214),
    accentGlow: Color = AccentRed,
    secondaryGlow: Color = AccentRed,
    borderWidth: Dp = 0.5.dp,
    elevation: Dp = 14.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val supportsGlass = isGlassSupported()
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (supportsGlass) {
                    Modifier.liquidGlass(shape = shape, surfaceTint = tintColor)
                } else {
                    Modifier.background(tintColor, shape)
                },
            )
            .border(borderWidth, GLASS_EDGE_COLOR, shape),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Ambient glass background orbs with cached GPU-composited motion.
 *
 * The radial gradient shaders are built once via [drawWithCache] and rasterized
 * into a single layer; only a tiny `graphicsLayer` translation is updated per
 * frame (read in the draw phase so there is zero recomposition). This avoids
 * re-shading multiple full-screen radial gradients at 60/120 Hz, the biggest
 * GPU fill-rate cost in the old implementation.
 */
@Composable
fun LiquidAmbientBackdrop(
    primaryColor: Color,
    secondaryColor: Color,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "liquid_orbs")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.28318f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orb_phase",
        )
    } else null

    val baseBrush = remember(primaryColor) {
        Brush.verticalGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.18f),
                Color.Black,
                Color.Black,
                Color(0xFF07070A),
            )
        )
    }

    Box(modifier = modifier.fillMaxSize().background(baseBrush)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    // Read the animation state inside the layer block: the orbs
                    // move by transform only, so per-frame changes never
                    // recompose or re-layout.
                    val p = phase?.value ?: 0.7f
                    translationX = 14f * sin(p)
                    translationY = 10f * cos(p * 0.8f)
                }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val orb1Center = Offset(w * 0.18f, h * 0.14f)
                    val orb1Radius = w * 0.60f
                    val orb2Center = Offset(w * 0.84f, h * 0.76f)
                    val orb2Radius = w * 0.58f
                    val orb3Center = Offset(w * 0.50f, h * 0.45f)
                    val orb3Radius = w * 0.48f

                    val orb1Brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.30f), primaryColor.copy(alpha = 0.08f), Color.Transparent),
                        center = orb1Center,
                        radius = orb1Radius,
                    )
                    val orb2Brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.24f), secondaryColor.copy(alpha = 0.06f), Color.Transparent),
                        center = orb2Center,
                        radius = orb2Radius,
                    )
                    val orb3Brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.10f), Color.Transparent),
                        center = orb3Center,
                        radius = orb3Radius,
                    )
                    onDrawBehind {
                        drawCircle(brush = orb1Brush, radius = orb1Radius, center = orb1Center)
                        drawCircle(brush = orb2Brush, radius = orb2Radius, center = orb2Center)
                        drawCircle(brush = orb3Brush, radius = orb3Radius, center = orb3Center)
                    }
                },
        )
    }
}

/**
 * Circular frosted glass icon chip enforcing a full 48.dp touch target.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    chipSize: Dp = 40.dp,
    accentGlow: Color = AccentRed,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier.size(chipSize),
            shape = CircleShape,
            tintColor = Color(0x9E121214),
            accentGlow = accentGlow,
            secondaryGlow = accentGlow,
            borderWidth = 0.5.dp,
            elevation = 6.dp,
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
