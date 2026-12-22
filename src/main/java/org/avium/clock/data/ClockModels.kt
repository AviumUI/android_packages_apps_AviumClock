/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

enum class ClockTab {
    ALARM,
    CLOCK,
    TIMER,
    STOPWATCH,
}

enum class VolumeButtonAction {
    SNOOZE,
    DISMISS,
    VOLUME,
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

data class ChinaHolidayCache(
    val offDays: Set<String> = emptySet(),
    val workDays: Set<String> = emptySet(),
    val syncedYears: Set<Int> = emptySet(),
    val lastSyncMillis: Long = 0L,
)

data class ChinaHolidaySyncResult(
    val success: Boolean,
    val syncedYears: List<Int> = emptyList(),
    val totalEntries: Int = 0,
    val errorMessage: String? = null,
)

/**
 * Chinese statutory holiday & adjusted make-up workday calendar.
 * Ships with verified 2025-2027 State Council offline fallback tables and overlays
 * online-synced dates persisted in device-protected storage for Direct Boot safety.
 */
object ChinaWorkdayCalendar {

    private val BUILT_IN_YEARS = setOf(2025, 2026, 2027)

    private val builtInOffDays: Set<String> = buildSet {
        // 2025 State Council statutory holidays
        addRange(this, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1))
        addRange(this, LocalDate.of(2025, 1, 28), LocalDate.of(2025, 2, 4))
        addRange(this, LocalDate.of(2025, 4, 4), LocalDate.of(2025, 4, 6))
        addRange(this, LocalDate.of(2025, 5, 1), LocalDate.of(2025, 5, 5))
        addRange(this, LocalDate.of(2025, 5, 31), LocalDate.of(2025, 6, 2))
        addRange(this, LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 8))

        // 2026 State Council statutory holidays
        addRange(this, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3))
        addRange(this, LocalDate.of(2026, 2, 15), LocalDate.of(2026, 2, 23))
        addRange(this, LocalDate.of(2026, 4, 4), LocalDate.of(2026, 4, 6))
        addRange(this, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5))
        addRange(this, LocalDate.of(2026, 6, 19), LocalDate.of(2026, 6, 21))
        addRange(this, LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27))
        addRange(this, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 7))

        // 2027 State Council statutory holidays
        addRange(this, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 3))
        addRange(this, LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 13))
        addRange(this, LocalDate.of(2027, 4, 3), LocalDate.of(2027, 4, 5))
        addRange(this, LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 5))
        addRange(this, LocalDate.of(2027, 6, 9), LocalDate.of(2027, 6, 9))
        addRange(this, LocalDate.of(2027, 9, 15), LocalDate.of(2027, 9, 15))
        addRange(this, LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 7))
    }

    private val builtInWorkDays: Set<String> = setOf(
        // 2025 adjusted make-up workdays
        "2025-01-26",
        "2025-02-08",
        "2025-04-27",
        "2025-09-28",
        "2025-10-11",
        // 2026 adjusted make-up workdays
        "2026-01-04",
        "2026-02-14",
        "2026-02-28",
        "2026-05-09",
        "2026-09-20",
        "2026-10-10",
        // 2027 adjusted make-up workdays
        "2027-01-31",
        "2027-02-14",
        "2027-05-08",
        "2027-09-26",
        "2027-10-09",
    )

    @Volatile
    private var syncedOffDays: Set<String> = emptySet()

    @Volatile
    private var syncedWorkDays: Set<String> = emptySet()

    @Volatile
    private var syncedYears: Set<Int> = emptySet()

    private fun addRange(target: MutableSet<String>, start: LocalDate, endInclusive: LocalDate) {
        var cursor = start
        while (!cursor.isAfter(endInclusive)) {
            target.add(cursor.toString())
            cursor = cursor.plusDays(1)
        }
    }

    fun applyCache(cache: ChinaHolidayCache) {
        syncedOffDays = cache.offDays
        syncedWorkDays = cache.workDays
        syncedYears = cache.syncedYears
    }

    fun coveredYears(): List<Int> = (BUILT_IN_YEARS + syncedYears).sorted()

    fun isWorkday(date: LocalDate): Boolean {
        val key = date.toString()
        val year = date.year
        val activeSyncedYears = syncedYears
        if (year in activeSyncedYears) {
            if (key in syncedWorkDays) return true
            if (key in syncedOffDays) return false
            return date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
        }
        if (key in builtInWorkDays) return true
        if (key in builtInOffDays) return false
        return date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }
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
    val skipNextTriggerMillis: Long = 0L,
    val lastTriggeredMillis: Long = 0L,
    val smartWorkdaysOnly: Boolean = false,
) {
    val isRepeating: Boolean get() = smartWorkdaysOnly || daysOfWeek != 0
}

data class WorldCity(
    val id: String,
    val name: String,
    val country: String,
    val zoneId: String,
    val zhName: String = name,
    val zhCountry: String = country,
    val searchAliases: String = "",
) {
    fun displayName(locale: Locale = Locale.getDefault()): String =
        if (locale.language.equals("zh", ignoreCase = true)) zhName else name

    fun displayCountry(locale: Locale = Locale.getDefault()): String =
        if (locale.language.equals("zh", ignoreCase = true)) zhCountry else country
}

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
    val endElapsedRealtime: Long = 0L,
    val status: TimerStatus = TimerStatus.IDLE,
) {
    fun currentRemainingMillis(nowElapsedRealtime: Long): Long = when (status) {
        TimerStatus.RUNNING -> if (endElapsedRealtime > 0L) {
            (endElapsedRealtime - nowElapsedRealtime).coerceAtLeast(0L)
        } else {
            remainingMillis.coerceAtLeast(0L)
        }
        TimerStatus.PAUSED -> remainingMillis.coerceAtLeast(0L)
        TimerStatus.IDLE -> durationMillis.coerceAtLeast(0L)
        TimerStatus.EXPIRED -> 0L
    }

    fun progress(nowElapsedRealtime: Long): Float {
        if (durationMillis <= 0L) return 0f
        return (currentRemainingMillis(nowElapsedRealtime).toFloat() / durationMillis.toFloat())
            .coerceIn(0f, 1f)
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
    val startElapsedRealtime: Long = 0L,
    val accumulatedMillis: Long = 0L,
    val laps: List<StopwatchLap> = emptyList(),
) {
    fun currentElapsedMillis(nowElapsedRealtime: Long): Long = if (running) {
        val delta = if (startElapsedRealtime > 0L) {
            (nowElapsedRealtime - startElapsedRealtime).coerceAtLeast(0L)
        } else {
            0L
        }
        (accumulatedMillis + delta).coerceAtLeast(0L)
    } else {
        accumulatedMillis.coerceAtLeast(0L)
    }
}

data class ClockSettings(
    val showAnalogClock: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val autoSilenceMinutes: Int = 15,
    val volumeButtonAction: VolumeButtonAction = VolumeButtonAction.SNOOZE,
    val timerRingtoneUri: String? = null,
    val timerVibrate: Boolean = true,
    val crescendoDurationSec: Int = 10,
    val autoSyncChinaHolidays: Boolean = true,
) {
    val volumeButtonSnooze: Boolean
        get() = volumeButtonAction == VolumeButtonAction.SNOOZE
}

data class ActiveAlertState(
    val alertType: String, // ALERT_TYPE_ALARM or ALERT_TYPE_TIMER
    val itemId: Long,
    val label: String,
    val firedAtMillis: Long,
    val firedAtElapsedRealtime: Long = 0L,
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
