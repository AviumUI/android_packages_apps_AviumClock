/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.content.Context
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.StopwatchLap
import org.avium.clock.data.StopwatchState
import org.avium.clock.data.TimerStatus

/**
 * Centralized state-mutation controller shared by BroadcastReceivers (notification actions /
 * AlarmManager triggers), AlarmAlertActivity, and ClockViewModel so state, schedules, and
 * Live Update notifications always stay strictly synchronized.
 */
object ClockController {

    fun handleAlarmTrigger(context: Context, hintedAlarmId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val alarms = storage.loadAlarms()

        val dueAlarms = alarms.filter { alarm ->
            if (!alarm.enabled) return@filter false
            if (alarm.snoozedUntilMillis in 1L..(nowMillis + 5_000L)) {
                return@filter true
            }
            val lookbackMillis = if (alarm.id == hintedAlarmId) 600_000L else 120_000L
            val candidate = AlarmScheduler.computeNextTriggerMillis(alarm, nowMillis - lookbackMillis)
            candidate <= nowMillis + 5_000L
        }

        val primary = dueAlarms.firstOrNull { it.id == hintedAlarmId } ?: dueAlarms.firstOrNull()
        if (primary == null) {
            AlarmScheduler.rescheduleAlarms(context, storage)
            return
        }

        val dueIds = dueAlarms.map { it.id }.toSet()
        val updated = alarms.map { alarm ->
            if (alarm.id in dueIds) {
                alarm.copy(
                    enabled = if (alarm.isRepeating) true else false,
                    snoozedUntilMillis = 0L,
                )
            } else {
                alarm
            }
        }
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(context, storage)

        val alert = ActiveAlertState(
            alertType = ActiveAlertState.ALERT_TYPE_ALARM,
            itemId = primary.id,
            label = primary.label,
            firedAtMillis = nowMillis,
            snoozeMinutes = primary.snoozeMinutes,
            vibrate = primary.vibrate,
            ringtoneUri = primary.ringtoneUri,
            gentleFadeIn = primary.gentleFadeIn,
        )
        storage.saveActiveAlert(alert)
        AlarmRingingService.start(context)
    }

    fun handleTimerTrigger(context: Context, hintedTimerId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val timers = storage.loadTimers()

        val expired = timers.filter { timer ->
            timer.status == TimerStatus.RUNNING &&
                (timer.endTimeMillis <= nowMillis + 1_500L ||
                    (timer.id == hintedTimerId && timer.endTimeMillis <= nowMillis + 5_000L))
        }
        val primary = expired.firstOrNull { it.id == hintedTimerId } ?: expired.firstOrNull()
        if (primary == null) {
            AlarmScheduler.rescheduleTimers(context, storage)
            ClockNotificationManager.syncTimerLiveNotification(context, storage)
            return
        }

        val expiredIds = expired.map { it.id }.toSet()
        val updated = timers.map { timer ->
            if (timer.id in expiredIds) {
                timer.copy(
                    remainingMillis = 0L,
                    endTimeMillis = 0L,
                    status = TimerStatus.EXPIRED,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)

        val alert = ActiveAlertState(
            alertType = ActiveAlertState.ALERT_TYPE_TIMER,
            itemId = primary.id,
            label = primary.label,
            firedAtMillis = nowMillis,
            snoozeMinutes = 1,
            vibrate = true,
            ringtoneUri = null,
            gentleFadeIn = false,
        )
        storage.saveActiveAlert(alert)
        AlarmRingingService.start(context)
    }

    fun snoozeActiveAlarm(context: Context, alarmIdOverride: Long = -1L): Int {
        val storage = ClockStorage(context)
        val alert = storage.loadActiveAlert()
        val settings = storage.loadSettings()
        val targetId = if (alarmIdOverride > 0L) alarmIdOverride else (alert?.itemId ?: -1L)
        val snoozeMinutes = (alert?.snoozeMinutes ?: settings.defaultSnoozeMinutes).coerceIn(1, 60)

        if (targetId > 0L) {
            val nowMillis = System.currentTimeMillis()
            val snoozeUntil = nowMillis + snoozeMinutes * 60_000L
            val updated = storage.loadAlarms().map { alarm ->
                if (alarm.id == targetId) {
                    alarm.copy(enabled = true, snoozedUntilMillis = snoozeUntil)
                } else {
                    alarm
                }
            }
            storage.saveAlarms(updated)
        }

        storage.saveActiveAlert(null)
        AlarmRingingService.stop(context)
        AlarmScheduler.rescheduleAlarms(context, storage)
        return snoozeMinutes
    }

    fun dismissActiveAlert(context: Context) {
        val storage = ClockStorage(context)
        val alert = storage.loadActiveAlert()
        if (alert != null && alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
            val updatedTimers = storage.loadTimers().map { timer ->
                if (timer.id == alert.itemId || timer.status == TimerStatus.EXPIRED) {
                    timer.copy(
                        remainingMillis = timer.durationMillis,
                        endTimeMillis = 0L,
                        status = TimerStatus.IDLE,
                    )
                } else {
                    timer
                }
            }
            storage.saveTimers(updatedTimers)
        }
        storage.saveActiveAlert(null)
        AlarmRingingService.stop(context)
        AlarmScheduler.rescheduleAll(context)
        ClockNotificationManager.syncLiveNotifications(context, storage)
    }

    fun addMinuteToExpiredTimer(context: Context, timerIdOverride: Long = -1L) {
        val storage = ClockStorage(context)
        val alert = storage.loadActiveAlert()
        val targetId = if (timerIdOverride > 0L) timerIdOverride else (alert?.itemId ?: -1L)
        val nowMillis = System.currentTimeMillis()
        val updatedTimers = storage.loadTimers().map { timer ->
            if (timer.id == targetId) {
                val extra = 60_000L
                timer.copy(
                    durationMillis = maxOf(timer.durationMillis, extra),
                    remainingMillis = extra,
                    endTimeMillis = nowMillis + extra,
                    status = TimerStatus.RUNNING,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updatedTimers)
        storage.saveActiveAlert(null)
        AlarmRingingService.stop(context)
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun pauseTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId && timer.status == TimerStatus.RUNNING) {
                val remaining = timer.currentRemainingMillis(nowMillis)
                if (remaining <= 0L) {
                    timer.copy(remainingMillis = 0L, endTimeMillis = 0L, status = TimerStatus.EXPIRED)
                } else {
                    timer.copy(remainingMillis = remaining, endTimeMillis = 0L, status = TimerStatus.PAUSED)
                }
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun resumeTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId &&
                (timer.status == TimerStatus.PAUSED || timer.status == TimerStatus.IDLE)
            ) {
                val rem = if (timer.status == TimerStatus.IDLE) {
                    timer.durationMillis
                } else {
                    timer.remainingMillis.coerceAtLeast(1000L)
                }
                timer.copy(
                    remainingMillis = rem,
                    endTimeMillis = nowMillis + rem,
                    status = TimerStatus.RUNNING,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun addMinuteToTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val extra = 60_000L
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId) {
                when (timer.status) {
                    TimerStatus.RUNNING -> {
                        val newEnd = timer.endTimeMillis + extra
                        val newRem = (newEnd - nowMillis).coerceAtLeast(extra)
                        timer.copy(
                            durationMillis = maxOf(timer.durationMillis + extra, newRem),
                            remainingMillis = newRem,
                            endTimeMillis = newEnd,
                        )
                    }
                    TimerStatus.PAUSED -> {
                        val newRem = timer.remainingMillis + extra
                        timer.copy(
                            durationMillis = maxOf(timer.durationMillis + extra, newRem),
                            remainingMillis = newRem,
                        )
                    }
                    TimerStatus.EXPIRED -> {
                        timer.copy(
                            durationMillis = maxOf(timer.durationMillis, extra),
                            remainingMillis = extra,
                            endTimeMillis = nowMillis + extra,
                            status = TimerStatus.RUNNING,
                        )
                    }
                    TimerStatus.IDLE -> {
                        val newDur = timer.durationMillis + extra
                        timer.copy(durationMillis = newDur, remainingMillis = newDur)
                    }
                }
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        val activeAlert = storage.loadActiveAlert()
        if (activeAlert != null &&
            activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER &&
            activeAlert.itemId == timerId
        ) {
            storage.saveActiveAlert(null)
            AlarmRingingService.stop(context)
        }
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun resetTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId) {
                timer.copy(
                    remainingMillis = timer.durationMillis,
                    endTimeMillis = 0L,
                    status = TimerStatus.IDLE,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        val activeAlert = storage.loadActiveAlert()
        if (activeAlert != null &&
            activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER &&
            activeAlert.itemId == timerId
        ) {
            storage.saveActiveAlert(null)
            AlarmRingingService.stop(context)
        }
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun deleteTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val updated = storage.loadTimers().filterNot { it.id == timerId }
        storage.saveTimers(updated)
        val activeAlert = storage.loadActiveAlert()
        if (activeAlert != null &&
            activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER &&
            activeAlert.itemId == timerId
        ) {
            storage.saveActiveAlert(null)
            AlarmRingingService.stop(context)
        }
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun startOrResumeStopwatch(context: Context) {
        val storage = ClockStorage(context)
        val sw = storage.loadStopwatch()
        if (sw.running) return
        val nowMillis = System.currentTimeMillis()
        storage.saveStopwatch(sw.copy(running = true, startTimeMillis = nowMillis))
        ClockNotificationManager.syncStopwatchLiveNotification(context, storage)
    }

    fun pauseStopwatch(context: Context) {
        val storage = ClockStorage(context)
        val sw = storage.loadStopwatch()
        if (!sw.running) return
        val nowMillis = System.currentTimeMillis()
        val elapsed = sw.currentElapsedMillis(nowMillis)
        storage.saveStopwatch(
            sw.copy(running = false, startTimeMillis = 0L, accumulatedMillis = elapsed),
        )
        ClockNotificationManager.syncStopwatchLiveNotification(context, storage)
    }

    fun lapStopwatch(context: Context) {
        val storage = ClockStorage(context)
        val sw = storage.loadStopwatch()
        if (!sw.running) return
        val nowMillis = System.currentTimeMillis()
        val total = sw.currentElapsedMillis(nowMillis)
        val previousTotal = sw.laps.firstOrNull()?.totalMillis ?: 0L
        val lapDuration = (total - previousTotal).coerceAtLeast(0L)
        val nextIndex = sw.laps.size + 1
        val newLap = StopwatchLap(
            index = nextIndex,
            lapDurationMillis = lapDuration,
            totalMillis = total,
        )
        storage.saveStopwatch(sw.copy(laps = listOf(newLap) + sw.laps))
        ClockNotificationManager.syncStopwatchLiveNotification(context, storage)
    }

    fun resetStopwatch(context: Context) {
        val storage = ClockStorage(context)
        storage.saveStopwatch(StopwatchState())
        ClockNotificationManager.syncStopwatchLiveNotification(context, storage)
    }
}
