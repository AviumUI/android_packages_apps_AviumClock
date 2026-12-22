/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.avium.clock.R
import org.avium.clock.data.ClockTab

/**
 * Shared responsive layout metrics across AviumClock tabs and sheets.
 */
data class ClockResponsiveSpec(
    val isNarrow: Boolean,
    val isCompactHeight: Boolean,
    val isExpandedWidth: Boolean,
    val isLargeFont: Boolean,
    val horizontalPadding: Dp,
    val maxContentWidth: Dp,
)

@Composable
fun rememberClockResponsiveSpec(
    maxWidth: Dp,
    maxHeight: Dp,
): ClockResponsiveSpec {
    val fontScale = LocalDensity.current.fontScale
    val isNarrow = maxWidth < 360.dp
    val isCompactHeight = maxHeight < 580.dp
    val isExpandedWidth = maxWidth >= 600.dp
    val isLargeFont = fontScale >= 1.15f
    val horizontalPadding = when {
        isExpandedWidth -> 24.dp
        isNarrow -> 12.dp
        else -> 16.dp
    }
    return ClockResponsiveSpec(
        isNarrow = isNarrow,
        isCompactHeight = isCompactHeight,
        isExpandedWidth = isExpandedWidth,
        isLargeFont = isLargeFont,
        horizontalPadding = horizontalPadding,
        maxContentWidth = 720.dp,
    )
}

private data class NavItemSpec(
    val tab: ClockTab,
    val labelRes: Int,
    val icon: ImageVector,
    val hasActiveDot: Boolean,
)

@Composable
fun FloatingPillClockNavBar(
    selectedTab: ClockTab,
    hasRunningTimer: Boolean,
    hasRunningStopwatch: Boolean,
    onSelectTab: (ClockTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        NavItemSpec(ClockTab.ALARM, R.string.tab_alarm, Icons.Rounded.Alarm, false),
        NavItemSpec(ClockTab.CLOCK, R.string.tab_clock, Icons.Rounded.Schedule, false),
        NavItemSpec(ClockTab.TIMER, R.string.tab_timer, Icons.Rounded.HourglassTop, hasRunningTimer),
        NavItemSpec(ClockTab.STOPWATCH, R.string.tab_stopwatch, Icons.Rounded.Timer, hasRunningStopwatch),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center,
    ) {
        val isNarrow = maxWidth < 360.dp
        val isLargeFont = LocalDensity.current.fontScale >= 1.15f
        val outerHorizontalPad = if (isNarrow) 10.dp else 16.dp
        val outerVerticalPad = if (maxHeight < 520.dp) 6.dp else 10.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = outerHorizontalPad, vertical = outerVerticalPad),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isNarrow) 4.dp else 6.dp,
                            vertical = if (isNarrow) 5.dp else 6.dp,
                        ),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        ClockNavItem(
                            icon = item.icon,
                            label = stringResource(item.labelRes),
                            selected = item.tab == selectedTab,
                            hasActiveDot = item.hasActiveDot,
                            isNarrow = isNarrow,
                            isLargeFont = isLargeFont,
                            onClick = { onSelectTab(item.tab) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    hasActiveDot: Boolean,
    isNarrow: Boolean,
    isLargeFont: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val indicatorPadding by animateDpAsState(
        targetValue = when {
            selected -> 0.dp
            isNarrow -> 2.dp
            else -> 4.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "clock_nav_pill_pad",
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(220),
        label = "clock_nav_pill_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "clock_nav_pill_fg",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "clock_nav_press_scale",
    )
    val iconPopScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 460f),
        label = "clock_nav_icon_pop",
    )

    val labelSize = when {
        isNarrow && isLargeFont -> 9.5.sp
        isNarrow || isLargeFont -> 10.sp
        else -> 11.sp
    }

    Box(
        modifier = modifier
            .heightIn(min = if (isNarrow) 50.dp else 54.dp)
            .padding(horizontal = indicatorPadding.coerceAtLeast(0.dp))
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(26.dp))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 3.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier
                        .size(if (isNarrow) 20.dp else 21.dp)
                        .graphicsLayer {
                            scaleX = iconPopScale
                            scaleY = iconPopScale
                        },
                )
                if (hasActiveDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 7.dp, y = (-2).dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = labelSize,
                    lineHeight = labelSize * 1.15f,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Material 3 Expressive segmented list item corner geometry.
 * Outer ends of a section use generous 24dp corners; adjacent items inside a group
 * share tight 6dp inner corners separated by a 2dp gap.
 */
fun md3eSegmentedShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp,
): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius,
        )
        count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
            bottomEnd = outerRadius,
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

/**
 * Material 3 Expressive segmented list card with dynamic corner morphing on press,
 * subtle spring scale feedback, bounded ripple, and crisp haptic response.
 * When [onClick] is null, renders the static MD3E segmented container geometry.
 */
@Composable
fun ExpressiveSegmentedItemSurface(
    index: Int,
    count: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 6.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    hapticEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (onClick == null) {
        Surface(
            shape = md3eSegmentedShape(
                index = index,
                count = count,
                outerRadius = outerRadius,
                innerRadius = innerRadius,
            ),
            color = containerColor,
            contentColor = contentColor,
            modifier = modifier.fillMaxWidth(),
            content = content,
        )
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val haptic = LocalHapticFeedback.current

        val isTop = count <= 1 || index == 0
        val isBottom = count <= 1 || index == count - 1

        val topRadius by animateDpAsState(
            targetValue = when {
                isTop -> if (isPressed && enabled) (outerRadius - 4.dp).coerceAtLeast(12.dp) else outerRadius
                isPressed && enabled -> 14.dp
                else -> innerRadius
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 520f,
            ),
            label = "md3e_seg_top_r",
        )
        val bottomRadius by animateDpAsState(
            targetValue = when {
                isBottom -> if (isPressed && enabled) (outerRadius - 4.dp).coerceAtLeast(12.dp) else outerRadius
                isPressed && enabled -> 14.dp
                else -> innerRadius
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 520f,
            ),
            label = "md3e_seg_bot_r",
        )
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed && enabled) 0.985f else 1f,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
            label = "md3e_seg_scale",
        )

        val shape = RoundedCornerShape(
            topStart = topRadius.coerceAtLeast(0.dp),
            topEnd = topRadius.coerceAtLeast(0.dp),
            bottomStart = bottomRadius.coerceAtLeast(0.dp),
            bottomEnd = bottomRadius.coerceAtLeast(0.dp),
        )

        Surface(
            onClick = {
                if (hapticEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
            enabled = enabled,
            interactionSource = interactionSource,
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
            content = content,
        )
    }
}

/**
 * Reusable MD3E tactile surface with spring press scale and crisp haptic feedback.
 */
@Composable
fun ExpressivePressSurface(
    onClick: () -> Unit,
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    hapticType: HapticFeedbackType? = HapticFeedbackType.TextHandleMove,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "expressive_press_scale",
    )

    Surface(
        onClick = {
            if (hapticType != null) {
                haptic.performHapticFeedback(hapticType)
            }
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = color,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        content = content,
    )
}

/**
 * Expressive squircle FAB with unclipped shadow animation on show/hide,
 * dynamic corner morph on press, spring bounce, and haptic feedback.
 */
@Composable
fun ExpressiveSquircleFab(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    size: Dp = 64.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val visibilityScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
        label = "fab_vis_scale",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && visible) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 580f),
        label = "fab_press_scale",
    )
    val fabAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(160),
        label = "fab_alpha",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed && visible) 18.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "fab_corner",
    )
    val elevation by animateDpAsState(
        targetValue = when {
            !visible -> 0.dp
            isPressed -> 8.dp
            else -> 6.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 500f,
        ),
        label = "fab_elevation",
    )

    val combinedScale = visibilityScale * pressScale

    Surface(
        onClick = {
            if (visible) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = visible,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 3.dp,
        shadowElevation = elevation.coerceAtLeast(0.dp),
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
                alpha = fabAlpha
                clip = false
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (size < 60.dp) 26.dp else 30.dp),
            )
        }
    }
}

/**
 * Tactile circular day-of-week chip with spring press bounce, corner morph,
 * bounded ripple, smooth color transitions, and haptic feedback.
 */
@Composable
fun ExpressiveDayPill(
    label: String,
    selected: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val animatedBg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(180),
        label = "day_pill_bg",
    )
    val animatedFg by animateColorAsState(
        targetValue = contentColor,
        animationSpec = tween(160),
        label = "day_pill_fg",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 560f),
        label = "day_pill_scale",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) (size * 0.28f).coerceAtLeast(8.dp) else (size / 2f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 540f,
        ),
        label = "day_pill_corner",
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)))
            .background(animatedBg)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (size < 32.dp) 11.sp else 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = animatedFg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Responsive 7-day circle row that dynamically computes a 1:1 square diameter
 * inside weight(1f) slots so day pills never squish into ovals or clip on narrow screens.
 */
@Composable
fun ExpressiveDayPillRow(
    bits: List<Int>,
    maxPillSize: Dp,
    modifier: Modifier = Modifier,
    itemContent: @Composable (bit: Int, pillSize: Dp) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val count = bits.size.coerceAtLeast(1)
        val totalGaps = 4.dp * (count - 1)
        val pillSize = ((maxWidth - totalGaps) / count).coerceIn(26.dp, maxPillSize)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bits.forEach { bit ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    itemContent(bit, pillSize)
                }
            }
        }
    }
}

/**
 * Tactile MD3E choice pill for sheet options (snooze, auto-silence, repeat presets)
 * with smooth color transitions, spring press bounce, corner morph, and haptic feedback.
 */
@Composable
fun ExpressiveChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(180),
        label = "choice_pill_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(160),
        label = "choice_pill_fg",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "choice_pill_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (isPressed) 10.dp else 18.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "choice_pill_corner",
    )

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = bgColor,
        contentColor = fgColor,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
