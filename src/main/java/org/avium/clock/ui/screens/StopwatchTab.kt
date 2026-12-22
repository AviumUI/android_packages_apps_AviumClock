/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avium.clock.R
import org.avium.clock.data.ClockFormatters
import org.avium.clock.data.StopwatchLap
import org.avium.clock.data.StopwatchState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StopwatchTab(
    stopwatch: StopwatchState,
    onToggleStartPause: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(stopwatch.running) {
        nowMillis = System.currentTimeMillis()
        while (stopwatch.running) {
            nowMillis = System.currentTimeMillis()
            delay(16L)
        }
    }

    val elapsedMillis = stopwatch.currentElapsedMillis(nowMillis)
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

    val buttonCorner by animateDpAsState(
        targetValue = if (stopwatch.running) 22.dp else 36.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "swBtnCorner",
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tab_stopwatch),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FilledTonalIconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                    )
                }
            }
        }

        // Circular Canvas Stopwatch Dial
        item(key = "dial") {
            StopwatchDial(
                elapsedMillis = elapsedMillis,
                running = stopwatch.running,
                currentLapNumber = if (stopwatch.laps.isNotEmpty()) stopwatch.laps.size + 1 else null,
                currentLapElapsed = currentLapElapsed,
            )
        }

        // Control deck: Reset | Start/Pause | Lap
        item(key = "controls") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (elapsedMillis > 0L) {
                    FilledTonalButton(
                        onClick = onReset,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_reset),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                Surface(
                    onClick = onToggleStartPause,
                    shape = RoundedCornerShape(buttonCorner),
                    color = buttonBg,
                    contentColor = buttonFg,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(width = 96.dp, height = 68.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (stopwatch.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (stopwatch.running) R.string.action_pause else R.string.action_start,
                            ),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                if (stopwatch.running) {
                    FilledTonalButton(
                        onClick = onLap,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_lap),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Laps header & list
        if (stopwatch.laps.isNotEmpty()) {
            item(key = "laps_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.stopwatch_laps_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Text(
                            text = stringResource(R.string.stopwatch_lap_split),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.stopwatch_lap_total),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(items = stopwatch.laps, key = { it.index }) { lap ->
                StopwatchLapCard(
                    lap = lap,
                    isFastest = lap.index == fastestLapIdx,
                    isSlowest = lap.index == slowestLapIdx,
                )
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

    Box(
        modifier = Modifier
            .padding(top = 8.dp, bottom = 6.dp)
            .size(254.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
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
                val outerR = radius - 11.dp.toPx()
                val innerR = if (isMajor) outerR - 8.dp.toPx() else outerR - 4.dp.toPx()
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
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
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
                    radius = 5.5.dp.toPx(),
                    center = dotCenter,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = ClockFormatters.formatStopwatchFull(elapsedMillis),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = if (elapsedMillis >= 3_600_000L) 34.sp else 44.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (currentLapNumber != null) {
                Spacer(modifier = Modifier.height(6.dp))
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
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StopwatchLapCard(
    lap: StopwatchLap,
    isFastest: Boolean,
    isSlowest: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_lap_number, lap.index),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ClockFormatters.formatStopwatchFull(lap.lapDurationMillis),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = ClockFormatters.formatStopwatchFull(lap.totalMillis),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
