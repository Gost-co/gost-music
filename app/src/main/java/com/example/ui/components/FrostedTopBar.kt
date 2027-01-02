package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppSettings
import kotlin.math.roundToInt

/*
 * The frosted top bar, ported from BitChord's FrostedTopBar.kt.
 *
 * Upstream's version sits over a haze backdrop and leans on that library's
 * blur and material helpers. This app has its own backdrop — the vendored
 * Kyant0 library, sampled through LocalAppBackdrop — so the surfaces here are
 * drawn with Modifier.liquidGlass and the same hairline the floating tab bar
 * uses. What carries over is the shape of the thing: a row of floating glass
 * controls, no full-width pane behind them, and the actions gathered into a
 * single pill so they read as one object rather than several.
 */

/**
 * The bar's own height, above whatever inset it is sitting under.
 *
 * The single source of truth for it: the bar lays itself out to this, and
 * everything that has to clear the bar measures from here rather than from a
 * copy of the number.
 */
val TopBarContentHeight = 52.dp

/**
 * The breathing room between the bar's bottom edge and the first thing under
 * it, so content rests below the glass instead of against it.
 */
val TopBarContentGap = 12.dp

/**
 * The floating top controls' height — the leading circle and the actions pill
 * alike — and each action's slot in the pill: Apple's 44pt.
 */
internal val TOP_CONTROL_SIZE = 44.dp

/**
 * Between two actions in the pill, and from each end to the action there.
 *
 * Measured off Apple Music's share-and-more pill: 101pt wide, its glyphs
 * centred 23.4pt in from the ends and 54pt apart.
 */
internal val ACTION_GAP = 10.dp

/**
 * How far the pill's edge sits inside its own outline.
 *
 * At exactly one icon target the pill stays circular; above that it gains
 * Apple's inset while retaining fully round ends.
 */
internal val ACTION_EDGE_INSET = 1.5.dp

/**
 * The page's gutter: the distance from the screen's edge to the bar's own
 * floating controls. The bottom bar keeps Apple's wider one; the top bar is
 * closer in.
 */
internal val BAR_GUTTER = 8.dp

/**
 * A floating glass surface: the sampled, blurred and refracted backdrop under
 * a translucent tint, with the hairline rim along its edge.
 *
 * The same treatment the floating tab bar's pill gets, at the top bar's own
 * sizes.
 */
@Composable
internal fun Modifier.floatingGlassSurface(
    shape: androidx.compose.foundation.shape.CornerBasedShape,
    tintColor: Color = Color(0xB3121214),
): Modifier {
    val container = MaterialTheme.colorScheme.surface
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val useGlass = isGlassSupported()

    return this
        .clip(shape)
        .then(
            when {
                useGlass -> Modifier.liquidGlass(shape = shape, surfaceTint = tintColor)
                reduceDynamicBlur -> Modifier.background(container, shape)
                else -> Modifier.background(tintColor, shape)
            },
        )
        // Keep the same explicit hairline as the floating tab bar. Liquid glass
        // also has its refractive highlight, but the bar retains this edge so
        // these surfaces do as well.
        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
}

/**
 * One shared glass pill for every action at the right of the bar.
 *
 * The actions are gathered into a single floating surface rather than each
 * carrying its own, so they read as one object the way Apple Music's
 * share-and-more pill does. The pill grows as an action joins it.
 */
@Composable
internal fun FloatingActionsPill(
    modifier: Modifier = Modifier,
    actions: List<ImageVector>,
    contentDescription: String,
    onAction: (Int) -> Unit,
) {
    val shape = CircleShape
    Row(
        modifier = modifier
            .floatingGlassSurface(shape)
            // Keep the trailing edge fixed while a new action opens room to
            // its left, so the surface grows instead of jumping to its new
            // width in a single frame.
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            // One profile target with no inset is a true circle, the back
            // button's size. Once another action exists, Apple's inset opens
            // at both ends. This is layout padding inside the surface, not an
            // outer margin, so BAR_GUTTER is unchanged.
            .artworkActionEdgePadding()
            .padding(horizontal = ACTION_EDGE_INSET),
        horizontalArrangement = Arrangement.spacedBy(ACTION_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, icon ->
            Box(
                modifier = Modifier
                    .size(TOP_CONTROL_SIZE)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onAction(index) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = glassContentColor(),
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

/**
 * Edge padding that collapses only for the single-action state.
 *
 * Invisible/animating action slots can measure between zero and a full
 * target, so the natural content width—not the number of emitted composables—
 * is the reliable source of truth. At exactly one icon target the pill stays
 * circular; above that it gains Apple's inset while retaining fully round
 * ends.
 */
private fun Modifier.artworkActionEdgePadding(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val oneActionWidth = TOP_CONTROL_SIZE.roundToPx()
    val extraActionFraction = ((placeable.width - oneActionWidth).toFloat() / oneActionWidth)
        .coerceIn(0f, 1f)
    val edgePadding = (ACTION_EDGE_INSET.roundToPx() * extraActionFraction).roundToInt()
    val width = (placeable.width + edgePadding * 2).coerceIn(constraints.minWidth, constraints.maxWidth)

    layout(width, placeable.height) {
        placeable.placeRelative(edgePadding, 0)
    }
}

/**
 * The frosted top bar: floating glass controls over the page, with no
 * full-width pane behind them.
 *
 * Upstream's bar hosts a back affordance, an accessory slot and a trailing
 * action pill. This one keeps the shape of that — a leading circle, an
 * optional accessory, and the actions gathered into a single pill — over the
 * Ghost Music wordmark.
 */
@Composable
fun FrostedTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingContentDescription: String? = null,
    onLeadingClick: (() -> Unit)? = null,
    accessory: (@Composable () -> Unit)? = null,
    actions: List<ImageVector> = emptyList(),
    actionsContentDescription: String = "Actions",
    onAction: (Int) -> Unit = {},
) {
    val dividerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        animationSpec = tween(220),
        label = "topBarDivider",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TopBarContentHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BAR_GUTTER),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null && onLeadingClick != null) {
                Box(
                    modifier = Modifier
                        .size(TOP_CONTROL_SIZE)
                        .floatingGlassSurface(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onLeadingClick() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = leadingContentDescription,
                        tint = glassContentColor(),
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(ACTION_GAP))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (accessory != null) {
                Spacer(Modifier.width(ACTION_GAP))
                accessory()
            }

            if (actions.isNotEmpty()) {
                Spacer(Modifier.width(ACTION_GAP))
                FloatingActionsPill(
                    actions = actions,
                    contentDescription = actionsContentDescription,
                    onAction = onAction,
                )
            }
        }
    }
}
