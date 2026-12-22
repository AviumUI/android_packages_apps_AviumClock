/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avium.clock.R
import org.avium.clock.data.ClockFormatters
import org.avium.clock.data.TimerItem
import org.avium.clock.data.TimerStatus
import org.avium.clock.ui.components.ClockResponsiveSpec
import org.avium.clock.ui.components.ExpressivePressSurface
import org.avium.clock.ui.components.ExpressiveSquircleFab
import org.avium.clock.ui.components.rememberClockResponsiveSpec

private val TIMER_PRESET_MINUTES = listOf(1, 3, 5, 10, 15, 30)

@Composable
fun TimerTab(
    timers: List<TimerItem>,
    onCreateAndStartTimer: (Long, String) -> Unit,
    onPauseTimer: (Long) -> Unit,
    onResumeTimer: (Long) -> Unit,
    onAddMinute: (Long) -> Unit,
    onResetTimer: (Long) -> Unit,
    onDeleteTimer: (Long) -> Unit,
    onRenameTimer: (Long, String) -> Unit,
    onOpenNewTimerSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasRunning = timers.any { it.status == TimerStatus.RUNNING }
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var renamingTimer by remember { mutableStateOf<TimerItem?>(null) }

    LaunchedEffect(hasRunning) {
        nowElapsed = SystemClock.elapsedRealtime()
        while (hasRunning) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(16L)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spec = rememberClockResponsiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)
        val ringSize = minOf(maxWidth * 0.58f, maxHeight * 0.36f, 224.dp).coerceAtLeast(136.dp)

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
            verticalArrangement = Arrangement.spacedBy(if (spec.isCompactHeight) 10.dp else 14.dp),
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
                        text = stringResource(R.string.tab_timer),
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

            // Quick preset pills
            item(key = "presets") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(if (spec.isNarrow) 6.dp else 8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                ) {
                    items(TIMER_PRESET_MINUTES) { mins ->
                        ExpressivePressSurface(
                            onClick = { onCreateAndStartTimer(mins * 60_000L, "") },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            pressedScale = 0.93f,
                        ) {
                            Text(
                                text = stringResource(R.string.timer_preset_min, mins),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(
                                    horizontal = if (spec.isNarrow) 14.dp else 18.dp,
                                    vertical = if (spec.isCompactHeight) 8.dp else 10.dp,
                                ),
                            )
                        }
                    }
                }
            }

            if (timers.isEmpty()) {
                item(key = "inline_keypad") {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TimerNumericKeypad(
                            isNarrow = spec.isNarrow,
                            isCompactHeight = spec.isCompactHeight,
                            onStart = { durationMs, label ->
                                onCreateAndStartTimer(durationMs, label)
                            },
                            modifier = Modifier.padding(
                                horizontal = if (spec.isNarrow) 12.dp else 18.dp,
                                vertical = if (spec.isCompactHeight) 12.dp else 18.dp,
                            ),
                        )
                    }
                }
            } else {
                items(items = timers, key = { it.id }) { timer ->
                    TimerCard(
                        timer = timer,
                        nowElapsed = nowElapsed,
                        ringSize = ringSize,
                        spec = spec,
                        onPause = { onPauseTimer(timer.id) },
                        onResume = { onResumeTimer(timer.id) },
                        onAddMinute = { onAddMinute(timer.id) },
                        onReset = { onResetTimer(timer.id) },
                        onDelete = { onDeleteTimer(timer.id) },
                        onEditLabel = { renamingTimer = timer },
                    )
                }
            }
        }

        // Floating '+' squircle FAB with unclipped shadow hide/show animation
        ExpressiveSquircleFab(
            onClick = onOpenNewTimerSheet,
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.timer_add_cd),
            visible = timers.isNotEmpty(),
            size = if (spec.isCompactHeight) 56.dp else 64.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = spec.horizontalPadding + 4.dp, bottom = 16.dp),
        )
    }

    val timerToRename = renamingTimer
    if (timerToRename != null) {
        RenameTimerDialog(
            initialLabel = timerToRename.label,
            onDismiss = { renamingTimer = null },
            onConfirm = { newLabel ->
                onRenameTimer(timerToRename.id, newLabel)
                renamingTimer = null
            },
        )
    }
}

@Composable
private fun TimerCard(
    timer: TimerItem,
    nowElapsed: Long,
    ringSize: Dp,
    spec: ClockResponsiveSpec,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAddMinute: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onEditLabel: () -> Unit,
) {
    val isRunning = timer.status == TimerStatus.RUNNING
    val isExpired = timer.status == TimerStatus.EXPIRED
    val remaining = timer.currentRemainingMillis(nowElapsed)
    val progress = timer.progress(nowElapsed)
    val haptic = LocalHapticFeedback.current

    val cardColor by animateColorAsState(
        targetValue = when {
            isExpired -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            isRunning -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "timerCardBg",
    )

    val ringColor = when {
        isExpired -> MaterialTheme.colorScheme.error
        isRunning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val playPauseInteraction = remember { MutableInteractionSource() }
    val playPausePressed by playPauseInteraction.collectIsPressedAsState()
    val playPauseCorner by animateDpAsState(
        targetValue = when {
            playPausePressed -> 16.dp
            isRunning -> 20.dp
            else -> 32.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "timerBtnCorner",
    )
    val playPauseScale by animateFloatAsState(
        targetValue = if (playPausePressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 560f),
        label = "timerBtnScale",
    )
    val playPauseBg by animateColorAsState(
        targetValue = if (isRunning) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(200),
        label = "timerBtnBg",
    )
    val playPauseFg by animateColorAsState(
        targetValue = if (isRunning) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = tween(200),
        label = "timerBtnFg",
    )

    val statusText = when (timer.status) {
        TimerStatus.RUNNING -> stringResource(R.string.timer_running_label)
        TimerStatus.PAUSED -> stringResource(R.string.timer_paused_label)
        TimerStatus.EXPIRED -> stringResource(R.string.timer_expired_label)
        TimerStatus.IDLE -> stringResource(R.string.timer_ready_label)
    }

    val countdownFontSize = when {
        ringSize < 164.dp -> 26.sp
        ringSize < 192.dp || spec.isNarrow || spec.isLargeFont -> 32.sp
        else -> 38.sp
    }
    val iconOnlyReset = spec.isNarrow && spec.isLargeFont

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (spec.isNarrow) 14.dp else 20.dp,
                    vertical = if (spec.isCompactHeight) 14.dp else 18.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (spec.isCompactHeight) 12.dp else 16.dp),
        ) {
            // Card top bar: editable label chip + delete button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExpressivePressSurface(
                    onClick = onEditLabel,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    pressedScale = 0.95f,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = timer.label.ifBlank { stringResource(R.string.timer_default_label) },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                ExpressivePressSurface(
                    onClick = onDelete,
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    pressedScale = 0.86f,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            // Responsive 60fps Circular Progress Ring
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = if (ringSize < 168.dp) 9.dp.toPx() else 11.dp.toPx()
                    val inset = strokePx / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    val sweep = (progress * 360f).coerceIn(0f, 360f)
                    if (sweep > 0.5f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = ClockFormatters.formatTimerClock(remaining, ceilSeconds = true),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = countdownFontSize,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isExpired) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Balanced responsive control deck: +1:00 | Pause/Resume | Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (spec.isNarrow) 8.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    ExpressivePressSurface(
                        onClick = onAddMinute,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        pressedScale = 0.93f,
                    ) {
                        Text(
                            text = stringResource(R.string.action_add_minute),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = if (spec.isNarrow) 14.dp else 20.dp,
                                vertical = if (spec.isCompactHeight) 11.dp else 14.dp,
                            ),
                        )
                    }
                }

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isRunning) onPause() else onResume()
                    },
                    interactionSource = playPauseInteraction,
                    shape = RoundedCornerShape(playPauseCorner.coerceAtLeast(0.dp)),
                    color = playPauseBg,
                    contentColor = playPauseFg,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(
                            width = if (spec.isNarrow) 68.dp else 76.dp,
                            height = if (spec.isCompactHeight) 54.dp else 64.dp,
                        )
                        .graphicsLayer {
                            scaleX = playPauseScale
                            scaleY = playPauseScale
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (isRunning) R.string.action_pause else R.string.action_resume,
                            ),
                            modifier = Modifier.size(if (spec.isCompactHeight) 26.dp else 30.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = timer.status == TimerStatus.PAUSED || timer.status == TimerStatus.EXPIRED,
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
                            modifier = if (iconOnlyReset) Modifier.size(48.dp) else Modifier,
                        ) {
                            if (iconOnlyReset) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.action_reset),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (spec.isNarrow) 12.dp else 20.dp,
                                        vertical = if (spec.isCompactHeight) 11.dp else 14.dp,
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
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
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerCreatorSheet(
    onCreateAndStart: (Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val config = LocalConfiguration.current
    val isNarrow = config.screenWidthDp < 360
    val isCompactHeight = config.screenHeightDp < 580

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = if (isNarrow) 14.dp else 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.timer_new_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TimerNumericKeypad(
                    isNarrow = isNarrow,
                    isCompactHeight = isCompactHeight,
                    onStart = onCreateAndStart,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun TimerNumericKeypad(
    isNarrow: Boolean,
    isCompactHeight: Boolean,
    onStart: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var digits by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }

    val padded = digits.padStart(6, '0')
    val hours = padded.substring(0, 2).toInt()
    val minutes = padded.substring(2, 4).toInt()
    val seconds = padded.substring(4, 6).toInt()
    val totalMillis = ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L

    fun appendDigits(input: String) {
        var next = digits
        for (ch in input) {
            if (next.length >= 6) break
            if (next.isEmpty() && ch == '0') continue
            next += ch
        }
        digits = next
    }

    val startEnabled = totalMillis > 0L
    val startBg by animateColorAsState(
        targetValue = if (startEnabled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = tween(180),
        label = "timerStartBg",
    )
    val startFg by animateColorAsState(
        targetValue = if (startEnabled) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        },
        animationSpec = tween(180),
        label = "timerStartFg",
    )

    val keyHeight = when {
        isCompactHeight -> 48.dp
        isNarrow -> 54.dp
        else -> 60.dp
    }
    val gridGap = if (isCompactHeight || isNarrow) 8.dp else 10.dp
    val unitFontSize = when {
        isCompactHeight -> 32.sp
        isNarrow -> 36.sp
        else -> 44.sp
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp),
    ) {
        // Digital HHh MMm SSs entry display
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 8.dp else 12.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(vertical = if (isCompactHeight) 2.dp else 6.dp),
        ) {
            TimeUnitGroup(
                value = padded.substring(0, 2),
                unit = stringResource(R.string.timer_unit_h),
                active = digits.length > 4,
                fontSize = unitFontSize,
            )
            TimeUnitGroup(
                value = padded.substring(2, 4),
                unit = stringResource(R.string.timer_unit_m),
                active = digits.length > 2,
                fontSize = unitFontSize,
            )
            TimeUnitGroup(
                value = padded.substring(4, 6),
                unit = stringResource(R.string.timer_unit_s),
                active = digits.isNotEmpty(),
                fontSize = unitFontSize,
            )
        }

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            placeholder = { Text(stringResource(R.string.timer_label_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        // Expressive morphing numeric keypad
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("00", "0", "DEL"),
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(gridGap),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                ) {
                    row.forEach { key ->
                        val isDelete = key == "DEL"
                        MorphingKeypadButton(
                            modifier = Modifier
                                .weight(1f)
                                .height(keyHeight),
                            restCorner = (keyHeight / 2f).coerceAtMost(32.dp),
                            pressedCorner = if (isCompactHeight) 12.dp else 16.dp,
                            containerColor = if (isDelete) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            onClick = {
                                if (isDelete) {
                                    if (digits.isNotEmpty()) digits = digits.dropLast(1)
                                } else {
                                    appendDigits(key)
                                }
                            },
                            onLongClick = if (isDelete) {
                                { digits = "" }
                            } else {
                                null
                            },
                        ) {
                            if (isDelete) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = stringResource(R.string.timer_backspace_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(if (isCompactHeight) 20.dp else 24.dp),
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = if (isCompactHeight) 20.sp else 24.sp,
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
            }
        }

        ExpressivePressSurface(
            onClick = {
                if (totalMillis > 0L) {
                    onStart(totalMillis, label)
                    digits = ""
                    label = ""
                }
            },
            enabled = startEnabled,
            shape = CircleShape,
            color = startBg,
            contentColor = startFg,
            pressedScale = 0.96f,
            hapticType = HapticFeedbackType.LongPress,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompactHeight) 48.dp else 56.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_start),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun TimeUnitGroup(
    value: String,
    unit: String,
    active: Boolean,
    fontSize: TextUnit,
) {
    val color = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = value,
            style = MaterialTheme.typography.displayMedium.copy(
                fontSize = fontSize,
                fontFeatureSettings = "tnum",
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.titleMedium,
            color = color.copy(alpha = 0.8f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MorphingKeypadButton(
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    restCorner: Dp = 32.dp,
    pressedCorner: Dp = 16.dp,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val cornerRadius by animateDpAsState(
        targetValue = if (pressed) pressedCorner else restCorner,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "keypadCorner",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "keypadScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp)))
            .background(containerColor)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = onLongClick?.let { action ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun RenameTimerDialog(
    initialLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialLabel) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.timer_edit_label_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(stringResource(R.string.timer_label_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
