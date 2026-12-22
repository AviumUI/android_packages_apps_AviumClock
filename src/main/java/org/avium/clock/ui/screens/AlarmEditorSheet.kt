/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.avium.clock.R
import org.avium.clock.data.AlarmDays
import org.avium.clock.data.AlarmItem
import org.avium.clock.system.AlarmRingingService
import org.avium.clock.ui.components.ExpressiveChoicePill
import org.avium.clock.ui.components.ExpressiveDayPill
import org.avium.clock.ui.components.ExpressiveDayPillRow
import org.avium.clock.ui.components.ExpressivePressSurface
import org.avium.clock.ui.components.ExpressiveSegmentedItemSurface

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorSheet(
    alarm: AlarmItem,
    onDismiss: () -> Unit,
    onSave: (AlarmItem) -> Unit,
    onDelete: (Long) -> Unit,
    onPickRingtone: (String?) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isNarrow = LocalConfiguration.current.screenWidthDp < 360
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val is24Hour = DateFormat.is24HourFormat(context)
    val timePickerState = rememberTimePickerState(
        initialHour = alarm.hour,
        initialMinute = alarm.minute,
        is24Hour = is24Hour,
    )

    var useKeyboardInput by remember(alarm.id) { mutableStateOf(false) }
    var label by remember(alarm.id) { mutableStateOf(alarm.label) }
    var daysOfWeek by remember(alarm.id) { mutableIntStateOf(alarm.daysOfWeek) }
    var smartWorkdaysOnly by remember(alarm.id) { mutableStateOf(alarm.smartWorkdaysOnly) }
    var vibrate by remember(alarm.id) { mutableStateOf(alarm.vibrate) }
    var gentleFadeIn by remember(alarm.id) { mutableStateOf(alarm.gentleFadeIn) }
    var snoozeMinutes by remember(alarm.id) { mutableIntStateOf(alarm.snoozeMinutes) }

    val alarmStreamVolume = remember(alarm.id, alarm.ringtoneUri) {
        val am = context.getSystemService(AudioManager::class.java)
        am?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 1
    }
    val isSilentRingtone = alarm.ringtoneUri == AlarmRingingService.RINGTONE_SILENT_VALUE
    val audibilityWarning = when {
        isSilentRingtone && !vibrate -> stringResource(R.string.alarm_silent_no_vibrate_warning)
        !isSilentRingtone && alarmStreamVolume == 0 -> stringResource(R.string.alarm_volume_zero_warning)
        else -> null
    }

    val ringtoneName = remember(alarm.ringtoneUri) {
        when (alarm.ringtoneUri) {
            null, "" -> context.getString(R.string.alarm_ringtone_default)
            AlarmRingingService.RINGTONE_SILENT_VALUE -> context.getString(R.string.alarm_ringtone_silent)
            else -> runCatching {
                RingtoneManager.getRingtone(context, Uri.parse(alarm.ringtoneUri))?.getTitle(context)
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.alarm_ringtone_default)
        }
    }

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
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = if (isNarrow) 14.dp else 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Top bar with Close, Title, Input-Mode Toggle, Delete, Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    ) {
                        ExpressivePressSurface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            pressedScale = 0.88f,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Text(
                            text = if (alarm.id > 0L) {
                                stringResource(R.string.alarm_edit_title)
                            } else {
                                stringResource(R.string.alarm_new_title)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ExpressivePressSurface(
                            onClick = { useKeyboardInput = !useKeyboardInput },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            pressedScale = 0.88f,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (useKeyboardInput) {
                                        Icons.Rounded.Schedule
                                    } else {
                                        Icons.Rounded.Keyboard
                                    },
                                    contentDescription = stringResource(
                                        if (useKeyboardInput) {
                                            R.string.alarm_input_mode_dial
                                        } else {
                                            R.string.alarm_input_mode_keyboard
                                        },
                                    ),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (alarm.id > 0L) {
                            ExpressivePressSurface(
                                onClick = { onDelete(alarm.id) },
                                shape = CircleShape,
                                color = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.error,
                                pressedScale = 0.88f,
                                hapticType = HapticFeedbackType.LongPress,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                        ExpressivePressSurface(
                            onClick = {
                                onSave(
                                    alarm.copy(
                                        hour = timePickerState.hour,
                                        minute = timePickerState.minute,
                                        label = label.trim(),
                                        daysOfWeek = if (smartWorkdaysOnly) AlarmDays.WEEKDAYS else daysOfWeek,
                                        smartWorkdaysOnly = smartWorkdaysOnly,
                                        vibrate = vibrate,
                                        gentleFadeIn = gentleFadeIn,
                                        snoozeMinutes = snoozeMinutes,
                                        enabled = true,
                                    ),
                                )
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            pressedScale = 0.94f,
                            hapticType = HapticFeedbackType.LongPress,
                        ) {
                            Text(
                                text = stringResource(R.string.action_save),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                // Inline audibility warning (zero alarm volume or silent + no vibrate)
                if (audibilityWarning != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = audibilityWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                // Expressive M3 TimePicker (dial) or TimeInput (keyboard)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (useKeyboardInput) {
                        TimeInput(state = timePickerState)
                    } else {
                        TimePicker(state = timePickerState)
                    }
                }

                // Label
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.alarm_label_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Repeat days segmented card
                ExpressiveSegmentedItemSurface(
                    index = 0,
                    count = 1,
                    onClick = null,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(if (isNarrow) 12.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_repeat_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        val effectiveMask = if (smartWorkdaysOnly) AlarmDays.WEEKDAYS else daysOfWeek
                        ExpressiveDayPillRow(
                            bits = AlarmDays.ORDERED_BITS,
                            maxPillSize = 38.dp,
                        ) { bit, pillSize ->
                            val selected = AlarmDays.isDayEnabled(effectiveMask, bit)
                            ExpressiveDayPill(
                                label = dayShortLabel(bit),
                                selected = selected,
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                onClick = {
                                    val baseMask = if (smartWorkdaysOnly) AlarmDays.WEEKDAYS else daysOfWeek
                                    smartWorkdaysOnly = false
                                    daysOfWeek = AlarmDays.toggleDay(baseMask, bit)
                                },
                                size = pillSize,
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExpressiveChoicePill(
                                label = stringResource(R.string.alarm_repeat_smart_workdays),
                                selected = smartWorkdaysOnly,
                                onClick = {
                                    if (smartWorkdaysOnly) {
                                        smartWorkdaysOnly = false
                                        daysOfWeek = 0
                                    } else {
                                        smartWorkdaysOnly = true
                                        daysOfWeek = AlarmDays.WEEKDAYS
                                    }
                                },
                            )
                            ExpressiveChoicePill(
                                label = stringResource(R.string.alarm_repeat_weekdays),
                                selected = !smartWorkdaysOnly && daysOfWeek == AlarmDays.WEEKDAYS,
                                onClick = {
                                    val isCurrent = !smartWorkdaysOnly && daysOfWeek == AlarmDays.WEEKDAYS
                                    smartWorkdaysOnly = false
                                    daysOfWeek = if (isCurrent) 0 else AlarmDays.WEEKDAYS
                                },
                            )
                            ExpressiveChoicePill(
                                label = stringResource(R.string.alarm_repeat_weekends),
                                selected = !smartWorkdaysOnly && daysOfWeek == AlarmDays.WEEKENDS,
                                onClick = {
                                    val isCurrent = !smartWorkdaysOnly && daysOfWeek == AlarmDays.WEEKENDS
                                    smartWorkdaysOnly = false
                                    daysOfWeek = if (isCurrent) 0 else AlarmDays.WEEKENDS
                                },
                            )
                            ExpressiveChoicePill(
                                label = stringResource(R.string.alarm_repeat_every_day),
                                selected = !smartWorkdaysOnly && daysOfWeek == AlarmDays.EVERY_DAY,
                                onClick = {
                                    val isCurrent = !smartWorkdaysOnly && daysOfWeek == AlarmDays.EVERY_DAY
                                    smartWorkdaysOnly = false
                                    daysOfWeek = if (isCurrent) 0 else AlarmDays.EVERY_DAY
                                },
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = smartWorkdaysOnly,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventAvailable,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.alarm_smart_workdays_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // MD3E Segmented Option Group: Ringtone, Vibrate, Fade-in, Snooze
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // 0/4 Ringtone picker row
                    ExpressiveSegmentedItemSurface(
                        index = 0,
                        count = 4,
                        onClick = { onPickRingtone(alarm.ringtoneUri) },
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.alarm_ringtone),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = ringtoneName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // 1/4 Vibrate toggle (full-row clickable + haptic)
                    ExpressiveSegmentedItemSurface(
                        index = 1,
                        count = 4,
                        onClick = { vibrate = !vibrate },
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = stringResource(R.string.alarm_vibrate),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                            Switch(
                                checked = vibrate,
                                onCheckedChange = { checked ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vibrate = checked
                                },
                            )
                        }
                    }

                    // 2/4 Gentle fade-in toggle (full-row clickable + haptic)
                    ExpressiveSegmentedItemSurface(
                        index = 2,
                        count = 4,
                        onClick = { gentleFadeIn = !gentleFadeIn },
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = stringResource(R.string.alarm_gentle_fade_in),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                            Switch(
                                checked = gentleFadeIn,
                                onCheckedChange = { checked ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    gentleFadeIn = checked
                                },
                            )
                        }
                    }

                    // 3/4 Snooze length pills
                    ExpressiveSegmentedItemSurface(
                        index = 3,
                        count = 4,
                        onClick = null,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = stringResource(R.string.alarm_snooze_duration),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(5, 10, 15).forEach { mins ->
                                    ExpressiveChoicePill(
                                        label = stringResource(R.string.alarm_snooze_minutes, mins),
                                        selected = snoozeMinutes == mins,
                                        onClick = { snoozeMinutes = mins },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
