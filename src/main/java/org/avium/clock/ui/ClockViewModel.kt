/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.ui

import android.app.AlarmManager
import android.app.Application
import android.widget.Toast
import android.content.Intent
import android.media.AudioManager
import android.os.SystemClock
import android.provider.AlarmClock
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.avium.clock.R
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.AlarmDays
import org.avium.clock.data.AlarmItem
import org.avium.clock.data.ChinaHolidayCache
import org.avium.clock.data.ClockSettings
import org.avium.clock.data.ClockStateBus
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.ClockTab
import org.avium.clock.data.StopwatchState
import org.avium.clock.data.TimerItem
import org.avium.clock.data.TimerStatus
import org.avium.clock.system.AlarmRingingService
import org.avium.clock.system.AlarmScheduler
import org.avium.clock.system.ClockActions
import org.avium.clock.system.ClockController
import org.avium.clock.system.ClockNotificationManager
import java.time.LocalTime
import java.util.Calendar

data class ClockUiState(
    val selectedTab: ClockTab = ClockTab.ALARM,
    val alarms: List<AlarmItem> = emptyList(),
    val savedCityIds: List<String> = emptyList(),
    val timers: List<TimerItem> = emptyList(),
    val stopwatch: StopwatchState = StopwatchState(),
    val settings: ClockSettings = ClockSettings(),
    val activeAlert: ActiveAlertState? = null,
    val queuedAlertCount: Int = 0,
    val nextAlarmTriggerMillis: Long? = null,
    val editingAlarm: AlarmItem? = null,
    val showAlarmEditor: Boolean = false,
    val showCityPicker: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showTimerCreatorSheet: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val chinaHolidayCache: ChinaHolidayCache = ChinaHolidayCache(),
    val isSyncingChinaHolidays: Boolean = false,
    val snackbarMessage: String? = null,
    val snackbarActionLabel: String? = null,
    val snackbarNonce: Long = 0L,
)

class ClockViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = ClockStorage(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(ClockUiState())
    val uiState: StateFlow<ClockUiState> = _uiState.asStateFlow()

    private var lastDeletedAlarm: AlarmItem? = null

    init {
        ClockNotificationManager.ensureChannels(appContext)
        reloadFromStorage()
        maybeAutoSyncChinaHolidays()
        scope.launch {
            ClockStateBus.revision.collect {
                reloadFromStorage()
            }
        }
    }

    fun reloadFromStorage() {
        val alarms = storage.loadAlarms()
        val nextAlarm = AlarmScheduler.findNextAlarmTriggerMillis(alarms)?.second
        _uiState.update { state ->
            state.copy(
                alarms = alarms,
                savedCityIds = storage.loadCityIds(),
                timers = storage.loadTimers(),
                stopwatch = storage.loadStopwatch(),
                settings = storage.loadSettings(),
                activeAlert = storage.loadActiveAlert(),
                queuedAlertCount = storage.loadQueuedAlerts().size,
                nextAlarmTriggerMillis = nextAlarm,
                hasNotificationPermission = ClockNotificationManager.hasNotificationPermission(appContext),
                canScheduleExactAlarms = checkCanScheduleExactAlarms(),
                chinaHolidayCache = storage.loadChinaHolidayCache(),
            )
        }
    }

    private fun checkCanScheduleExactAlarms(): Boolean {
        val am = appContext.getSystemService(AlarmManager::class.java)
        return am?.canScheduleExactAlarms() ?: true
    }

    fun onPermissionsChanged() {
        val granted = ClockNotificationManager.hasNotificationPermission(appContext)
        val canExact = checkCanScheduleExactAlarms()
        _uiState.update {
            it.copy(
                hasNotificationPermission = granted,
                canScheduleExactAlarms = canExact,
            )
        }
        if (granted) {
            ClockNotificationManager.syncLiveNotifications(appContext, storage)
        }
        if (canExact) {
            AlarmScheduler.rescheduleAll(appContext)
        }
    }

    fun onNotificationPermissionChanged() {
        onPermissionsChanged()
    }

    private fun maybeAutoSyncChinaHolidays() {
        val settings = storage.loadSettings()
        if (!settings.autoSyncChinaHolidays) return
        val lastSync = storage.lastChinaHolidaysSyncMillis()
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        if (lastSync <= 0L || System.currentTimeMillis() - lastSync > sevenDaysMs) {
            syncChinaHolidaysNow(showFeedback = false)
        }
    }

    fun syncChinaHolidaysNow(showFeedback: Boolean = true) {
        if (_uiState.value.isSyncingChinaHolidays) return
        _uiState.update { it.copy(isSyncingChinaHolidays = true) }
        scope.launch {
            val result = AlarmScheduler.syncChinaHolidaysOnline(appContext)
            _uiState.update { it.copy(isSyncingChinaHolidays = false) }
            reloadFromStorage()
            if (showFeedback) {
                val toastMsg = if (result.success) {
                    val yearsText = result.syncedYears.joinToString("/")
                    appContext.getString(R.string.settings_holiday_sync_success, yearsText)
                } else {
                    appContext.getString(R.string.settings_holiday_sync_failed)
                }
                Toast.makeText(appContext, toastMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun selectTab(tab: ClockTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun showMessage(message: String) {
        emitSnackbar(message = message, actionLabel = null)
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, snackbarActionLabel = null) }
    }

    private fun emitSnackbar(message: String?, actionLabel: String? = null) {
        if (message.isNullOrBlank()) return
        _uiState.update {
            it.copy(
                snackbarMessage = message,
                snackbarActionLabel = actionLabel,
                snackbarNonce = it.snackbarNonce + 1L,
            )
        }
    }

    private fun checkAlarmAudibilityWarning(alarm: AlarmItem): String? {
        val isSilent = alarm.ringtoneUri == AlarmRingingService.RINGTONE_SILENT_VALUE
        if (isSilent && !alarm.vibrate) {
            return appContext.getString(R.string.alarm_silent_no_vibrate_warning)
        }
        if (!isSilent) {
            val am = appContext.getSystemService(AudioManager::class.java)
            if (am != null && am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
                return appContext.getString(R.string.alarm_volume_zero_warning)
            }
        }
        return null
    }

    private fun buildAlarmEnabledFeedback(alarm: AlarmItem): String {
        val trigger = AlarmScheduler.computeNextTriggerMillis(alarm)
        val rel = AlarmScheduler.formatDurationUntil(appContext, trigger)
        val base = appContext.getString(R.string.alarm_saved_toast, rel)
        val warning = checkAlarmAudibilityWarning(alarm)
        return if (warning != null) "$base · $warning" else base
    }

    // ---- Alarms ----

    fun openNewAlarmEditor() {
        val now = LocalTime.now().plusMinutes(1)
        val settings = storage.loadSettings()
        val draft = AlarmItem(
            id = 0L,
            hour = now.hour,
            minute = now.minute,
            enabled = true,
            daysOfWeek = 0,
            label = "",
            vibrate = true,
            ringtoneUri = null,
            snoozeMinutes = settings.defaultSnoozeMinutes,
            gentleFadeIn = true,
        )
        _uiState.update { it.copy(editingAlarm = draft, showAlarmEditor = true) }
    }

    fun openEditAlarm(alarm: AlarmItem) {
        _uiState.update { it.copy(editingAlarm = alarm, showAlarmEditor = true) }
    }

    fun dismissAlarmEditor() {
        _uiState.update { it.copy(showAlarmEditor = false, editingAlarm = null) }
    }

    fun updateEditingAlarmRingtone(ringtoneUri: String?) {
        _uiState.update { state ->
            val current = state.editingAlarm ?: return@update state
            state.copy(editingAlarm = current.copy(ringtoneUri = ringtoneUri))
        }
    }

    fun saveAlarm(alarm: AlarmItem) {
        val existing = storage.loadAlarms()
        val finalAlarm = if (alarm.id <= 0L) {
            alarm.copy(
                id = storage.nextAlarmId(),
                enabled = true,
                snoozedUntilMillis = 0L,
                skipNextTriggerMillis = 0L,
                lastTriggeredMillis = 0L,
            )
        } else {
            alarm.copy(
                snoozedUntilMillis = 0L,
                skipNextTriggerMillis = 0L,
                lastTriggeredMillis = 0L,
            )
        }
        val updated = if (existing.any { it.id == finalAlarm.id }) {
            existing.map { if (it.id == finalAlarm.id) finalAlarm else it }
        } else {
            existing + finalAlarm
        }
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(appContext, storage)
        if (finalAlarm.enabled && finalAlarm.smartWorkdaysOnly &&
            storage.lastChinaHolidaysSyncMillis() <= 0L &&
            storage.loadSettings().autoSyncChinaHolidays
        ) {
            syncChinaHolidaysNow(showFeedback = false)
        }

        val message = if (finalAlarm.enabled) buildAlarmEnabledFeedback(finalAlarm) else null
        _uiState.update {
            it.copy(
                showAlarmEditor = false,
                editingAlarm = null,
                snackbarMessage = message ?: it.snackbarMessage,
                snackbarActionLabel = if (message != null) null else it.snackbarActionLabel,
                snackbarNonce = if (message != null) it.snackbarNonce + 1L else it.snackbarNonce,
            )
        }
    }

    fun toggleAlarmEnabled(alarmId: Long, enabled: Boolean) {
        val alarms = storage.loadAlarms()
        var toggled: AlarmItem? = null
        val updated = alarms.map { alarm ->
            if (alarm.id == alarmId) {
                val next = alarm.copy(
                    enabled = enabled,
                    snoozedUntilMillis = 0L,
                    skipNextTriggerMillis = 0L,
                    lastTriggeredMillis = 0L,
                )
                toggled = next
                next
            } else {
                alarm
            }
        }
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(appContext, storage)

        val enabledAlarm = toggled
        if (enabled && enabledAlarm != null) {
            if (enabledAlarm.smartWorkdaysOnly &&
                storage.lastChinaHolidaysSyncMillis() <= 0L &&
                storage.loadSettings().autoSyncChinaHolidays
            ) {
                syncChinaHolidaysNow(showFeedback = false)
            }
            emitSnackbar(buildAlarmEnabledFeedback(enabledAlarm))
        }
    }

    fun toggleAlarmDay(alarmId: Long, dayBit: Int) {
        val updated = storage.loadAlarms().map { alarm ->
            if (alarm.id == alarmId) {
                val baseMask = if (alarm.smartWorkdaysOnly && alarm.daysOfWeek == 0) {
                    AlarmDays.WEEKDAYS
                } else {
                    alarm.daysOfWeek
                }
                alarm.copy(
                    daysOfWeek = AlarmDays.toggleDay(baseMask, dayBit),
                    smartWorkdaysOnly = false,
                    snoozedUntilMillis = 0L,
                    skipNextTriggerMillis = 0L,
                    lastTriggeredMillis = 0L,
                )
            } else {
                alarm
            }
        }
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(appContext, storage)
    }

    fun skipNextAlarmOccurrence(alarmId: Long) {
        val skipped = ClockController.skipNextAlarmOccurrence(appContext, alarmId)
        if (skipped != null) {
            emitSnackbar(appContext.getString(R.string.alarm_skipped_toast))
        }
    }

    fun cancelSkipNextAlarmOccurrence(alarmId: Long) {
        ClockController.cancelSkipNextAlarmOccurrence(appContext, alarmId)
        emitSnackbar(appContext.getString(R.string.alarm_skip_cancelled_toast))
    }

    fun deleteAlarm(alarmId: Long) {
        val current = storage.loadAlarms()
        val target = current.firstOrNull { it.id == alarmId }
        lastDeletedAlarm = target
        val updated = current.filterNot { it.id == alarmId }
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(appContext, storage)
        _uiState.update {
            it.copy(
                showAlarmEditor = false,
                editingAlarm = null,
                snackbarMessage = appContext.getString(R.string.alarm_deleted_toast),
                snackbarActionLabel = if (target != null) appContext.getString(R.string.action_undo) else null,
                snackbarNonce = it.snackbarNonce + 1L,
            )
        }
    }

    fun undoDeleteAlarm() {
        val restored = lastDeletedAlarm ?: return
        lastDeletedAlarm = null
        val current = storage.loadAlarms()
        if (current.none { it.id == restored.id }) {
            storage.saveAlarms(current + restored)
            AlarmScheduler.rescheduleAlarms(appContext, storage)
        }
    }

    // ---- World Clock ----

    fun openCityPicker() {
        _uiState.update { it.copy(showCityPicker = true) }
    }

    fun dismissCityPicker() {
        _uiState.update { it.copy(showCityPicker = false) }
    }

    fun toggleCity(cityId: String) {
        val current = storage.loadCityIds()
        if (cityId in current) {
            storage.saveCityIds(current.filterNot { it == cityId })
        } else {
            storage.saveCityIds(current + cityId)
        }
    }

    fun removeCity(cityId: String) {
        val updated = storage.loadCityIds().filterNot { it == cityId }
        storage.saveCityIds(updated)
    }

    fun moveWorldCity(cityId: String, delta: Int) {
        storage.moveCity(cityId, delta)
    }

    fun pinWorldCityToTop(cityId: String) {
        storage.pinCityToTop(cityId)
    }

    // ---- Timers ----

    fun openTimerCreatorSheet() {
        _uiState.update { it.copy(showTimerCreatorSheet = true) }
    }

    fun dismissTimerCreatorSheet() {
        _uiState.update { it.copy(showTimerCreatorSheet = false) }
    }

    fun createAndStartTimer(durationMillis: Long, label: String = "") {
        if (durationMillis <= 0L) return
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val item = TimerItem(
            id = storage.nextTimerId(),
            label = label.trim(),
            durationMillis = durationMillis,
            remainingMillis = durationMillis,
            endTimeMillis = nowWall + durationMillis,
            endElapsedRealtime = nowElapsed + durationMillis,
            status = TimerStatus.RUNNING,
        )
        storage.saveTimers(listOf(item) + storage.loadTimers())
        AlarmScheduler.rescheduleTimers(appContext, storage)
        ClockNotificationManager.syncTimerLiveNotification(appContext, storage)
        _uiState.update { it.copy(showTimerCreatorSheet = false) }
    }

    fun pauseTimer(timerId: Long) = ClockController.pauseTimer(appContext, timerId)

    fun resumeTimer(timerId: Long) = ClockController.resumeTimer(appContext, timerId)

    fun addMinuteToTimer(timerId: Long) = ClockController.addMinuteToTimer(appContext, timerId)

    fun resetTimer(timerId: Long) = ClockController.resetTimer(appContext, timerId)

    fun deleteTimer(timerId: Long) = ClockController.deleteTimer(appContext, timerId)

    fun renameTimer(timerId: Long, newLabel: String) {
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId) timer.copy(label = newLabel.trim()) else timer
        }
        storage.saveTimers(updated)
        ClockNotificationManager.syncTimerLiveNotification(appContext, storage)
    }

    // ---- Stopwatch ----

    fun toggleStopwatch() {
        val sw = storage.loadStopwatch()
        if (sw.running) {
            ClockController.pauseStopwatch(appContext)
        } else {
            ClockController.startOrResumeStopwatch(appContext)
        }
    }

    fun lapStopwatch() = ClockController.lapStopwatch(appContext)

    fun resetStopwatch() = ClockController.resetStopwatch(appContext)

    // ---- Active Alert ----

    fun dismissActiveAlert() = ClockController.dismissActiveAlert(appContext)

    fun snoozeActiveAlarm() {
        val mins = ClockController.snoozeActiveAlarm(appContext)
        if (mins > 0) {
            emitSnackbar(appContext.getString(R.string.alarm_snoozed_toast, mins))
        }
    }

    fun snoozeOrAddMinuteActiveAlert() {
        val active = storage.loadActiveAlert() ?: return
        if (active.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
            ClockController.addMinuteToExpiredTimer(appContext, active.itemId)
        } else {
            snoozeActiveAlarm()
        }
    }

    // ---- Settings ----

    fun openSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = true) }
    }

    fun dismissSettingsSheet() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    fun updateSettings(transform: (ClockSettings) -> ClockSettings) {
        val next = transform(storage.loadSettings())
        storage.saveSettings(next)
    }

    fun updateTimerRingtone(ringtoneUri: String?) {
        updateSettings { it.copy(timerRingtoneUri = ringtoneUri) }
    }

    // ---- System AlarmClock Intents ----

    fun handleIncomingIntent(intent: Intent?): Boolean {
        if (intent == null) return false

        val tabExtra = intent.getStringExtra(ClockActions.EXTRA_OPEN_TAB)
        if (!tabExtra.isNullOrBlank()) {
            runCatching { ClockTab.valueOf(tabExtra) }.getOrNull()?.let { selectTab(it) }
        }

        val skipUi = intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)
        when (intent.action) {
            AlarmClock.ACTION_SHOW_ALARMS -> {
                selectTab(ClockTab.ALARM)
            }
            AlarmClock.ACTION_SHOW_TIMERS -> {
                selectTab(ClockTab.TIMER)
            }
            AlarmClock.ACTION_SET_ALARM -> {
                selectTab(ClockTab.ALARM)
                val hour = intent.getIntExtra(AlarmClock.EXTRA_HOUR, -1)
                val minute = intent.getIntExtra(AlarmClock.EXTRA_MINUTES, 0)
                val message = intent.getStringExtra(AlarmClock.EXTRA_MESSAGE).orEmpty()
                val vibrate = intent.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, true)
                val ringtoneExtra = intent.getStringExtra(AlarmClock.EXTRA_RINGTONE)
                val ringtoneUri = when (ringtoneExtra) {
                    AlarmClock.VALUE_RINGTONE_SILENT -> AlarmRingingService.RINGTONE_SILENT_VALUE
                    null, "" -> null
                    else -> ringtoneExtra
                }
                val daysList = intent.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS)
                var daysMask = 0
                daysList?.forEach { calDay ->
                    daysMask = daysMask or calendarDayToBit(calDay)
                }
                val settings = storage.loadSettings()
                if (hour in 0..23 && minute in 0..59) {
                    val draft = AlarmItem(
                        id = 0L,
                        hour = hour,
                        minute = minute,
                        enabled = true,
                        daysOfWeek = daysMask,
                        label = message,
                        vibrate = vibrate,
                        ringtoneUri = ringtoneUri,
                        snoozeMinutes = settings.defaultSnoozeMinutes,
                        gentleFadeIn = true,
                    )
                    if (skipUi) {
                        saveAlarm(draft)
                        return true
                    } else {
                        _uiState.update { it.copy(editingAlarm = draft, showAlarmEditor = true) }
                    }
                } else {
                    openNewAlarmEditor()
                }
            }
            AlarmClock.ACTION_SET_TIMER -> {
                selectTab(ClockTab.TIMER)
                val lengthSec = intent.getIntExtra(AlarmClock.EXTRA_LENGTH, 0)
                val message = intent.getStringExtra(AlarmClock.EXTRA_MESSAGE).orEmpty()
                if (lengthSec > 0) {
                    createAndStartTimer(lengthSec * 1000L, message)
                    if (skipUi) return true
                } else if (storage.loadTimers().isNotEmpty()) {
                    openTimerCreatorSheet()
                }
            }
            AlarmClock.ACTION_DISMISS_ALARM -> {
                val activeAlert = storage.loadActiveAlert()
                if (activeAlert != null && activeAlert.alertType == ActiveAlertState.ALERT_TYPE_ALARM) {
                    dismissActiveAlert()
                    if (skipUi) return true
                }
                selectTab(ClockTab.ALARM)
            }
            AlarmClock.ACTION_DISMISS_TIMER -> {
                val activeAlert = storage.loadActiveAlert()
                if (activeAlert != null && activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
                    dismissActiveAlert()
                    if (skipUi) return true
                } else {
                    val message = intent.getStringExtra(AlarmClock.EXTRA_MESSAGE)?.trim().orEmpty()
                    val activeTimers = storage.loadTimers().filter { it.status != TimerStatus.IDLE }
                    val target = if (message.isNotEmpty()) {
                        activeTimers.firstOrNull { it.label.equals(message, ignoreCase = true) }
                            ?: activeTimers.firstOrNull()
                    } else {
                        activeTimers.firstOrNull()
                    }
                    if (target != null) {
                        resetTimer(target.id)
                        if (skipUi) return true
                    }
                }
                selectTab(ClockTab.TIMER)
            }
            AlarmClock.ACTION_SNOOZE_ALARM -> {
                val activeAlert = storage.loadActiveAlert()
                if (activeAlert != null && activeAlert.alertType == ActiveAlertState.ALERT_TYPE_ALARM) {
                    snoozeActiveAlarm()
                    if (skipUi) return true
                } else if (activeAlert != null && activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
                    ClockController.addMinuteToExpiredTimer(appContext, activeAlert.itemId)
                    if (skipUi) return true
                }
                selectTab(ClockTab.ALARM)
            }
        }
        return false
    }

    private fun calendarDayToBit(calendarDay: Int): Int = when (calendarDay) {
        Calendar.SUNDAY -> AlarmDays.SUN
        Calendar.MONDAY -> AlarmDays.MON
        Calendar.TUESDAY -> AlarmDays.TUE
        Calendar.WEDNESDAY -> AlarmDays.WED
        Calendar.THURSDAY -> AlarmDays.THU
        Calendar.FRIDAY -> AlarmDays.FRI
        Calendar.SATURDAY -> AlarmDays.SAT
        else -> 0
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }
}
