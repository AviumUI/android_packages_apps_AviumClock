/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

object ClockActions {
    const val ACTION_ALARM_TRIGGER = "org.avium.clock.action.ALARM_TRIGGER"
    const val ACTION_ALARM_UPCOMING_TRIGGER = "org.avium.clock.action.ALARM_UPCOMING_TRIGGER"
    const val ACTION_ALARM_DISMISS_UPCOMING = "org.avium.clock.action.ALARM_DISMISS_UPCOMING"
    const val ACTION_TIMER_TRIGGER = "org.avium.clock.action.TIMER_TRIGGER"

    const val ACTION_ALARM_SNOOZE = "org.avium.clock.action.ALARM_SNOOZE"
    const val ACTION_ALARM_DISMISS = "org.avium.clock.action.ALARM_DISMISS"
    const val ACTION_TIMER_EXPIRED_ADD_MINUTE = "org.avium.clock.action.TIMER_EXPIRED_ADD_MINUTE"

    const val ACTION_TIMER_PAUSE = "org.avium.clock.action.TIMER_PAUSE"
    const val ACTION_TIMER_RESUME = "org.avium.clock.action.TIMER_RESUME"
    const val ACTION_TIMER_ADD_MINUTE = "org.avium.clock.action.TIMER_ADD_MINUTE"
    const val ACTION_TIMER_RESET = "org.avium.clock.action.TIMER_RESET"
    const val ACTION_TIMER_DELETE = "org.avium.clock.action.TIMER_DELETE"

    const val ACTION_STOPWATCH_PAUSE = "org.avium.clock.action.STOPWATCH_PAUSE"
    const val ACTION_STOPWATCH_RESUME = "org.avium.clock.action.STOPWATCH_RESUME"
    const val ACTION_STOPWATCH_LAP = "org.avium.clock.action.STOPWATCH_LAP"
    const val ACTION_STOPWATCH_RESET = "org.avium.clock.action.STOPWATCH_RESET"

    const val EXTRA_ITEM_ID = "extra_item_id"
    const val EXTRA_OPEN_TAB = "extra_open_tab"

    const val CHANNEL_ALARM_ALERT = "avium_clock_alarm_alert"
    const val CHANNEL_ALARM_MISSED = "avium_clock_alarm_missed"
    const val CHANNEL_ALARM_UPCOMING = "avium_clock_alarm_upcoming"
    const val CHANNEL_TIMER_LIVE = "avium_clock_timer_live"
    const val CHANNEL_STOPWATCH_LIVE = "avium_clock_stopwatch_live"

    const val NOTIF_ID_ALARM_ALERT = 1001
    const val NOTIF_ID_TIMER_LIVE = 1002
    const val NOTIF_ID_STOPWATCH_LIVE = 1003
    const val NOTIF_ID_UPCOMING_ALARM = 1004
    const val NOTIF_ID_MISSED_ALARM_BASE = 1200

    const val REQ_NEXT_ALARM = 2001
    const val REQ_NEXT_TIMER = 2002
    const val REQ_SHOW_CLOCK_ALARMS = 2003
    const val REQ_SHOW_CLOCK_TIMERS = 2004
    const val REQ_SHOW_CLOCK_STOPWATCH = 2005
    const val REQ_FULL_SCREEN_ALERT = 2006
    const val REQ_UPCOMING_ALARM = 2007
}
