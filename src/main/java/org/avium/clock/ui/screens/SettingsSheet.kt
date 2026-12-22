/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui.screens

import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.avium.clock.R
import org.avium.clock.data.ChinaHolidayCache
import org.avium.clock.data.ChinaWorkdayCalendar
import org.avium.clock.data.ClockSettings
import org.avium.clock.data.VolumeButtonAction
import org.avium.clock.system.AlarmRingingService
// Official MD3E SegmentedListItem, TonalToggleButton, LoadingIndicator, LinearWavyProgressIndicator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun SettingsSheet(
    settings: ClockSettings,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    chinaHolidayCache: ChinaHolidayCache,
    isSyncingChinaHolidays: Boolean,
    onUpdateSettings: ((ClockSettings) -> ClockSettings) -> Unit,
    onPickTimerRingtone: (String?) -> Unit,
    onSyncChinaHolidaysNow: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val isNarrow = LocalConfiguration.current.screenWidthDp < 360

    val timerRingtoneName = remember(settings.timerRingtoneUri) {
        when (settings.timerRingtoneUri) {
            null, "" -> context.getString(R.string.settings_timer_sound_default)
            AlarmRingingService.RINGTONE_SILENT_VALUE -> context.getString(R.string.alarm_ringtone_silent)
            else -> runCatching {
                RingtoneManager.getRingtone(context, Uri.parse(settings.timerRingtoneUri))?.getTitle(context)
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.settings_timer_sound_default)
        }
    }

    val coveredYearsText = remember(chinaHolidayCache.syncedYears) {
        ChinaWorkdayCalendar.coveredYears().joinToString("/")
    }
    val holidaySyncStatusText = remember(chinaHolidayCache.lastSyncMillis, coveredYearsText) {
        if (chinaHolidayCache.lastSyncMillis > 0L) {
            val zdt = Instant.ofEpochMilli(chinaHolidayCache.lastSyncMillis).atZone(ZoneId.systemDefault())
            val formatted = zdt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault()))
            context.getString(R.string.settings_holiday_sync_status_synced, formatted, coveredYearsText)
        } else {
            context.getString(R.string.settings_holiday_sync_status_builtin, coveredYearsText)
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val segmentedColors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                )

                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                // Display & Volume Button Controls MD3E SegmentedListItem group
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    SegmentedListItem(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(showAnalogClock = !it.showAnalogClock) }
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = segmentedColors,
                        supportingContent = {
                            Text(
                                text = stringResource(R.string.settings_show_analog_desc),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = settings.showAnalogClock,
                                onCheckedChange = { checked ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUpdateSettings { it.copy(showAnalogClock = checked) }
                                },
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_show_analog),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = segmentedColors,
                        supportingContent = {
                            val volumeActions = listOf(
                                VolumeButtonAction.SNOOZE to stringResource(R.string.settings_volume_action_snooze),
                                VolumeButtonAction.DISMISS to stringResource(R.string.settings_volume_action_dismiss),
                                VolumeButtonAction.VOLUME to stringResource(R.string.settings_volume_action_volume),
                            )
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                volumeActions.forEachIndexed { idx, (action, actionLabel) ->
                                    val shapes = when (idx) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        volumeActions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                    TonalToggleButton(
                                        checked = settings.volumeButtonAction == action,
                                        onCheckedChange = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateSettings { it.copy(volumeButtonAction = action) }
                                        },
                                        shapes = shapes,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = actionLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_volume_button_action),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }

                // Alarm Snooze, Auto-silence & Crescendo MD3E SegmentedListItem group
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                        colors = segmentedColors,
                        supportingContent = {
                            val snoozeList = listOf(5, 10, 15)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                snoozeList.forEachIndexed { idx, mins ->
                                    val shapes = when (idx) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        snoozeList.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                    TonalToggleButton(
                                        checked = settings.defaultSnoozeMinutes == mins,
                                        onCheckedChange = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateSettings { it.copy(defaultSnoozeMinutes = mins) }
                                        },
                                        shapes = shapes,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.alarm_snooze_minutes, mins),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_default_snooze),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }

                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                        colors = segmentedColors,
                        supportingContent = {
                            val silenceList = listOf(5, 10, 15, 30)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                silenceList.forEachIndexed { idx, mins ->
                                    val shapes = when (idx) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        silenceList.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                    TonalToggleButton(
                                        checked = settings.autoSilenceMinutes == mins,
                                        onCheckedChange = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateSettings { it.copy(autoSilenceMinutes = mins) }
                                        },
                                        shapes = shapes,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_auto_silence_value, mins),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_auto_silence),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }

                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                        colors = segmentedColors,
                        supportingContent = {
                            val crescendoList = listOf(0, 5, 10, 20, 30)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                crescendoList.forEachIndexed { idx, secs ->
                                    val shapes = when (idx) {
                                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        crescendoList.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                    TonalToggleButton(
                                        checked = settings.crescendoDurationSec == secs,
                                        onCheckedChange = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateSettings { it.copy(crescendoDurationSec = secs) }
                                        },
                                        shapes = shapes,
                                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = if (secs == 0) {
                                                stringResource(R.string.settings_crescendo_off)
                                            } else {
                                                stringResource(R.string.settings_crescendo_seconds, secs)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_crescendo_duration),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }

                // Timer Sound & Vibration MD3E SegmentedListItem group
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    SegmentedListItem(
                        onClick = { onPickTimerRingtone(settings.timerRingtoneUri) },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = segmentedColors,
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = timerRingtoneName,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_timer_sound),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    SegmentedListItem(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(timerVibrate = !it.timerVibrate) }
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = segmentedColors,
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = stringResource(R.string.settings_timer_vibrate_desc),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = settings.timerVibrate,
                                onCheckedChange = { checked ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUpdateSettings { it.copy(timerVibrate = checked) }
                                },
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_timer_vibrate),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                // Chinese Statutory Holiday Online Sync MD3E SegmentedListItem group
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    SegmentedListItem(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(autoSyncChinaHolidays = !it.autoSyncChinaHolidays) }
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                        colors = segmentedColors,
                        supportingContent = {
                            Text(
                                text = stringResource(R.string.settings_holiday_auto_sync_desc),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = settings.autoSyncChinaHolidays,
                                onCheckedChange = { checked ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUpdateSettings { it.copy(autoSyncChinaHolidays = checked) }
                                },
                            )
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_holiday_auto_sync),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }

                    SegmentedListItem(
                        onClick = onSyncChinaHolidaysNow,
                        enabled = !isSyncingChinaHolidays,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                        colors = segmentedColors,
                        supportingContent = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = holidaySyncStatusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isSyncingChinaHolidays) {
                                    LinearWavyProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            if (isSyncingChinaHolidays) {
                                LoadingIndicator(modifier = Modifier.size(34.dp))
                            } else {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSyncChinaHolidaysNow()
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.settings_holiday_sync_button),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.settings_holiday_sync_now),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                // Live Updates & Exact Alarm Permissions MD3E SegmentedListItem group
                val permItemCount = if (!canScheduleExactAlarms) 2 else 1
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    if (!hasNotificationPermission) {
                        SegmentedListItem(
                            onClick = onRequestNotificationPermission,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = permItemCount),
                            colors = segmentedColors,
                            supportingContent = {
                                Text(
                                    text = stringResource(R.string.settings_live_updates_permission),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            trailingContent = {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRequestNotificationPermission()
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_grant_permission),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.settings_live_updates),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    } else {
                        SegmentedListItem(
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = permItemCount),
                            colors = segmentedColors,
                            supportingContent = {
                                Text(
                                    text = stringResource(R.string.settings_live_updates_active),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.settings_live_updates),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }

                    if (!canScheduleExactAlarms) {
                        SegmentedListItem(
                            onClick = onOpenExactAlarmSettings,
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                supportingContentColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                            ),
                            supportingContent = {
                                Text(
                                    text = stringResource(R.string.settings_exact_alarm_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            trailingContent = {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenExactAlarmSettings()
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_open_settings),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.settings_exact_alarm_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
