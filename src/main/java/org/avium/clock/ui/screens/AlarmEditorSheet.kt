/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.avium.clock.R
import org.avium.clock.data.AlarmDays
import org.avium.clock.data.AlarmItem
import org.avium.clock.system.AlarmRingingService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorSheet(
    alarm: AlarmItem,
    onDismiss: () -> Unit,
    onSave: (AlarmItem) -> Unit,
    onDelete: (Long) -> Unit,
    onPickRingtone: (String?) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val is24Hour = DateFormat.is24HourFormat(context)
    val timePickerState = rememberTimePickerState(
        initialHour = alarm.hour,
        initialMinute = alarm.minute,
        is24Hour = is24Hour,
    )

    var label by remember(alarm.id) { mutableStateOf(alarm.label) }
    var daysOfWeek by remember(alarm.id) { mutableIntStateOf(alarm.daysOfWeek) }
    var vibrate by remember(alarm.id) { mutableStateOf(alarm.vibrate) }
    var gentleFadeIn by remember(alarm.id) { mutableStateOf(alarm.gentleFadeIn) }
    var snoozeMinutes by remember(alarm.id) { mutableIntStateOf(alarm.snoozeMinutes) }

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (alarm.id > 0L) {
                        stringResource(R.string.alarm_edit_title)
                    } else {
                        stringResource(R.string.alarm_new_title)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (alarm.id > 0L) {
                        IconButton(onClick = { onDelete(alarm.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onSave(
                                alarm.copy(
                                    hour = timePickerState.hour,
                                    minute = timePickerState.minute,
                                    label = label.trim(),
                                    daysOfWeek = daysOfWeek,
                                    vibrate = vibrate,
                                    gentleFadeIn = gentleFadeIn,
                                    snoozeMinutes = snoozeMinutes,
                                    enabled = true,
                                ),
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }
                }
            }

            // Expressive M3 TimePicker
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(state = timePickerState)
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

            // Repeat days card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.alarm_repeat_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AlarmDays.ORDERED_BITS.forEach { bit ->
                            val selected = AlarmDays.isDayEnabled(daysOfWeek, bit)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                    )
                                    .clickable { daysOfWeek = AlarmDays.toggleDay(daysOfWeek, bit) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = dayShortLabel(bit),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = daysOfWeek == AlarmDays.WEEKDAYS,
                            onClick = {
                                daysOfWeek = if (daysOfWeek == AlarmDays.WEEKDAYS) 0 else AlarmDays.WEEKDAYS
                            },
                            label = { Text(stringResource(R.string.alarm_repeat_weekdays)) },
                        )
                        FilterChip(
                            selected = daysOfWeek == AlarmDays.WEEKENDS,
                            onClick = {
                                daysOfWeek = if (daysOfWeek == AlarmDays.WEEKENDS) 0 else AlarmDays.WEEKENDS
                            },
                            label = { Text(stringResource(R.string.alarm_repeat_weekends)) },
                        )
                        FilterChip(
                            selected = daysOfWeek == AlarmDays.EVERY_DAY,
                            onClick = {
                                daysOfWeek = if (daysOfWeek == AlarmDays.EVERY_DAY) 0 else AlarmDays.EVERY_DAY
                            },
                            label = { Text(stringResource(R.string.alarm_repeat_every_day)) },
                        )
                    }
                }
            }

            // Ringtone, Vibrate, Fade-in, Snooze options
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Ringtone picker row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPickRingtone(alarm.ringtoneUri) }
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

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Vibrate toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vibrate = !vibrate }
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
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Gentle fade-in toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { gentleFadeIn = !gentleFadeIn }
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
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = gentleFadeIn, onCheckedChange = { gentleFadeIn = it })
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Snooze length pills
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = snoozeMinutes == mins,
                                    onClick = { snoozeMinutes = mins },
                                    label = {
                                        Text(stringResource(R.string.alarm_snooze_minutes, mins))
                                    },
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
