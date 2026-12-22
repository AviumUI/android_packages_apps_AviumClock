/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.data

import java.time.DayOfWeek
import java.util.Locale

enum class ClockTab {
    ALARM,
    CLOCK,
    TIMER,
    STOPWATCH,
}

object AlarmDays {
    const val SUN = 1 shl 0
    const val MON = 1 shl 1
    const val TUE = 1 shl 2
    const val WED = 1 shl 3
    const val THU = 1 shl 4
    const val FRI = 1 shl 5
    const val SAT = 1 shl 6

    const val WEEKDAYS = MON or TUE or WED or THU or FRI
    const val WEEKENDS = SAT or SUN
    const val EVERY_DAY = SUN or MON or TUE or WED or THU or FRI or SAT

    /** Display order: Monday .. Sunday */
    val ORDERED_BITS = listOf(MON, TUE, WED, THU, FRI, SAT, SUN)

    fun bitFor(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.SUNDAY -> SUN
        DayOfWeek.MONDAY -> MON
        DayOfWeek.TUESDAY -> TUE
        DayOfWeek.WEDNESDAY -> WED
        DayOfWeek.THURSDAY -> THU
        DayOfWeek.FRIDAY -> FRI
        DayOfWeek.SATURDAY -> SAT
    }

    fun isDayEnabled(mask: Int, bit: Int): Boolean = (mask and bit) != 0

    fun toggleDay(mask: Int, bit: Int): Int = mask xor bit
}

data class AlarmItem(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val daysOfWeek: Int = 0,
    val label: String = "",
    val vibrate: Boolean = true,
    val ringtoneUri: String? = null,
    val snoozeMinutes: Int = 10,
    val snoozedUntilMillis: Long = 0L,
    val gentleFadeIn: Boolean = true,
) {
    val isRepeating: Boolean get() = daysOfWeek != 0
}

data class WorldCity(
    val id: String,
    val name: String,
    val country: String,
    val zoneId: String,
)

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    EXPIRED,
}

data class TimerItem(
    val id: Long,
    val label: String = "",
    val durationMillis: Long,
    val remainingMillis: Long,
    val endTimeMillis: Long = 0L,
    val status: TimerStatus = TimerStatus.IDLE,
) {
    fun currentRemainingMillis(nowMillis: Long): Long = when (status) {
        TimerStatus.RUNNING -> (endTimeMillis - nowMillis).coerceAtLeast(0L)
        TimerStatus.PAUSED -> remainingMillis.coerceAtLeast(0L)
        TimerStatus.IDLE -> durationMillis.coerceAtLeast(0L)
        TimerStatus.EXPIRED -> 0L
    }

    fun progress(nowMillis: Long): Float {
        if (durationMillis <= 0L) return 0f
        return (currentRemainingMillis(nowMillis).toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
    }
}

data class StopwatchLap(
    val index: Int,
    val lapDurationMillis: Long,
    val totalMillis: Long,
)

data class StopwatchState(
    val running: Boolean = false,
    val startTimeMillis: Long = 0L,
    val accumulatedMillis: Long = 0L,
    val laps: List<StopwatchLap> = emptyList(),
) {
    fun currentElapsedMillis(nowMillis: Long): Long = if (running) {
        (accumulatedMillis + (nowMillis - startTimeMillis).coerceAtLeast(0L)).coerceAtLeast(0L)
    } else {
        accumulatedMillis.coerceAtLeast(0L)
    }
}

data class ClockSettings(
    val showAnalogClock: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val autoSilenceMinutes: Int = 15,
    val volumeButtonSnooze: Boolean = true,
)

data class ActiveAlertState(
    val alertType: String, // ALERT_TYPE_ALARM or ALERT_TYPE_TIMER
    val itemId: Long,
    val label: String,
    val firedAtMillis: Long,
    val snoozeMinutes: Int,
    val vibrate: Boolean,
    val ringtoneUri: String?,
    val gentleFadeIn: Boolean,
) {
    companion object {
        const val ALERT_TYPE_ALARM = "alarm"
        const val ALERT_TYPE_TIMER = "timer"
    }
}

object ClockFormatters {
    fun formatTimerClock(millis: Long, ceilSeconds: Boolean = true): String {
        val safeMs = millis.coerceAtLeast(0L)
        val totalSeconds = if (ceilSeconds) (safeMs + 999L) / 1000L else safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatStopwatchFull(millis: Long): String {
        val safeMs = millis.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val centis = (safeMs % 1000L) / 10L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
        } else {
            String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
        }
    }

    fun formatStopwatchShort(millis: Long): String {
        val safeMs = millis.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
