/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.avium.clock.R
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.AlarmDays
import org.avium.clock.data.AlarmItem
import org.avium.clock.system.AlarmScheduler
import org.avium.clock.ui.components.ClockResponsiveSpec
import org.avium.clock.ui.components.ExpressiveDayPill
import org.avium.clock.ui.components.ExpressiveDayPillRow
import org.avium.clock.ui.components.ExpressivePressSurface
import org.avium.clock.ui.components.ExpressiveSegmentedItemSurface
import org.avium.clock.ui.components.ExpressiveSquircleFab
import org.avium.clock.ui.components.rememberClockResponsiveSpec
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlarmTab(
    alarms: List<AlarmItem>,
    nextAlarmTriggerMillis: Long?,
    onAddAlarm: () -> Unit,
    onEditAlarm: (AlarmItem) -> Unit,
    onToggleAlarm: (Long, Boolean) -> Unit,
    onToggleDay: (Long, Int) -> Unit,
    onSkipNext: (Long) -> Unit,
    onCancelSkipNext: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val nextAlarmSubtitle = remember(nextAlarmTriggerMillis, nowMillis) {
        if (nextAlarmTriggerMillis != null && nextAlarmTriggerMillis > nowMillis) {
            val formatted = AlarmScheduler.formatDurationUntil(context, nextAlarmTriggerMillis, nowMillis)
            context.getString(R.string.alarm_next_in, formatted)
        } else {
            context.getString(R.string.alarm_no_upcoming)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spec = rememberClockResponsiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)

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
        ) {
            // Expressive Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (spec.isCompactHeight) 10.dp else 14.dp,
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tab_alarm),
                            style = if (spec.isCompactHeight) {
                                MaterialTheme.typography.headlineMediumEmphasized
                            } else {
                                MaterialTheme.typography.headlineLargeEmphasized
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (nextAlarmTriggerMillis != null) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ) {
                            Text(
                                text = nextAlarmSubtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (nextAlarmTriggerMillis != null) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            if (alarms.isEmpty()) {
                item(key = "empty") {
                    EmptyAlarmsCard(
                        modifier = Modifier.padding(top = if (spec.isCompactHeight) 16.dp else 36.dp),
                    )
                }
            } else {
                itemsIndexed(items = alarms, key = { _, it -> it.id }) { index, alarm ->
                    AlarmCard(
                        alarm = alarm,
                        index = index,
                        count = alarms.size,
                        is24Hour = is24Hour,
                        nowMillis = nowMillis,
                        spec = spec,
                        onClick = { onEditAlarm(alarm) },
                        onToggleEnabled = { onToggleAlarm(alarm.id, it) },
                        onToggleDay = { bit -> onToggleDay(alarm.id, bit) },
                        onSkipNext = { onSkipNext(alarm.id) },
                        onCancelSkipNext = { onCancelSkipNext(alarm.id) },
                        modifier = Modifier.padding(
                            bottom = if (index < alarms.lastIndex) 2.dp else 0.dp,
                        ),
                    )
                }
            }
        }

        // Expressive Squircle FAB with unclipped shadow and spring bounce
        ExpressiveSquircleFab(
            onClick = onAddAlarm,
            icon = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.alarm_add_cd),
            size = if (spec.isCompactHeight) 56.dp else 64.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = spec.horizontalPadding + 4.dp, bottom = 16.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActiveRingingBanner(
    alert: ActiveAlertState,
    queuedCount: Int,
    isNarrow: Boolean,
    onOpen: () -> Unit,
    onSnoozeOrAddMinute: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isTimer = alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER
    ExpressivePressSurface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        pressedScale = 0.97f,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isNarrow) 12.dp else 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 8.dp else 10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTimer) {
                        stringResource(R.string.timer_ringing_banner)
                    } else {
                        stringResource(R.string.alarm_ringing_banner)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    if (alert.label.isNotBlank()) {
                        append(alert.label)
                    }
                    if (queuedCount > 0) {
                        if (isNotEmpty()) append(" · ")
                        append(stringResource(R.string.alert_queued_more, queuedCount))
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSnoozeOrAddMinute()
                },
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(
                    horizontal = if (isNarrow) 10.dp else 12.dp,
                    vertical = 6.dp,
                ),
            ) {
                Text(
                    text = if (isTimer) {
                        stringResource(R.string.action_add_minute)
                    } else {
                        stringResource(R.string.action_snooze)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDismiss()
                },
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                contentPadding = PaddingValues(
                    horizontal = if (isNarrow) 11.dp else 14.dp,
                    vertical = 6.dp,
                ),
            ) {
                Text(
                    text = stringResource(R.string.action_dismiss),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlarmCard(
    alarm: AlarmItem,
    index: Int,
    count: Int,
    is24Hour: Boolean,
    nowMillis: Long,
    spec: ClockResponsiveSpec,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleDay: (Int) -> Unit,
    onSkipNext: () -> Unit,
    onCancelSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val cardColor by animateColorAsState(
        targetValue = if (alarm.enabled) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "alarmCardBg",
    )

    val displayHour = if (is24Hour) {
        alarm.hour
    } else {
        val h = alarm.hour % 12
        if (h == 0) 12 else h
    }
    val timeText = String.format(Locale.US, "%02d:%02d", displayHour, alarm.minute)
    val amPmText = if (is24Hour) {
        null
    } else {
        LocalTime.of(alarm.hour, alarm.minute)
            .format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    }

    val snoozeText = if (alarm.enabled && alarm.snoozedUntilMillis > nowMillis) {
        val zdt = Instant.ofEpochMilli(alarm.snoozedUntilMillis).atZone(ZoneId.systemDefault())
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        stringResource(
            R.string.alarm_snoozed_until,
            zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())),
        )
    } else {
        null
    }

    val isSkippingNext = alarm.enabled && alarm.isRepeating && alarm.skipNextTriggerMillis > nowMillis
    val skippedLabel = if (isSkippingNext) {
        val zdt = Instant.ofEpochMilli(alarm.skipNextTriggerMillis).atZone(ZoneId.systemDefault())
        val pattern = if (is24Hour) "EEE HH:mm" else "EEE h:mm a"
        stringResource(
            R.string.alarm_skipped_next,
            zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())),
        )
    } else {
        null
    }

    val repeatSummary = if (alarm.smartWorkdaysOnly) {
        stringResource(R.string.alarm_repeat_smart_workdays)
    } else {
        repeatSummaryLabel(alarm.daysOfWeek)
    }
    val timeFontSize = when {
        spec.isNarrow && spec.isLargeFont -> 30.sp
        spec.isNarrow || spec.isLargeFont -> 34.sp
        else -> 40.sp
    }

    ExpressiveSegmentedItemSurface(
        index = index,
        count = count,
        onClick = onClick,
        containerColor = cardColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (spec.isNarrow) 14.dp else 20.dp,
                    vertical = if (spec.isCompactHeight) 14.dp else 18.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (spec.isCompactHeight) 10.dp else 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                ) {
                    if (alarm.smartWorkdaysOnly) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (alarm.enabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventAvailable,
                                        contentDescription = null,
                                        tint = if (alarm.enabled) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.alarm_repeat_smart_workdays),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (alarm.enabled) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (alarm.label.isNotBlank()) {
                                Text(
                                    text = alarm.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        val headerText = buildString {
                            if (alarm.label.isNotBlank()) {
                                append(alarm.label)
                                append(" · ")
                            }
                            append(repeatSummary)
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.alpha(if (alarm.enabled) 1f else 0.52f),
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displaySmallEmphasized.copy(
                                fontSize = timeFontSize,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (amPmText != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = amPmText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                    }

                    if (snoozeText != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = snoozeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = { checked ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleEnabled(checked)
                    },
                )
            }

            // Responsive 7-day tactile circular pills that never squish on narrow screens
            val effectiveDays = if (alarm.smartWorkdaysOnly) AlarmDays.WEEKDAYS else alarm.daysOfWeek
            ExpressiveDayPillRow(
                bits = AlarmDays.ORDERED_BITS,
                maxPillSize = 36.dp,
            ) { bit, pillSize ->
                val selected = AlarmDays.isDayEnabled(effectiveDays, bit)
                val chipBg = when {
                    selected && alarm.enabled -> MaterialTheme.colorScheme.primary
                    selected && !alarm.enabled -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
                val chipFg = when {
                    selected && alarm.enabled -> MaterialTheme.colorScheme.onPrimary
                    selected && !alarm.enabled -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                ExpressiveDayPill(
                    label = dayShortLabel(bit),
                    selected = selected,
                    containerColor = chipBg,
                    contentColor = chipFg,
                    onClick = { onToggleDay(bit) },
                    size = pillSize,
                )
            }

            // 1-tap Skip Next Occurrence / Restore pill for enabled repeating alarms
            if (alarm.enabled && alarm.isRepeating) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (skippedLabel != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Text(
                                text = skippedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCancelSkipNext()
                            },
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_cancel_skip),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSkipNext()
                            },
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.action_skip_next),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyAlarmsCard(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 44.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(MaterialShapes.Sunny.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = stringResource(R.string.alarm_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.alarm_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun dayShortLabel(bit: Int): String = when (bit) {
    AlarmDays.SUN -> stringResource(R.string.day_short_sun)
    AlarmDays.MON -> stringResource(R.string.day_short_mon)
    AlarmDays.TUE -> stringResource(R.string.day_short_tue)
    AlarmDays.WED -> stringResource(R.string.day_short_wed)
    AlarmDays.THU -> stringResource(R.string.day_short_thu)
    AlarmDays.FRI -> stringResource(R.string.day_short_fri)
    AlarmDays.SAT -> stringResource(R.string.day_short_sat)
    else -> ""
}

@Composable
private fun repeatSummaryLabel(mask: Int): String = when (mask) {
    0 -> stringResource(R.string.alarm_repeat_once)
    AlarmDays.EVERY_DAY -> stringResource(R.string.alarm_repeat_every_day)
    AlarmDays.WEEKDAYS -> stringResource(R.string.alarm_repeat_weekdays)
    AlarmDays.WEEKENDS -> stringResource(R.string.alarm_repeat_weekends)
    else -> {
        val parts = mutableListOf<String>()
        for (bit in AlarmDays.ORDERED_BITS) {
            if (AlarmDays.isDayEnabled(mask, bit)) {
                parts.add(
                    when (bit) {
                        AlarmDays.SUN -> stringResource(R.string.day_abbr_sun)
                        AlarmDays.MON -> stringResource(R.string.day_abbr_mon)
                        AlarmDays.TUE -> stringResource(R.string.day_abbr_tue)
                        AlarmDays.WED -> stringResource(R.string.day_abbr_wed)
                        AlarmDays.THU -> stringResource(R.string.day_abbr_thu)
                        AlarmDays.FRI -> stringResource(R.string.day_abbr_fri)
                        AlarmDays.SAT -> stringResource(R.string.day_abbr_sat)
                        else -> ""
                    },
                )
            }
        }
        val separator = if (Locale.getDefault().language.equals("zh", ignoreCase = true)) "、" else ", "
        parts.joinToString(separator)
    }
}
