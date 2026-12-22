/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.avium.clock.ClockActivity
import org.avium.clock.R
import org.avium.clock.data.AlarmDays
import org.avium.clock.data.AlarmItem
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.ClockTab
import org.avium.clock.data.TimerStatus
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

object AlarmScheduler {

    const val UPCOMING_WINDOW_MS = 2 * 60 * 60_000L

    fun computeUnskippedNextTriggerMillis(
        alarm: AlarmItem,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        if (alarm.snoozedUntilMillis > nowMillis) {
            return alarm.snoozedUntilMillis
        }

        val effectiveNow = if (alarm.lastTriggeredMillis > 0L && nowMillis < alarm.lastTriggeredMillis + 60_000L) {
            maxOf(nowMillis, alarm.lastTriggeredMillis + 60_000L)
        } else {
            nowMillis
        }

        val zone = ZoneId.systemDefault()
        val nowZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(effectiveNow), zone)
        val todayBase = nowZdt
            .withHour(alarm.hour)
            .withMinute(alarm.minute)
            .withSecond(0)
            .withNano(0)

        if (!alarm.isRepeating) {
            val candidate = if (todayBase.toInstant().toEpochMilli() > effectiveNow) {
                todayBase
            } else {
                todayBase.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        for (dayOffset in 0L..7L) {
            val candidate = todayBase.plusDays(dayOffset)
            val bit = AlarmDays.bitFor(candidate.dayOfWeek)
            val candMillis = candidate.toInstant().toEpochMilli()
            if (AlarmDays.isDayEnabled(alarm.daysOfWeek, bit) && candMillis > effectiveNow) {
                return candMillis
            }
        }
        return todayBase.plusDays(1).toInstant().toEpochMilli()
    }

    fun computeNextTriggerMillis(
        alarm: AlarmItem,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long {
        if (alarm.snoozedUntilMillis > nowMillis) {
            return alarm.snoozedUntilMillis
        }

        val effectiveNow = if (alarm.lastTriggeredMillis > 0L && nowMillis < alarm.lastTriggeredMillis + 60_000L) {
            maxOf(nowMillis, alarm.lastTriggeredMillis + 60_000L)
        } else {
            nowMillis
        }

        val zone = ZoneId.systemDefault()
        val nowZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(effectiveNow), zone)
        val todayBase = nowZdt
            .withHour(alarm.hour)
            .withMinute(alarm.minute)
            .withSecond(0)
            .withNano(0)

        if (!alarm.isRepeating) {
            val candidate = if (todayBase.toInstant().toEpochMilli() > effectiveNow) {
                todayBase
            } else {
                todayBase.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        val skipSlot = alarm.skipNextTriggerMillis
        for (dayOffset in 0L..14L) {
            val candidate = todayBase.plusDays(dayOffset)
            val bit = AlarmDays.bitFor(candidate.dayOfWeek)
            val candMillis = candidate.toInstant().toEpochMilli()
            val isSkipped = skipSlot > 0L && abs(candMillis - skipSlot) < 60_000L
            if (AlarmDays.isDayEnabled(alarm.daysOfWeek, bit) &&
                candMillis > effectiveNow &&
                !isSkipped
            ) {
                return candMillis
            }
        }
        return todayBase.plusDays(1).toInstant().toEpochMilli()
    }

    fun findNextAlarmTriggerMillis(
        alarms: List<AlarmItem>,
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<AlarmItem, Long>? {
        return alarms
            .filter { it.enabled }
            .map { it to computeNextTriggerMillis(it, nowMillis) }
            .minByOrNull { it.second }
    }

    fun rescheduleAll(context: Context) {
        val storage = ClockStorage(context)
        rescheduleAlarms(context, storage)
        rescheduleTimers(context, storage)
    }

    fun rescheduleAlarms(context: Context, storage: ClockStorage = ClockStorage(context)) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val nowMillis = System.currentTimeMillis()
        val next = findNextAlarmTriggerMillis(storage.loadAlarms(), nowMillis)

        val triggerIntent = Intent(context, ClockActionReceiver::class.java).apply {
            action = ClockActions.ACTION_ALARM_TRIGGER
            if (next != null) {
                putExtra(ClockActions.EXTRA_ITEM_ID, next.first.id)
            }
        }
        val triggerPi = PendingIntent.getBroadcast(
            context,
            ClockActions.REQ_NEXT_ALARM,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val upcomingIntent = Intent(context, ClockActionReceiver::class.java).apply {
            action = ClockActions.ACTION_ALARM_UPCOMING_TRIGGER
            if (next != null) {
                putExtra(ClockActions.EXTRA_ITEM_ID, next.first.id)
            }
        }
        val upcomingPi = PendingIntent.getBroadcast(
            context,
            ClockActions.REQ_UPCOMING_ALARM,
            upcomingIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (next == null) {
            alarmManager.cancel(triggerPi)
            alarmManager.cancel(upcomingPi)
            ClockNotificationManager.cancelUpcomingAlarmNotification(context)
            return
        }

        val showIntent = Intent(context, ClockActivity::class.java).apply {
            putExtra(ClockActions.EXTRA_OPEN_TAB, ClockTab.ALARM.name)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showPi = PendingIntent.getActivity(
            context,
            ClockActions.REQ_SHOW_CLOCK_ALARMS,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val triggerAtMillis = next.second
        try {
            val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showPi)
            alarmManager.setAlarmClock(info, triggerPi)
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, triggerPi)
        }

        // Schedule or show advance pre-dismiss notification up to 2 hours before trigger
        val upcomingAtMillis = triggerAtMillis - UPCOMING_WINDOW_MS
        if (upcomingAtMillis <= nowMillis && triggerAtMillis > nowMillis + 60_000L) {
            alarmManager.cancel(upcomingPi)
            ClockNotificationManager.postUpcomingAlarmNotification(context, next.first, triggerAtMillis)
        } else if (upcomingAtMillis > nowMillis) {
            ClockNotificationManager.cancelUpcomingAlarmNotification(context)
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, upcomingAtMillis, upcomingPi)
            }
        } else {
            alarmManager.cancel(upcomingPi)
            ClockNotificationManager.cancelUpcomingAlarmNotification(context)
        }
    }

    fun rescheduleTimers(context: Context, storage: ClockStorage = ClockStorage(context)) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val runningTimers = storage.loadTimers()
            .filter { it.status == TimerStatus.RUNNING && it.endElapsedRealtime > 0L }
            .sortedBy { it.endElapsedRealtime }

        val nextTimer = runningTimers.firstOrNull()
        val triggerIntent = Intent(context, ClockActionReceiver::class.java).apply {
            action = ClockActions.ACTION_TIMER_TRIGGER
            if (nextTimer != null) {
                putExtra(ClockActions.EXTRA_ITEM_ID, nextTimer.id)
            }
        }
        val triggerPi = PendingIntent.getBroadcast(
            context,
            ClockActions.REQ_NEXT_TIMER,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (nextTimer == null) {
            alarmManager.cancel(triggerPi)
            return
        }

        val triggerAtElapsed = nextTimer.endElapsedRealtime
        try {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    triggerPi,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    triggerPi,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsed,
                triggerPi,
            )
        }
    }

    fun formatDurationUntil(
        context: Context,
        triggerAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val diffMillis = (triggerAtMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = diffMillis / 60_000L
        if (totalMinutes < 1L) {
            return context.getString(R.string.duration_less_than_min)
        }
        val days = (totalMinutes / (24L * 60L)).toInt()
        val hours = ((totalMinutes % (24L * 60L)) / 60L).toInt()
        val minutes = (totalMinutes % 60L).toInt()
        return when {
            days > 0 && hours > 0 -> context.getString(R.string.duration_days_hours, days, hours)
            days > 0 -> context.getString(R.string.duration_days_only, days)
            hours > 0 && minutes > 0 -> context.getString(R.string.duration_hours_mins, hours, minutes)
            hours > 0 -> context.getString(R.string.duration_hours_only, hours)
            else -> context.getString(R.string.duration_mins_only, minutes)
        }
    }
}
