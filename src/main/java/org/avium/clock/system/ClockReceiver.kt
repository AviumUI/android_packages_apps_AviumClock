/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.TimerStatus

class ClockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            -> {
                val storage = ClockStorage(context)
                if (storage.loadActiveAlert() != null) {
                    storage.saveActiveAlert(null)
                }
                val nowMillis = System.currentTimeMillis()
                val timers = storage.loadTimers()
                var timersChanged = false
                val cleanedTimers = timers.map { timer ->
                    if (timer.status == TimerStatus.RUNNING &&
                        timer.endTimeMillis > 0L &&
                        timer.endTimeMillis < nowMillis - STALE_BOOT_TIMER_WINDOW_MS
                    ) {
                        timersChanged = true
                        timer.copy(
                            remainingMillis = timer.durationMillis,
                            endTimeMillis = 0L,
                            status = TimerStatus.IDLE,
                        )
                    } else {
                        timer
                    }
                }
                if (timersChanged) {
                    storage.saveTimers(cleanedTimers)
                }
                AlarmScheduler.rescheduleAll(context)
                ClockNotificationManager.syncLiveNotifications(context, storage)
            }
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> {
                AlarmScheduler.rescheduleAll(context)
                ClockNotificationManager.syncLiveNotifications(context)
            }
        }
    }

    companion object {
        private const val STALE_BOOT_TIMER_WINDOW_MS = 5 * 60_000L
    }
}
