package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.NavTab
import com.example.ui.theme.AshRose
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BloodGlow
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OxidizedRust
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-FPS Liquid Glass surface inspired by BitChord / Apple Music.
 * Uses layered translucent fills, diagonal specular highlight sheen, and
 * hairline glass refraction borders — zero expensive per-frame CPU blurs.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color = Color(0xCC160F11),
    accentGlow: Color = BloodCrimson,
    secondaryGlow: Color = OxidizedRust,
    borderWidth: Dp = 0.85.dp,
    elevation: Dp = 14.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val sheenBrush = remember(tintColor, accentGlow) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.13f),
                tintColor.copy(alpha = 0.08f),
                Color.Transparent,
                accentGlow.copy(alpha = 0.07f),
            )
        )
    }
    val rimBrush = remember(accentGlow, secondaryGlow) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.09f),
                accentGlow.copy(alpha = 0.28f),
                secondaryGlow.copy(alpha = 0.22f),
            )
        )
    }
    val topSpecular = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.12f),
                Color.Transparent,
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.72f),
                spotColor = accentGlow.copy(alpha = 0.35f),
            )
            .clip(shape)
            .background(tintColor)
            .background(sheenBrush)
            .border(width = borderWidth, brush = rimBrush, shape = shape)
            .drawBehind {
                // Razor-thin specular refraction line along the upper glass lip
                drawRect(
                    brush = topSpecular,
                    topLeft = Offset(size.width * 0.10f, 0f),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.80f, 1.3.dp.toPx()),
                )
            },
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Ambient liquid-glass background orbs rendered strictly in the Canvas draw phase
 * for silky 60/120 FPS motion with zero recomposition cost.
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
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orb_phase",
        )
    } else null

    val baseBrush = remember(primaryColor) {
        Brush.verticalGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.18f),
                ObsidianVoid,
                ObsidianVoid,
                Color(0xFF0E0809),
            )
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush),
    ) {
        val p = phase?.value ?: 0.7f
        val w = size.width
        val h = size.height

        val orb1Center = Offset(
            x = w * (0.18f + 0.14f * sin(p)),
            y = h * (0.14f + 0.06f * cos(p)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.30f), primaryColor.copy(alpha = 0.08f), Color.Transparent),
                center = orb1Center,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = orb1Center,
        )

        val orb2Center = Offset(
            x = w * (0.84f + 0.10f * cos(p * 0.9f)),
            y = h * (0.76f + 0.07f * sin(p * 1.1f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.24f), secondaryColor.copy(alpha = 0.06f), Color.Transparent),
                center = orb2Center,
                radius = w * 0.68f,
            ),
            radius = w * 0.68f,
            center = orb2Center,
        )

        val orb3Center = Offset(
            x = w * (0.50f + 0.20f * cos(p * 0.6f + 1.2f)),
            y = h * (0.45f + 0.10f * sin(p * 0.7f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.10f), Color.Transparent),
                center = orb3Center,
                radius = w * 0.56f,
            ),
            radius = w * 0.56f,
            center = orb3Center,
        )
    }
}

/**
 * Floating BitChord / Apple Music-style Liquid Glass capsule bottom navigation dock.
 * Features a spring-animated sliding glass lens behind the active destination.
 */
@Composable
fun LiquidGlassBottomDock(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    accentPrimary: Color = BloodCrimson,
    accentGlow: Color = BloodGlow,
    modifier: Modifier = Modifier,
) {
    val tabs = remember { NavTab.entries }
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)
    val dockShape = remember { RoundedCornerShape(32.dp) }
    val lensShape = remember { RoundedCornerShape(26.dp) }
    val lensBrush = remember(accentPrimary) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                accentPrimary.copy(alpha = 0.26f),
                accentPrimary.copy(alpha = 0.14f),
            )
        )
    }
    val lensBorder = remember(accentGlow) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f),
                accentGlow.copy(alpha = 0.32f),
            )
        )
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .height(64.dp),
        shape = dockShape,
        tintColor = Color(0xC9140D0F),
        accentGlow = accentPrimary,
        secondaryGlow = OxidizedRust,
        elevation = 18.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
        ) {
            val slotWidth = maxWidth / tabs.size.toFloat()
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "liquid_nav_lens",
            )

            // Fluid sliding glass lens indicator
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(lensShape)
                    .background(lensBrush)
                    .border(0.75.dp, lensBorder, lensShape),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val selected = tab == activeTab
                    val (label, icon) = when (tab) {
                        NavTab.HOME -> stringResource(R.string.nav_home) to if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                        NavTab.SEARCH -> stringResource(R.string.nav_search) to if (selected) Icons.Rounded.Search else Icons.Outlined.Search
                        NavTab.LIBRARY -> stringResource(R.string.nav_library) to if (selected) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
                        NavTab.PROFILE -> stringResource(R.string.nav_profile) to if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                    }
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) BoneWhite else AshRose.copy(alpha = 0.85f),
                        animationSpec = tween(180),
                        label = "nav_tint_${tab.route}",
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (selected) accentGlow else AshRose.copy(alpha = 0.78f),
                        animationSpec = tween(180),
                        label = "nav_label_${tab.route}",
                    )
                    val interactionSource = remember(tab) { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(lensShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = accentGlow.copy(alpha = 0.3f)),
                                role = Role.Tab,
                                onClick = { onSelectTab(tab) },
                            )
                            .testTag("nav_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = labelTint,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Circular frosted Liquid Glass icon chip enforcing a full 48.dp touch target.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    chipSize: Dp = 40.dp,
    accentGlow: Color = BloodCrimson,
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
            tintColor = Color(0x9E1C1315),
            accentGlow = accentGlow,
            secondaryGlow = OxidizedRust,
            borderWidth = 0.75.dp,
            elevation = 6.dp,
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
