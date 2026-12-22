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
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AlarmTab(
    alarms: List<AlarmItem>,
    nextAlarmTriggerMillis: Long?,
    activeAlert: ActiveAlertState?,
    onAddAlarm: () -> Unit,
    onEditAlarm: (AlarmItem) -> Unit,
    onToggleAlarm: (Long, Boolean) -> Unit,
    onToggleDay: (Long, Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActiveAlert: () -> Unit,
    onDismissActiveAlert: () -> Unit,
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

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Expressive Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.tab_alarm),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    FilledTonalIconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                }
            }

            // Active Ringing Alert Banner
            if (activeAlert != null) {
                item(key = "active_alert") {
                    ActiveRingingBanner(
                        alert = activeAlert,
                        onOpen = onOpenActiveAlert,
                        onDismiss = onDismissActiveAlert,
                    )
                }
            }

            if (alarms.isEmpty()) {
                item(key = "empty") {
                    EmptyAlarmsCard(modifier = Modifier.padding(top = 36.dp))
                }
            } else {
                items(items = alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm = alarm,
                        is24Hour = is24Hour,
                        nowMillis = nowMillis,
                        onClick = { onEditAlarm(alarm) },
                        onToggleEnabled = { onToggleAlarm(alarm.id, it) },
                        onToggleDay = { bit -> onToggleDay(alarm.id, bit) },
                    )
                }
            }
        }

        // Expressive Squircle FAB
        LargeFloatingActionButton(
            onClick = onAddAlarm,
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp)
                .size(64.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.alarm_add_cd),
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun ActiveRingingBanner(
    alert: ActiveAlertState,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isTimer = alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(26.dp),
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
                )
                if (alert.label.isNotBlank()) {
                    Text(
                        text = alert.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FilledTonalButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_dismiss))
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: AlarmItem,
    is24Hour: Boolean,
    nowMillis: Long,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleDay: (Int) -> Unit,
) {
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
    val amPmText = if (is24Hour) null else if (alarm.hour < 12) "AM" else "PM"

    val snoozeText = if (alarm.enabled && alarm.snoozedUntilMillis > nowMillis) {
        val zdt = Instant.ofEpochMilli(alarm.snoozedUntilMillis).atZone(ZoneId.systemDefault())
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        stringResource(R.string.alarm_snoozed_until, zdt.format(DateTimeFormatter.ofPattern(pattern)))
    } else {
        null
    }

    val repeatSummary = repeatSummaryLabel(alarm.daysOfWeek)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = cardColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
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

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.alpha(if (alarm.enabled) 1f else 0.52f),
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (amPmText != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = amPmText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggleEnabled,
                )
            }

            // Interactive 32dp circular day-of-week pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlarmDays.ORDERED_BITS.forEach { bit ->
                    val selected = AlarmDays.isDayEnabled(alarm.daysOfWeek, bit)
                    val chipBg by animateColorAsState(
                        targetValue = when {
                            selected && alarm.enabled -> MaterialTheme.colorScheme.primary
                            selected && !alarm.enabled -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dayPillBg",
                    )
                    val chipFg by animateColorAsState(
                        targetValue = when {
                            selected && alarm.enabled -> MaterialTheme.colorScheme.onPrimary
                            selected && !alarm.enabled -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dayPillFg",
                    )

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(chipBg)
                            .clickable { onToggleDay(bit) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = dayShortLabel(bit),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = chipFg,
                        )
                    }
                }
            }
        }
    }
}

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
                    .size(64.dp)
                    .clip(CircleShape)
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
        parts.joinToString(", ")
    }
}
