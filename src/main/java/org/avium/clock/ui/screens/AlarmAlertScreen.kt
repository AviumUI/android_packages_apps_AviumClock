/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.avium.clock.R
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.ClockFormatters
import org.avium.clock.data.VolumeButtonAction
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmAlertScreen(
    alert: ActiveAlertState,
    queuedCount: Int,
    volumeButtonAction: VolumeButtonAction,
    onSnoozeOrAddMinute: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val isTimer = alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER

    var nowZdt by remember { mutableStateOf(ZonedDateTime.now()) }
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(alert.alertType, alert.itemId) {
        while (true) {
            nowZdt = ZonedDateTime.now()
            nowElapsed = SystemClock.elapsedRealtime()
            delay(if (isTimer) 250L else 1000L)
        }
    }

    val overtimeMillis = if (isTimer) {
        if (alert.firedAtElapsedRealtime > 0L && nowElapsed >= alert.firedAtElapsedRealtime) {
            nowElapsed - alert.firedAtElapsedRealtime
        } else {
            (System.currentTimeMillis() - alert.firedAtMillis).coerceAtLeast(0L)
        }
    } else {
        0L
    }

    val infiniteTransition = rememberInfiniteTransition(label = "alertPulse")
    val ring1Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring1",
    )
    val ring2Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, delayMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring2",
    )
    val ring3Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, delayMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring3",
    )
    val bellTilt by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bellTilt",
    )
    val emblemRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "emblemRotation",
    )
    val emblemPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "emblemPulse",
    )

    val timePattern = if (is24Hour) "HH:mm" else "h:mm"
    val timeText = nowZdt.format(DateTimeFormatter.ofPattern(timePattern))
    val amPm = if (is24Hour) null else nowZdt.format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    val dateText = nowZdt.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))

    val titleLabel = when {
        alert.label.isNotBlank() -> alert.label
        isTimer -> stringResource(R.string.notif_timer_expired_title)
        else -> stringResource(R.string.alarm_default_label)
    }

    val primaryColor = if (isTimer) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val topBg = MaterialTheme.colorScheme.surfaceContainerLow
    val bottomBg = MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, bottomBg)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top time & label block
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 20.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                ) {
                    Text(
                        text = titleLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }

                if (queuedCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = stringResource(R.string.alert_queued_more, queuedCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (isTimer) {
                    // Live negative overtime chronometer (e.g., -01:25)
                    Text(
                        text = "-${ClockFormatters.formatStopwatchShort(overtimeMillis)}",
                        style = MaterialTheme.typography.displayLargeEmphasized.copy(
                            fontSize = 64.sp,
                            lineHeight = 70.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = if (amPm != null) "$timeText $amPm" else timeText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayLargeEmphasized.copy(
                                fontSize = 68.sp,
                                lineHeight = 74.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (amPm != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = amPm,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                        }
                    }

                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Center pulsing concentric MD3E rings
            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxRadius = size.minDimension / 2f
                    val minRadius = 46.dp.toPx()
                    listOf(ring1Progress, ring2Progress, ring3Progress).forEach { p ->
                        val r = minRadius + (maxRadius - minRadius) * p
                        val alpha = (1f - p).coerceIn(0f, 1f) * 0.42f
                        drawCircle(
                            color = primaryColor.copy(alpha = alpha),
                            radius = r,
                        )
                    }
                }

                // Official MD3E MaterialShapes pulsing emblem (Sunny for Alarm, SoftBurst for Timer)
                val emblemShape = if (isTimer) {
                    MaterialShapes.SoftBurst.toShape()
                } else {
                    MaterialShapes.Sunny.toShape()
                }
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = emblemPulse
                                scaleY = emblemPulse
                                rotationZ = emblemRotation
                            }
                            .clip(emblemShape)
                            .background(
                                if (isTimer) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                            ),
                    )
                    Icon(
                        imageVector = if (isTimer) Icons.Rounded.HourglassTop else Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = if (isTimer) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .rotate(bellTilt),
                    )
                }
            }

            // Bottom Expressive Snooze pill + Tactile Slide-to-Dismiss track
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                FilledTonalButton(
                    onClick = onSnoozeOrAddMinute,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isTimer) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (isTimer) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                ) {
                    Icon(
                        imageVector = if (isTimer) Icons.Rounded.Add else Icons.Rounded.Snooze,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isTimer) {
                            stringResource(R.string.action_add_minute)
                        } else {
                            stringResource(R.string.alert_snooze_for, alert.snoozeMinutes)
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                SlideToDismissTrack(
                    resetKey = "${alert.alertType}:${alert.itemId}",
                    label = stringResource(R.string.alert_slide_to_dismiss),
                    onDismiss = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )

                val volumeHint = when (volumeButtonAction) {
                    VolumeButtonAction.SNOOZE -> if (!isTimer) {
                        stringResource(R.string.alert_volume_hint)
                    } else {
                        null
                    }
                    VolumeButtonAction.DISMISS -> stringResource(R.string.alert_volume_dismiss_hint)
                    VolumeButtonAction.VOLUME -> null
                }
                if (volumeHint != null) {
                    Text(
                        text = volumeHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideToDismissTrack(
    resetKey: String,
    label: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val trackHeight = 70.dp
    val thumbSize = 58.dp
    val inset = 6.dp
    val dismissThreshold = 0.75f

    val dragOffsetPx = remember(resetKey) { Animatable(0f) }
    var passedThreshold by remember(resetKey) { mutableStateOf(false) }
    var dismissed by remember(resetKey) { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .height(trackHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val insetPx = with(density) { inset.toPx() }
        val maxDragPx = (trackWidthPx - thumbSizePx - insetPx * 2f).coerceAtLeast(1f)
        val progress = (dragOffsetPx.value / maxDragPx).coerceIn(0f, 1f)

        // Progressive highlight fill following thumb
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction = ((dragOffsetPx.value + thumbSizePx + insetPx) / trackWidthPx).coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f + progress * 0.25f)),
        )

        // Centered instructional prompt with chevrons, smoothly fading as user slides
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = 32.dp, end = 16.dp)
                .alpha((1f - progress * 1.6f).coerceIn(0f, 1f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp),
            )
        }

        // Draggable tactile MD3E circular thumb
        Surface(
            shape = CircleShape,
            color = if (progress >= dismissThreshold) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
            contentColor = if (progress >= dismissThreshold) {
                MaterialTheme.colorScheme.onError
            } else {
                MaterialTheme.colorScheme.onPrimary
            },
            shadowElevation = 4.dp,
            modifier = Modifier
                .padding(horizontal = inset)
                .offset { IntOffset(dragOffsetPx.value.roundToInt(), 0) }
                .size(thumbSize)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !dismissed,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (dragOffsetPx.value + delta).coerceIn(0f, maxDragPx)
                            dragOffsetPx.snapTo(next)
                            val nowPassed = (next / maxDragPx) >= dismissThreshold
                            if (nowPassed && !passedThreshold) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            passedThreshold = nowPassed
                        }
                    },
                    onDragStopped = {
                        scope.launch {
                            if (dragOffsetPx.value / maxDragPx >= dismissThreshold) {
                                dismissed = true
                                dragOffsetPx.animateTo(
                                    targetValue = maxDragPx,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                )
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDismiss()
                            } else {
                                passedThreshold = false
                                dragOffsetPx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            }
                        }
                    },
                ),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AlarmOff,
                    contentDescription = stringResource(R.string.action_dismiss),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}
