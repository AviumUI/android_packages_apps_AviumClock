/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ClockActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getLongExtra(ClockActions.EXTRA_ITEM_ID, -1L)
        when (intent.action) {
            ClockActions.ACTION_ALARM_TRIGGER -> {
                ClockController.handleAlarmTrigger(context, itemId)
            }
            ClockActions.ACTION_ALARM_UPCOMING_TRIGGER -> {
                ClockController.handleUpcomingAlarmTrigger(context)
            }
            ClockActions.ACTION_ALARM_DISMISS_UPCOMING -> {
                if (itemId > 0L) ClockController.dismissUpcomingAlarm(context, itemId)
            }
            ClockActions.ACTION_TIMER_TRIGGER -> {
                ClockController.handleTimerTrigger(context, itemId)
            }
            ClockActions.ACTION_ALARM_SNOOZE -> {
                ClockController.snoozeActiveAlarm(context, itemId)
            }
            ClockActions.ACTION_ALARM_DISMISS -> {
                ClockController.dismissActiveAlert(context)
            }
            ClockActions.ACTION_TIMER_EXPIRED_ADD_MINUTE -> {
                ClockController.addMinuteToExpiredTimer(context, itemId)
            }
            ClockActions.ACTION_TIMER_PAUSE -> {
                if (itemId > 0L) ClockController.pauseTimer(context, itemId)
            }
            ClockActions.ACTION_TIMER_RESUME -> {
                if (itemId > 0L) ClockController.resumeTimer(context, itemId)
            }
            ClockActions.ACTION_TIMER_ADD_MINUTE -> {
                if (itemId > 0L) ClockController.addMinuteToTimer(context, itemId)
            }
            ClockActions.ACTION_TIMER_RESET -> {
                if (itemId > 0L) ClockController.resetTimer(context, itemId)
            }
            ClockActions.ACTION_TIMER_DELETE -> {
                if (itemId > 0L) ClockController.deleteTimer(context, itemId)
            }
            ClockActions.ACTION_STOPWATCH_PAUSE -> {
                ClockController.pauseStopwatch(context)
            }
            ClockActions.ACTION_STOPWATCH_RESUME -> {
                ClockController.startOrResumeStopwatch(context)
            }
            ClockActions.ACTION_STOPWATCH_LAP -> {
                ClockController.lapStopwatch(context)
            }
            ClockActions.ACTION_STOPWATCH_RESET -> {
                ClockController.resetStopwatch(context)
            }
        }
    }
}
