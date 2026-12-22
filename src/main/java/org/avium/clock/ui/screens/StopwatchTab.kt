/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avium.clock.R
import org.avium.clock.data.ClockFormatters
import org.avium.clock.data.StopwatchLap
import org.avium.clock.data.StopwatchState
import org.avium.clock.ui.components.ExpressivePressSurface
import org.avium.clock.ui.components.ExpressiveSegmentedItemSurface
import org.avium.clock.ui.components.rememberClockResponsiveSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StopwatchTab(
    stopwatch: StopwatchState,
    onToggleStartPause: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(stopwatch.running) {
        nowElapsed = SystemClock.elapsedRealtime()
        while (stopwatch.running) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(16L)
        }
    }

    val elapsedMillis = stopwatch.currentElapsedMillis(nowElapsed)
    val lastLapTotal = stopwatch.laps.firstOrNull()?.totalMillis ?: 0L
    val currentLapElapsed = (elapsedMillis - lastLapTotal).coerceAtLeast(0L)

    val fastestLapIdx = remember(stopwatch.laps) {
        if (stopwatch.laps.size >= 2) {
            stopwatch.laps.minByOrNull { it.lapDurationMillis }?.index
        } else {
            null
        }
    }
    val slowestLapIdx = remember(stopwatch.laps) {
        if (stopwatch.laps.size >= 2) {
            stopwatch.laps.maxByOrNull { it.lapDurationMillis }?.index
        } else {
            null
        }
    }

    val startPauseInteraction = remember { MutableInteractionSource() }
    val startPausePressed by startPauseInteraction.collectIsPressedAsState()

    val buttonCorner by animateDpAsState(
        targetValue = when {
            startPausePressed -> 16.dp
            stopwatch.running -> 22.dp
            else -> 34.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "swBtnCorner",
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (startPausePressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 560f),
        label = "swBtnScale",
    )
    val buttonBg by animateColorAsState(
        targetValue = if (stopwatch.running) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swBtnBg",
    )
    val buttonFg by animateColorAsState(
        targetValue = if (stopwatch.running) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "swBtnFg",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spec = rememberClockResponsiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)
        val dialSize = minOf(maxWidth * 0.62f, maxHeight * 0.38f, 240.dp).coerceAtLeast(148.dp)
        val compactSideButtons = maxWidth < 344.dp || (spec.isNarrow && spec.isLargeFont)

        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = spec.maxContentWidth)
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = spec.horizontalPadding,
                end = spec.horizontalPadding,
                top = if (spec.isCompactHeight) 8.dp else 12.dp,
                bottom = 112.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (spec.isCompactHeight) 8.dp else 14.dp,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tab_stopwatch),
                        style = if (spec.isCompactHeight) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.headlineLarge
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ExpressivePressSurface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        pressedScale = 0.90f,
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.action_settings),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }

            // Responsive Circular Canvas Stopwatch Dial
            item(key = "dial") {
                StopwatchDial(
                    elapsedMillis = elapsedMillis,
                    running = stopwatch.running,
                    currentLapNumber = if (stopwatch.laps.isNotEmpty()) stopwatch.laps.size + 1 else null,
                    currentLapElapsed = currentLapElapsed,
                    dialSize = dialSize,
                    isLargeFont = spec.isLargeFont,
                    modifier = Modifier.padding(bottom = if (spec.isCompactHeight) 10.dp else 14.dp),
                )
            }

            // Balanced 3-slot Control deck: Reset | Start/Pause | Lap (never crushes on narrow screens)
            item(key = "controls") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = if (spec.isCompactHeight) 12.dp else 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (spec.isNarrow) 8.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !stopwatch.running && elapsedMillis > 0L,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.86f,
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                            ),
                            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.86f),
                        ) {
                            ExpressivePressSurface(
                                onClick = onReset,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                pressedScale = 0.93f,
                                hapticType = HapticFeedbackType.LongPress,
                                modifier = if (compactSideButtons) Modifier.size(52.dp) else Modifier,
                            ) {
                                if (compactSideButtons) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.action_reset),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (spec.isNarrow) 14.dp else 20.dp,
                                            vertical = if (spec.isCompactHeight) 12.dp else 15.dp,
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.action_reset),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleStartPause()
                        },
                        interactionSource = startPauseInteraction,
                        shape = RoundedCornerShape(buttonCorner.coerceAtLeast(0.dp)),
                        color = buttonBg,
                        contentColor = buttonFg,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(
                                width = if (spec.isNarrow) 80.dp else 96.dp,
                                height = if (spec.isCompactHeight) 56.dp else 68.dp,
                            )
                            .graphicsLayer {
                                scaleX = buttonScale
                                scaleY = buttonScale
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (stopwatch.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (stopwatch.running) R.string.action_pause else R.string.action_start,
                                ),
                                modifier = Modifier.size(if (spec.isCompactHeight) 28.dp else 34.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = stopwatch.running,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.86f,
                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                            ),
                            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.86f),
                        ) {
                            ExpressivePressSurface(
                                onClick = onLap,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                pressedScale = 0.93f,
                                modifier = if (compactSideButtons) Modifier.size(52.dp) else Modifier,
                            ) {
                                if (compactSideButtons) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = stringResource(R.string.action_lap),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (spec.isNarrow) 14.dp else 20.dp,
                                            vertical = if (spec.isCompactHeight) 12.dp else 15.dp,
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp),
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(R.string.action_lap),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Laps header & MD3E segmented list
            if (stopwatch.laps.isNotEmpty()) {
                item(key = "laps_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.stopwatch_laps_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            ExpressivePressSurface(
                                onClick = {
                                    val cm = context.getSystemService(ClipboardManager::class.java)
                                    val text = stopwatch.laps.reversed().joinToString("\n") { lap ->
                                        val num = context.getString(R.string.stopwatch_lap_number, lap.index)
                                        val split = ClockFormatters.formatStopwatchFull(lap.lapDurationMillis)
                                        val total = ClockFormatters.formatStopwatchFull(lap.totalMillis)
                                        "$num  $split  ($total)"
                                    }
                                    cm?.setPrimaryClip(
                                        ClipData.newPlainText(
                                            context.getString(R.string.stopwatch_laps_title),
                                            text,
                                        ),
                                    )
                                    onShowMessage(context.getString(R.string.stopwatch_laps_copied))
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                pressedScale = 0.93f,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.action_copy),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(if (spec.isNarrow) 14.dp else 24.dp)) {
                            Text(
                                text = stringResource(R.string.stopwatch_lap_split),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.stopwatch_lap_total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                itemsIndexed(items = stopwatch.laps, key = { _, it -> it.index }) { index, lap ->
                    StopwatchLapCard(
                        lap = lap,
                        index = index,
                        count = stopwatch.laps.size,
                        isFastest = lap.index == fastestLapIdx,
                        isSlowest = lap.index == slowestLapIdx,
                        isNarrow = spec.isNarrow,
                        modifier = Modifier.padding(
                            bottom = if (index < stopwatch.laps.lastIndex) 2.dp else 0.dp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchDial(
    elapsedMillis: Long,
    running: Boolean,
    currentLapNumber: Int?,
    currentLapElapsed: Long,
    dialSize: Dp,
    isLargeFont: Boolean,
    modifier: Modifier = Modifier,
) {
    val dialSurface = MaterialTheme.colorScheme.surfaceContainerLow
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val tickColor = MaterialTheme.colorScheme.outlineVariant
    val sweepColor = if (running) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val dotColor = MaterialTheme.colorScheme.tertiary

    val minuteFraction = ((elapsedMillis % 60_000L).toFloat() / 60_000f).coerceIn(0f, 1f)
    val sweepAngle = minuteFraction * 360f
    val hasHours = elapsedMillis >= 3_600_000L

    val mainFontSize = when {
        dialSize < 176.dp -> if (hasHours) 22.sp else 28.sp
        dialSize < 216.dp || isLargeFont -> if (hasHours) 28.sp else 35.sp
        else -> if (hasHours) 34.sp else 44.sp
    }

    Box(
        modifier = modifier
            .padding(top = 4.dp, bottom = 4.dp)
            .size(dialSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = if (dialSize < 180.dp) 8.dp.toPx() else 10.dp.toPx()
            val inset = strokePx / 2f + 6.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f) - inset

            // Soft dial fill
            drawCircle(
                color = dialSurface,
                radius = radius - 6.dp.toPx(),
                center = center,
            )

            // 60 subtle tick marks inside track
            for (i in 0 until 60) {
                val angleRad = ((i * 6.0) - 90.0) * PI / 180.0
                val isMajor = i % 5 == 0
                val outerR = radius - 10.dp.toPx()
                val innerR = if (isMajor) outerR - 7.dp.toPx() else outerR - 3.5.dp.toPx()
                drawLine(
                    color = if (isMajor) tickColor else tickColor.copy(alpha = 0.45f),
                    start = Offset(
                        center.x + (cos(angleRad) * innerR).toFloat(),
                        center.y + (sin(angleRad) * innerR).toFloat(),
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * outerR).toFloat(),
                        center.y + (sin(angleRad) * outerR).toFloat(),
                    ),
                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Outer circular track
            val arcSize = Size(radius * 2f, radius * 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Sweeping active arc
            if (elapsedMillis > 0L) {
                drawArc(
                    color = sweepColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle.coerceAtLeast(2f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // Lead indicator dot
                val headAngleRad = ((sweepAngle - 90f) * PI / 180.0)
                val dotCenter = Offset(
                    center.x + (cos(headAngleRad) * radius).toFloat(),
                    center.y + (sin(headAngleRad) * radius).toFloat(),
                )
                drawCircle(
                    color = dotColor,
                    radius = 5.dp.toPx(),
                    center = dotCenter,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 18.dp),
        ) {
            Text(
                text = ClockFormatters.formatStopwatchFull(elapsedMillis),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = mainFontSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
            if (currentLapNumber != null) {
                Spacer(modifier = Modifier.height(5.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = stringResource(
                            R.string.stopwatch_current_lap,
                            currentLapNumber,
                            ClockFormatters.formatStopwatchFull(currentLapElapsed),
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = if (dialSize < 185.dp) 10.sp else 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchLapCard(
    lap: StopwatchLap,
    index: Int,
    count: Int,
    isFastest: Boolean,
    isSlowest: Boolean,
    isNarrow: Boolean,
    modifier: Modifier = Modifier,
) {
    ExpressiveSegmentedItemSurface(
        index = index,
        count = count,
        onClick = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isNarrow) 12.dp else 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_lap_number, lap.index),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                if (isFastest) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.stopwatch_fastest),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                } else if (isSlowest) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.stopwatch_slowest),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 10.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ClockFormatters.formatStopwatchFull(lap.lapDurationMillis),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = ClockFormatters.formatStopwatchFull(lap.totalMillis),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
