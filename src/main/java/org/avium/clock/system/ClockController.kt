/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.content.Context
import android.os.SystemClock
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.AlarmItem
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.StopwatchLap
import org.avium.clock.data.StopwatchState
import org.avium.clock.data.TimerStatus

/**
 * Centralized state-mutation controller shared by BroadcastReceivers (notification actions /
 * AlarmManager triggers), AlarmAlertActivity, and ClockViewModel so state, schedules, alert queue,
 * and Live Update notifications always stay strictly synchronized.
 */
object ClockController {

    private fun alertKey(alert: ActiveAlertState): String = "${alert.alertType}:${alert.itemId}"

    private fun activateOrEnqueueAlerts(
        context: Context,
        storage: ClockStorage,
        newAlerts: List<ActiveAlertState>,
    ) {
        if (newAlerts.isEmpty()) return
        val currentActive = storage.loadActiveAlert()
        val currentQueue = storage.loadQueuedAlerts()

        if (currentActive == null) {
            val primary = newAlerts.first()
            val seen = mutableSetOf(alertKey(primary))
            val mergedQueue = (newAlerts.drop(1) + currentQueue).filter { seen.add(alertKey(it)) }
            storage.saveActiveAlert(primary)
            storage.saveQueuedAlerts(mergedQueue)
            AlarmRingingService.start(context)
        } else {
            val seen = mutableSetOf(alertKey(currentActive))
            val mergedQueue = (currentQueue + newAlerts).filter { seen.add(alertKey(it)) }
            storage.saveQueuedAlerts(mergedQueue)
        }
    }

    private fun clearOrPromoteAlert(
        context: Context,
        storage: ClockStorage,
        matchType: String? = null,
        matchItemId: Long? = null,
    ) {
        val active = storage.loadActiveAlert()
        val queue = storage.loadQueuedAlerts()

        if (matchType != null && matchItemId != null) {
            val filteredQueue = queue.filterNot { it.alertType == matchType && it.itemId == matchItemId }
            val activeMatches = active != null && active.alertType == matchType && active.itemId == matchItemId
            if (activeMatches) {
                promoteFromQueueOrStop(context, storage, filteredQueue)
            } else if (filteredQueue.size != queue.size) {
                storage.saveQueuedAlerts(filteredQueue)
            }
        } else {
            promoteFromQueueOrStop(context, storage, queue)
        }
    }

    private fun promoteFromQueueOrStop(
        context: Context,
        storage: ClockStorage,
        remainingQueue: List<ActiveAlertState>,
    ) {
        val next = remainingQueue.firstOrNull()
        if (next != null) {
            storage.saveActiveAlert(next)
            storage.saveQueuedAlerts(remainingQueue.drop(1))
            AlarmRingingService.start(context)
        } else {
            storage.saveActiveAlert(null)
            storage.saveQueuedAlerts(emptyList())
            AlarmRingingService.stop(context)
        }
    }

    fun handleAlarmTrigger(context: Context, hintedAlarmId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val alarms = storage.loadAlarms()

        val dueTriggerById = LinkedHashMap<Long, Long>()
        val dueAlarms = mutableListOf<AlarmItem>()

        for (alarm in alarms) {
            if (!alarm.enabled) continue
            if (alarm.snoozedUntilMillis in 1L..(nowMillis + 5_000L)) {
                dueAlarms.add(alarm)
                dueTriggerById[alarm.id] = alarm.snoozedUntilMillis
                continue
            }
            // Narrow lookback window so adjacent one-shot alarms from previous minutes are never
            // mistakenly disabled, while still allowing brief Doze delivery lag for the hinted alarm.
            val lookbackMillis = if (alarm.id == hintedAlarmId) 120_000L else 30_000L
            val candidate = AlarmScheduler.computeNextTriggerMillis(alarm, nowMillis - lookbackMillis)
            val alreadyTriggeredThisSlot = alarm.lastTriggeredMillis > 0L &&
                candidate <= alarm.lastTriggeredMillis + 59_000L
            if (!alreadyTriggeredThisSlot && candidate <= nowMillis + 5_000L) {
                dueAlarms.add(alarm)
                dueTriggerById[alarm.id] = candidate
            }
        }

        if (dueAlarms.isEmpty()) {
            AlarmScheduler.rescheduleAlarms(context, storage)
            return
        }

        val orderedDue = buildList {
            dueAlarms.firstOrNull { it.id == hintedAlarmId }?.let { add(it) }
            dueAlarms.filterNot { it.id == hintedAlarmId }.forEach { add(it) }
        }

        val updated = alarms.map { alarm ->
            val triggeredSlot = dueTriggerById[alarm.id]
            if (triggeredSlot != null) {
                val clearSkip = alarm.skipNextTriggerMillis > 0L &&
                    alarm.skipNextTriggerMillis <= nowMillis + 60_000L
                alarm.copy(
                    enabled = if (alarm.isRepeating) true else false,
                    snoozedUntilMillis = 0L,
                    skipNextTriggerMillis = if (clearSkip) 0L else alarm.skipNextTriggerMillis,
                    lastTriggeredMillis = maxOf(nowMillis, triggeredSlot),
                )
            } else {
                alarm
            }
        }
        ClockNotificationManager.cancelUpcomingAlarmNotification(context)
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(context, storage)

        val newAlerts = orderedDue.map { alarm ->
            ActiveAlertState(
                alertType = ActiveAlertState.ALERT_TYPE_ALARM,
                itemId = alarm.id,
                label = alarm.label,
                firedAtMillis = nowMillis,
                firedAtElapsedRealtime = nowElapsed,
                snoozeMinutes = alarm.snoozeMinutes,
                vibrate = alarm.vibrate,
                ringtoneUri = alarm.ringtoneUri,
                gentleFadeIn = alarm.gentleFadeIn,
            )
        }
        activateOrEnqueueAlerts(context, storage, newAlerts)
    }

    fun handleUpcomingAlarmTrigger(context: Context) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val next = AlarmScheduler.findNextAlarmTriggerMillis(storage.loadAlarms(), nowMillis)
        if (next != null &&
            next.second > nowMillis + 60_000L &&
            next.second - nowMillis <= AlarmScheduler.UPCOMING_WINDOW_MS + 5 * 60_000L
        ) {
            ClockNotificationManager.postUpcomingAlarmNotification(context, next.first, next.second)
        } else {
            ClockNotificationManager.cancelUpcomingAlarmNotification(context)
        }
    }

    fun dismissUpcomingAlarm(context: Context, alarmId: Long) {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        val updated = storage.loadAlarms().map { alarm ->
            if (alarm.id == alarmId && alarm.enabled) {
                if (alarm.snoozedUntilMillis > nowMillis) {
                    alarm.copy(
                        enabled = if (alarm.isRepeating) true else false,
                        snoozedUntilMillis = 0L,
                    )
                } else if (alarm.isRepeating) {
                    val nextSlot = AlarmScheduler.computeNextTriggerMillis(alarm, nowMillis)
                    alarm.copy(skipNextTriggerMillis = nextSlot, snoozedUntilMillis = 0L)
                } else {
                    alarm.copy(enabled = false, snoozedUntilMillis = 0L)
                }
            } else {
                alarm
            }
        }
        ClockNotificationManager.cancelUpcomingAlarmNotification(context)
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(context, storage)
    }

    fun skipNextAlarmOccurrence(context: Context, alarmId: Long): Long? {
        val storage = ClockStorage(context)
        val nowMillis = System.currentTimeMillis()
        var skippedSlot: Long? = null
        val updated = storage.loadAlarms().map { alarm ->
            if (alarm.id == alarmId && alarm.enabled && alarm.isRepeating) {
                val targetSlot = AlarmScheduler.computeUnskippedNextTriggerMillis(
                    alarm.copy(snoozedUntilMillis = 0L),
                    nowMillis,
                )
                skippedSlot = targetSlot
                alarm.copy(skipNextTriggerMillis = targetSlot, snoozedUntilMillis = 0L)
            } else {
                alarm
            }
        }
        if (skippedSlot != null) {
            storage.saveAlarms(updated)
            AlarmScheduler.rescheduleAlarms(context, storage)
        }
        return skippedSlot
    }

    fun cancelSkipNextAlarmOccurrence(context: Context, alarmId: Long) {
        val storage = ClockStorage(context)
        val updated = storage.loadAlarms().map { alarm ->
            if (alarm.id == alarmId) {
                alarm.copy(skipNextTriggerMillis = 0L)
            } else {
                alarm
            }
        }
        storage.saveAlarms(updated)
        AlarmScheduler.rescheduleAlarms(context, storage)
    }

    fun handleTimerTrigger(context: Context, hintedTimerId: Long) {
        val storage = ClockStorage(context)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val timers = storage.loadTimers()

        val expired = timers.filter { timer ->
            timer.status == TimerStatus.RUNNING &&
                timer.endElapsedRealtime > 0L &&
                (timer.endElapsedRealtime <= nowElapsed + 1_500L ||
                    (timer.id == hintedTimerId && timer.endElapsedRealtime <= nowElapsed + 5_000L))
        }
        if (expired.isEmpty()) {
            AlarmScheduler.rescheduleTimers(context, storage)
            ClockNotificationManager.syncTimerLiveNotification(context, storage)
            return
        }

        val orderedExpired = buildList {
            expired.firstOrNull { it.id == hintedTimerId }?.let { add(it) }
            expired.filterNot { it.id == hintedTimerId }.forEach { add(it) }
        }
        val expiredIds = expired.map { it.id }.toSet()
        val updated = timers.map { timer ->
            if (timer.id in expiredIds) {
                timer.copy(
                    remainingMillis = 0L,
                    endTimeMillis = 0L,
                    endElapsedRealtime = 0L,
                    status = TimerStatus.EXPIRED,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)

        val settings = storage.loadSettings()
        val newAlerts = orderedExpired.map { timer ->
            ActiveAlertState(
                alertType = ActiveAlertState.ALERT_TYPE_TIMER,
                itemId = timer.id,
                label = timer.label,
                firedAtMillis = nowWall,
                firedAtElapsedRealtime = nowElapsed,
                snoozeMinutes = 1,
                vibrate = settings.timerVibrate,
                ringtoneUri = settings.timerRingtoneUri,
                gentleFadeIn = false,
            )
        }
        activateOrEnqueueAlerts(context, storage, newAlerts)
    }

    fun snoozeActiveAlarm(context: Context, alarmIdOverride: Long = -1L): Int {
        val storage = ClockStorage(context)
        val alert = storage.loadActiveAlert()
        // Never allow an alarm snooze call to mutate an alarm when a timer alert is ringing
        if (alarmIdOverride <= 0L && alert?.alertType != ActiveAlertState.ALERT_TYPE_ALARM) {
            return 0
        }
        if (alarmIdOverride > 0L &&
            alert != null &&
            alert.alertType != ActiveAlertState.ALERT_TYPE_ALARM &&
            alert.itemId == alarmIdOverride
        ) {
            return 0
        }

        val settings = storage.loadSettings()
        val targetId = if (alarmIdOverride > 0L) alarmIdOverride else (alert?.itemId ?: -1L)
        val snoozeMinutes = (alert?.snoozeMinutes ?: settings.defaultSnoozeMinutes).coerceIn(1, 60)

        if (targetId > 0L) {
            val nowMillis = System.currentTimeMillis()
            val snoozeUntil = nowMillis + snoozeMinutes * 60_000L
            val updated = storage.loadAlarms().map { alarm ->
                if (alarm.id == targetId) {
                    alarm.copy(
                        enabled = true,
                        snoozedUntilMillis = snoozeUntil,
                        skipNextTriggerMillis = 0L,
                        lastTriggeredMillis = 0L,
                    )
                } else {
                    alarm
                }
            }
            storage.saveAlarms(updated)
        }

        clearOrPromoteAlert(
            context = context,
            storage = storage,
            matchType = ActiveAlertState.ALERT_TYPE_ALARM,
            matchItemId = targetId.takeIf { it > 0L },
        )
        AlarmScheduler.rescheduleAlarms(context, storage)
        return snoozeMinutes
    }

    fun dismissActiveAlert(context: Context) {
        val storage = ClockStorage(context)
        val alert = storage.loadActiveAlert()
        if (alert != null && alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
            val updatedTimers = storage.loadTimers().map { timer ->
                if (timer.id == alert.itemId) {
                    timer.copy(
                        remainingMillis = timer.durationMillis,
                        endTimeMillis = 0L,
                        endElapsedRealtime = 0L,
                        status = TimerStatus.IDLE,
                    )
                } else {
                    timer
                }
            }
            storage.saveTimers(updatedTimers)
        }
        clearOrPromoteAlert(context, storage)
        AlarmScheduler.rescheduleAll(context)
        ClockNotificationManager.syncLiveNotifications(context, storage)
    }

    fun addMinuteToExpiredTimer(context: Context, timerIdOverride: Long = -1L) {
        val storage = ClockStorage(context)
        val alert = storage.loadActiveAlert()
        val targetId = if (timerIdOverride > 0L) {
            timerIdOverride
        } else if (alert?.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
            alert.itemId
        } else {
            -1L
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val extra = 60_000L
        val updatedTimers = storage.loadTimers().map { timer ->
            if (timer.id == targetId) {
                timer.copy(
                    durationMillis = maxOf(timer.durationMillis, extra),
                    remainingMillis = extra,
                    endTimeMillis = nowWall + extra,
                    endElapsedRealtime = nowElapsed + extra,
                    status = TimerStatus.RUNNING,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updatedTimers)
        clearOrPromoteAlert(
            context = context,
            storage = storage,
            matchType = ActiveAlertState.ALERT_TYPE_TIMER,
            matchItemId = targetId.takeIf { it > 0L },
        )
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun pauseTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val nowElapsed = SystemClock.elapsedRealtime()
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId && timer.status == TimerStatus.RUNNING) {
                val remaining = timer.currentRemainingMillis(nowElapsed)
                if (remaining <= 0L) {
                    timer.copy(
                        remainingMillis = 0L,
                        endTimeMillis = 0L,
                        endElapsedRealtime = 0L,
                        status = TimerStatus.EXPIRED,
                    )
                } else {
                    timer.copy(
                        remainingMillis = remaining,
                        endTimeMillis = 0L,
                        endElapsedRealtime = 0L,
                        status = TimerStatus.PAUSED,
                    )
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
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        var restartedFromExpired = false
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId &&
                (timer.status == TimerStatus.PAUSED ||
                    timer.status == TimerStatus.IDLE ||
                    timer.status == TimerStatus.EXPIRED)
            ) {
                if (timer.status == TimerStatus.EXPIRED) {
                    restartedFromExpired = true
                }
                val rem = when (timer.status) {
                    TimerStatus.IDLE, TimerStatus.EXPIRED -> timer.durationMillis.coerceAtLeast(1_000L)
                    else -> timer.remainingMillis.coerceAtLeast(1_000L)
                }
                timer.copy(
                    remainingMillis = rem,
                    endTimeMillis = nowWall + rem,
                    endElapsedRealtime = nowElapsed + rem,
                    status = TimerStatus.RUNNING,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        if (restartedFromExpired) {
            clearOrPromoteAlert(
                context = context,
                storage = storage,
                matchType = ActiveAlertState.ALERT_TYPE_TIMER,
                matchItemId = timerId,
            )
        }
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun addMinuteToTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val extra = 60_000L
        val updated = storage.loadTimers().map { timer ->
            if (timer.id == timerId) {
                when (timer.status) {
                    TimerStatus.RUNNING -> {
                        val currentRem = timer.currentRemainingMillis(nowElapsed)
                        val newRem = currentRem + extra
                        timer.copy(
                            durationMillis = maxOf(timer.durationMillis + extra, newRem),
                            remainingMillis = newRem,
                            endTimeMillis = nowWall + newRem,
                            endElapsedRealtime = nowElapsed + newRem,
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
                            endTimeMillis = nowWall + extra,
                            endElapsedRealtime = nowElapsed + extra,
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
        clearOrPromoteAlert(
            context = context,
            storage = storage,
            matchType = ActiveAlertState.ALERT_TYPE_TIMER,
            matchItemId = timerId,
        )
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
                    endElapsedRealtime = 0L,
                    status = TimerStatus.IDLE,
                )
            } else {
                timer
            }
        }
        storage.saveTimers(updated)
        clearOrPromoteAlert(
            context = context,
            storage = storage,
            matchType = ActiveAlertState.ALERT_TYPE_TIMER,
            matchItemId = timerId,
        )
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun deleteTimer(context: Context, timerId: Long) {
        val storage = ClockStorage(context)
        val updated = storage.loadTimers().filterNot { it.id == timerId }
        storage.saveTimers(updated)
        clearOrPromoteAlert(
            context = context,
            storage = storage,
            matchType = ActiveAlertState.ALERT_TYPE_TIMER,
            matchItemId = timerId,
        )
        AlarmScheduler.rescheduleTimers(context, storage)
        ClockNotificationManager.syncTimerLiveNotification(context, storage)
    }

    fun startOrResumeStopwatch(context: Context) {
        val storage = ClockStorage(context)
        val sw = storage.loadStopwatch()
        if (sw.running) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        storage.saveStopwatch(
            sw.copy(
                running = true,
                startTimeMillis = nowWall,
                startElapsedRealtime = nowElapsed,
            ),
        )
        ClockNotificationManager.syncStopwatchLiveNotification(context, storage)
    }

    fun pauseStopwatch(context: Context) {
        val storage = ClockStorage(context)
        val sw = storage.loadStopwatch()
        if (!sw.running) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsed = sw.currentElapsedMillis(nowElapsed)
        storage.saveStopwatch(
            sw.copy(
                running = false,
                startTimeMillis = 0L,
                startElapsedRealtime = 0L,
                accumulatedMillis = elapsed,
            ),
        )
        ClockNotificationManager.syncStopwatchLiveNotification(context, storage)
    }

    fun lapStopwatch(context: Context) {
        val storage = ClockStorage(context)
        val sw = storage.loadStopwatch()
        if (!sw.running) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val total = sw.currentElapsedMillis(nowElapsed)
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
