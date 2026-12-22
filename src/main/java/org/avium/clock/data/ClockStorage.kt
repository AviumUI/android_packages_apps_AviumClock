/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object ClockStateBus {
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun notifyChanged() {
        _revision.value = _revision.value + 1L
    }
}

class ClockStorage(context: Context) {

    private val prefs: SharedPreferences = context
        .createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        seedDefaultsIfNeeded()
    }

    private fun seedDefaultsIfNeeded() {
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return
        val defaultAlarms = listOf(
            AlarmItem(
                id = 1L,
                hour = 7,
                minute = 30,
                enabled = false,
                daysOfWeek = AlarmDays.WEEKDAYS,
                label = "",
                vibrate = true,
                snoozeMinutes = 10,
                gentleFadeIn = true,
            ),
            AlarmItem(
                id = 2L,
                hour = 9,
                minute = 0,
                enabled = false,
                daysOfWeek = AlarmDays.WEEKENDS,
                label = "",
                vibrate = true,
                snoozeMinutes = 10,
                gentleFadeIn = true,
            ),
        )
        val defaultCities = listOf("tokyo", "london", "new_york")
        prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putLong(KEY_NEXT_ALARM_ID, 3L)
            .putLong(KEY_NEXT_TIMER_ID, 1L)
            .putString(KEY_ALARMS, encodeAlarms(defaultAlarms))
            .putString(KEY_CITIES, encodeStringList(defaultCities))
            .apply()
    }

    fun nextAlarmId(): Long {
        val next = prefs.getLong(KEY_NEXT_ALARM_ID, 1L)
        prefs.edit().putLong(KEY_NEXT_ALARM_ID, next + 1L).apply()
        return next
    }

    fun nextTimerId(): Long {
        val next = prefs.getLong(KEY_NEXT_TIMER_ID, 1L)
        prefs.edit().putLong(KEY_NEXT_TIMER_ID, next + 1L).apply()
        return next
    }

    fun loadAlarms(): List<AlarmItem> {
        val raw = prefs.getString(KEY_ALARMS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        AlarmItem(
                            id = o.getLong("id"),
                            hour = o.getInt("hour").coerceIn(0, 23),
                            minute = o.getInt("minute").coerceIn(0, 59),
                            enabled = o.optBoolean("enabled", false),
                            daysOfWeek = o.optInt("daysOfWeek", 0),
                            label = o.optString("label", ""),
                            vibrate = o.optBoolean("vibrate", true),
                            ringtoneUri = o.optString("ringtoneUri", "").ifEmpty { null },
                            snoozeMinutes = o.optInt("snoozeMinutes", 10).coerceIn(1, 60),
                            snoozedUntilMillis = o.optLong("snoozedUntilMillis", 0L),
                            gentleFadeIn = o.optBoolean("gentleFadeIn", true),
                        ),
                    )
                }
            }.sortedWith(compareBy<AlarmItem> { it.hour }.thenBy { it.minute }.thenBy { it.id })
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun saveAlarms(alarms: List<AlarmItem>) {
        val sorted = alarms.sortedWith(compareBy<AlarmItem> { it.hour }.thenBy { it.minute }.thenBy { it.id })
        prefs.edit().putString(KEY_ALARMS, encodeAlarms(sorted)).apply()
        ClockStateBus.notifyChanged()
    }

    fun loadCityIds(): List<String> {
        val raw = prefs.getString(KEY_CITIES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i, "")
                    if (id.isNotEmpty()) add(id)
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun saveCityIds(cityIds: List<String>) {
        prefs.edit().putString(KEY_CITIES, encodeStringList(cityIds.distinct())).apply()
        ClockStateBus.notifyChanged()
    }

    fun loadTimers(): List<TimerItem> {
        val raw = prefs.getString(KEY_TIMERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val statusName = o.optString("status", TimerStatus.IDLE.name)
                    val status = runCatching { TimerStatus.valueOf(statusName) }
                        .getOrDefault(TimerStatus.IDLE)
                    add(
                        TimerItem(
                            id = o.getLong("id"),
                            label = o.optString("label", ""),
                            durationMillis = o.getLong("durationMillis").coerceAtLeast(1000L),
                            remainingMillis = o.optLong("remainingMillis", 0L).coerceAtLeast(0L),
                            endTimeMillis = o.optLong("endTimeMillis", 0L),
                            status = status,
                        ),
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    fun saveTimers(timers: List<TimerItem>) {
        val arr = JSONArray()
        for (t in timers) {
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("label", t.label)
                    put("durationMillis", t.durationMillis)
                    put("remainingMillis", t.remainingMillis)
                    put("endTimeMillis", t.endTimeMillis)
                    put("status", t.status.name)
                },
            )
        }
        prefs.edit().putString(KEY_TIMERS, arr.toString()).apply()
        ClockStateBus.notifyChanged()
    }

    fun loadStopwatch(): StopwatchState {
        val raw = prefs.getString(KEY_STOPWATCH, null) ?: return StopwatchState()
        return try {
            val o = JSONObject(raw)
            val lapsArr = o.optJSONArray("laps")
            val laps = buildList {
                if (lapsArr != null) {
                    for (i in 0 until lapsArr.length()) {
                        val lo = lapsArr.getJSONObject(i)
                        add(
                            StopwatchLap(
                                index = lo.getInt("index"),
                                lapDurationMillis = lo.getLong("lapDurationMillis"),
                                totalMillis = lo.getLong("totalMillis"),
                            ),
                        )
                    }
                }
            }
            StopwatchState(
                running = o.optBoolean("running", false),
                startTimeMillis = o.optLong("startTimeMillis", 0L),
                accumulatedMillis = o.optLong("accumulatedMillis", 0L),
                laps = laps,
            )
        } catch (_: JSONException) {
            StopwatchState()
        }
    }

    fun saveStopwatch(state: StopwatchState) {
        val lapsArr = JSONArray()
        for (lap in state.laps) {
            lapsArr.put(
                JSONObject().apply {
                    put("index", lap.index)
                    put("lapDurationMillis", lap.lapDurationMillis)
                    put("totalMillis", lap.totalMillis)
                },
            )
        }
        val obj = JSONObject().apply {
            put("running", state.running)
            put("startTimeMillis", state.startTimeMillis)
            put("accumulatedMillis", state.accumulatedMillis)
            put("laps", lapsArr)
        }
        prefs.edit().putString(KEY_STOPWATCH, obj.toString()).apply()
        ClockStateBus.notifyChanged()
    }

    fun loadSettings(): ClockSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return ClockSettings()
        return try {
            val o = JSONObject(raw)
            ClockSettings(
                showAnalogClock = o.optBoolean("showAnalogClock", true),
                defaultSnoozeMinutes = o.optInt("defaultSnoozeMinutes", 10).coerceIn(1, 60),
                autoSilenceMinutes = o.optInt("autoSilenceMinutes", 15).coerceIn(1, 60),
                volumeButtonSnooze = o.optBoolean("volumeButtonSnooze", true),
            )
        } catch (_: JSONException) {
            ClockSettings()
        }
    }

    fun saveSettings(settings: ClockSettings) {
        val obj = JSONObject().apply {
            put("showAnalogClock", settings.showAnalogClock)
            put("defaultSnoozeMinutes", settings.defaultSnoozeMinutes)
            put("autoSilenceMinutes", settings.autoSilenceMinutes)
            put("volumeButtonSnooze", settings.volumeButtonSnooze)
        }
        prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply()
        ClockStateBus.notifyChanged()
    }

    fun loadActiveAlert(): ActiveAlertState? {
        val raw = prefs.getString(KEY_ACTIVE_ALERT, null) ?: return null
        return try {
            val o = JSONObject(raw)
            ActiveAlertState(
                alertType = o.getString("alertType"),
                itemId = o.getLong("itemId"),
                label = o.optString("label", ""),
                firedAtMillis = o.optLong("firedAtMillis", System.currentTimeMillis()),
                snoozeMinutes = o.optInt("snoozeMinutes", 10),
                vibrate = o.optBoolean("vibrate", true),
                ringtoneUri = o.optString("ringtoneUri", "").ifEmpty { null },
                gentleFadeIn = o.optBoolean("gentleFadeIn", true),
            )
        } catch (_: JSONException) {
            null
        }
    }

    fun saveActiveAlert(alert: ActiveAlertState?) {
        if (alert == null) {
            prefs.edit().remove(KEY_ACTIVE_ALERT).apply()
        } else {
            val obj = JSONObject().apply {
                put("alertType", alert.alertType)
                put("itemId", alert.itemId)
                put("label", alert.label)
                put("firedAtMillis", alert.firedAtMillis)
                put("snoozeMinutes", alert.snoozeMinutes)
                put("vibrate", alert.vibrate)
                put("ringtoneUri", alert.ringtoneUri ?: "")
                put("gentleFadeIn", alert.gentleFadeIn)
            }
            prefs.edit().putString(KEY_ACTIVE_ALERT, obj.toString()).apply()
        }
        ClockStateBus.notifyChanged()
    }

    private fun encodeAlarms(alarms: List<AlarmItem>): String {
        val arr = JSONArray()
        for (a in alarms) {
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("enabled", a.enabled)
                    put("daysOfWeek", a.daysOfWeek)
                    put("label", a.label)
                    put("vibrate", a.vibrate)
                    put("ringtoneUri", a.ringtoneUri ?: "")
                    put("snoozeMinutes", a.snoozeMinutes)
                    put("snoozedUntilMillis", a.snoozedUntilMillis)
                    put("gentleFadeIn", a.gentleFadeIn)
                },
            )
        }
        return arr.toString()
    }

    private fun encodeStringList(values: List<String>): String {
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        return arr.toString()
    }

    companion object {
        private const val PREFS_NAME = "avium_clock_prefs"
        private const val KEY_INITIALIZED = "initialized_v1"
        private const val KEY_NEXT_ALARM_ID = "next_alarm_id"
        private const val KEY_NEXT_TIMER_ID = "next_timer_id"
        private const val KEY_ALARMS = "alarms_json"
        private const val KEY_CITIES = "cities_json"
        private const val KEY_TIMERS = "timers_json"
        private const val KEY_STOPWATCH = "stopwatch_json"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_ACTIVE_ALERT = "active_alert_json"
    }
}
