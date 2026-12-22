/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.Manifest
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import org.avium.clock.AlarmAlertActivity
import org.avium.clock.ClockActivity
import org.avium.clock.R
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.AlarmItem
import org.avium.clock.data.ClockFormatters
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.ClockTab
import org.avium.clock.data.TimerStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ClockNotificationManager {

    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    private const val EXTRA_SHORT_CRITICAL_TEXT = "android.shortCriticalText"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val alarmChannel = NotificationChannel(
            ClockActions.CHANNEL_ALARM_ALERT,
            context.getString(R.string.channel_alarm_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_alarm_desc)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }

        val missedAlarmChannel = NotificationChannel(
            ClockActions.CHANNEL_ALARM_MISSED,
            context.getString(R.string.channel_alarm_missed_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_alarm_missed_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val upcomingAlarmChannel = NotificationChannel(
            ClockActions.CHANNEL_ALARM_UPCOMING,
            context.getString(R.string.channel_alarm_upcoming_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.channel_alarm_upcoming_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        // Importance MUST be > IMPORTANCE_MIN for Android 17 Live Updates promotion.
        val timerLiveChannel = NotificationChannel(
            ClockActions.CHANNEL_TIMER_LIVE,
            context.getString(R.string.channel_timer_live_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_timer_live_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val stopwatchLiveChannel = NotificationChannel(
            ClockActions.CHANNEL_STOPWATCH_LIVE,
            context.getString(R.string.channel_stopwatch_live_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_stopwatch_live_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannels(
            listOf(
                alarmChannel,
                missedAlarmChannel,
                upcomingAlarmChannel,
                timerLiveChannel,
                stopwatchLiveChannel,
            ),
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncLiveNotifications(context: Context, storage: ClockStorage = ClockStorage(context)) {
        ensureChannels(context)
        syncTimerLiveNotification(context, storage)
        syncStopwatchLiveNotification(context, storage)
    }

    fun postMissedAlarmNotification(context: Context, alert: ActiveAlertState) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val is24Hour = DateFormat.is24HourFormat(context)
        val zdt = Instant.ofEpochMilli(alert.firedAtMillis).atZone(ZoneId.systemDefault())
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        val timeText = zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
        val body = if (alert.label.isNotBlank()) "$timeText · ${alert.label}" else timeText

        val openAppPi = createOpenTabPendingIntent(
            context,
            ClockTab.ALARM,
            ClockActions.REQ_SHOW_CLOCK_ALARMS,
        )

        val notif = Notification.Builder(context, ClockActions.CHANNEL_ALARM_MISSED)
            .setSmallIcon(R.drawable.ic_notif_alarm)
            .setContentTitle(context.getString(R.string.notif_missed_alarm_title))
            .setContentText(body)
            .setWhen(alert.firedAtMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOngoing(false)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openAppPi)
            .build()

        val notifId = ClockActions.NOTIF_ID_MISSED_ALARM_BASE + (alert.itemId % 1000L).toInt()
        try {
            nm.notify(notifId, notif)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    fun postUpcomingAlarmNotification(context: Context, alarm: AlarmItem, triggerAtMillis: Long) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val is24Hour = DateFormat.is24HourFormat(context)
        val zdt = Instant.ofEpochMilli(triggerAtMillis).atZone(ZoneId.systemDefault())
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        val timeText = zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
        val body = if (alarm.label.isNotBlank()) "$timeText · ${alarm.label}" else timeText

        val openAppPi = createOpenTabPendingIntent(
            context,
            ClockTab.ALARM,
            ClockActions.REQ_SHOW_CLOCK_ALARMS,
        )

        val notif = Notification.Builder(context, ClockActions.CHANNEL_ALARM_UPCOMING)
            .setSmallIcon(R.drawable.ic_notif_alarm)
            .setContentTitle(context.getString(R.string.notif_upcoming_alarm_title))
            .setContentText(body)
            .setAutoCancel(false)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openAppPi)
            .addAction(
                createBroadcastAction(
                    context = context,
                    action = ClockActions.ACTION_ALARM_DISMISS_UPCOMING,
                    itemId = alarm.id,
                    requestCode = 3401,
                    title = context.getString(R.string.action_dismiss_now),
                ),
            )
            .build()

        try {
            nm.notify(ClockActions.NOTIF_ID_UPCOMING_ALARM, notif)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    fun cancelUpcomingAlarmNotification(context: Context) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.cancel(ClockActions.NOTIF_ID_UPCOMING_ALARM)
        }
    }

    /**
     * Posts or updates the Android 17 Live Updates notification for the active Timer.
     * Strictly obeys all 8 Notification.hasPromotableCharacteristics() rules.
     */
    fun syncTimerLiveNotification(context: Context, storage: ClockStorage = ClockStorage(context)) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(context)
        val timers = storage.loadTimers()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        val running = timers
            .filter { it.status == TimerStatus.RUNNING && it.currentRemainingMillis(nowElapsed) > 0L }
            .sortedBy { it.endElapsedRealtime }
        val paused = timers.filter { it.status == TimerStatus.PAUSED && it.remainingMillis > 0L }

        val target = running.firstOrNull() ?: paused.firstOrNull()
        if (target == null) {
            nm.cancel(ClockActions.NOTIF_ID_TIMER_LIVE)
            return
        }

        if (!hasNotificationPermission(context)) return

        val isRunning = target.status == TimerStatus.RUNNING
        val title = target.label.ifBlank { context.getString(R.string.timer_default_label) }
        val openAppPi = createOpenTabPendingIntent(
            context,
            ClockTab.TIMER,
            ClockActions.REQ_SHOW_CLOCK_TIMERS,
        )

        val builder = Notification.Builder(context, ClockActions.CHANNEL_TIMER_LIVE)
            .setSmallIcon(R.drawable.ic_notif_timer)
            .setContentTitle(title)
            .setContentIntent(openAppPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setColorized(false)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        val extras = Bundle().apply {
            putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }

        if (isRunning) {
            val remainingMs = target.currentRemainingMillis(nowElapsed)
            val contentText = if (running.size > 1) {
                context.getString(R.string.notif_timer_multi_running_text, running.size)
            } else {
                context.getString(R.string.notif_timer_running_text)
            }
            // Hide Reset while actively running so users cannot accidentally wipe an active timer.
            builder
                .setContentText(contentText)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(nowWall + remainingMs)
                .setShowWhen(true)
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_TIMER_PAUSE,
                        itemId = target.id,
                        requestCode = 3101,
                        title = context.getString(R.string.action_pause),
                    ),
                )
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_TIMER_ADD_MINUTE,
                        itemId = target.id,
                        requestCode = 3102,
                        title = context.getString(R.string.action_add_minute),
                    ),
                )
        } else {
            val remainingText = ClockFormatters.formatTimerClock(
                target.currentRemainingMillis(nowElapsed),
                ceilSeconds = true,
            )
            extras.putString(EXTRA_SHORT_CRITICAL_TEXT, remainingText)
            builder
                .setContentText(context.getString(R.string.notif_timer_paused_text, remainingText))
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
                .setShowWhen(false)
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_TIMER_RESUME,
                        itemId = target.id,
                        requestCode = 3104,
                        title = context.getString(R.string.action_resume),
                    ),
                )
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_TIMER_RESET,
                        itemId = target.id,
                        requestCode = 3105,
                        title = context.getString(R.string.action_reset),
                    ),
                )
        }

        builder.addExtras(extras)
        try {
            nm.notify(ClockActions.NOTIF_ID_TIMER_LIVE, builder.build())
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    /**
     * Posts or updates the Android 17 Live Updates notification for the Stopwatch.
     * Obeys all 8 Notification.hasPromotableCharacteristics() rules.
     */
    fun syncStopwatchLiveNotification(context: Context, storage: ClockStorage = ClockStorage(context)) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(context)
        val sw = storage.loadStopwatch()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val elapsedMillis = sw.currentElapsedMillis(nowElapsed)

        if (!sw.running && elapsedMillis <= 0L) {
            nm.cancel(ClockActions.NOTIF_ID_STOPWATCH_LIVE)
            return
        }

        if (!hasNotificationPermission(context)) return

        val openAppPi = createOpenTabPendingIntent(
            context,
            ClockTab.STOPWATCH,
            ClockActions.REQ_SHOW_CLOCK_STOPWATCH,
        )

        val builder = Notification.Builder(context, ClockActions.CHANNEL_STOPWATCH_LIVE)
            .setSmallIcon(R.drawable.ic_notif_stopwatch)
            .setContentTitle(context.getString(R.string.notif_stopwatch_title))
            .setContentIntent(openAppPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setColorized(false)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        val extras = Bundle().apply {
            putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }

        if (sw.running) {
            val contentText = if (sw.laps.isNotEmpty()) {
                context.getString(R.string.notif_stopwatch_running_laps_text, sw.laps.size)
            } else {
                context.getString(R.string.notif_stopwatch_running_text)
            }
            // Hide Reset while running so users cannot accidentally wipe an active stopwatch.
            builder
                .setContentText(contentText)
                .setUsesChronometer(true)
                .setChronometerCountDown(false)
                .setWhen(nowWall - elapsedMillis)
                .setShowWhen(true)
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_STOPWATCH_PAUSE,
                        itemId = 0L,
                        requestCode = 3201,
                        title = context.getString(R.string.action_pause),
                    ),
                )
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_STOPWATCH_LAP,
                        itemId = 0L,
                        requestCode = 3202,
                        title = context.getString(R.string.action_lap),
                    ),
                )
        } else {
            val elapsedShort = ClockFormatters.formatStopwatchShort(elapsedMillis)
            extras.putString(EXTRA_SHORT_CRITICAL_TEXT, elapsedShort)
            builder
                .setContentText(context.getString(R.string.notif_stopwatch_paused_text, elapsedShort))
                .setUsesChronometer(false)
                .setChronometerCountDown(false)
                .setShowWhen(false)
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_STOPWATCH_RESUME,
                        itemId = 0L,
                        requestCode = 3204,
                        title = context.getString(R.string.action_resume),
                    ),
                )
                .addAction(
                    createBroadcastAction(
                        context = context,
                        action = ClockActions.ACTION_STOPWATCH_RESET,
                        itemId = 0L,
                        requestCode = 3205,
                        title = context.getString(R.string.action_reset),
                    ),
                )
        }

        builder.addExtras(extras)
        try {
            nm.notify(ClockActions.NOTIF_ID_STOPWATCH_LIVE, builder.build())
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently.
        }
    }

    fun buildFallbackSilenceNotification(context: Context): Notification {
        ensureChannels(context)
        return Notification.Builder(context, ClockActions.CHANNEL_ALARM_ALERT)
            .setSmallIcon(R.drawable.ic_notif_alarm)
            .setContentTitle(context.getString(R.string.alarm_default_label))
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(false)
            .build()
    }

    fun buildRingingAlertNotification(context: Context, alert: ActiveAlertState): Notification {
        ensureChannels(context)
        val isTimer = alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER
        val title = when {
            alert.label.isNotBlank() -> alert.label
            isTimer -> context.getString(R.string.notif_timer_expired_title)
            else -> context.getString(R.string.alarm_default_label)
        }
        val text = if (isTimer) {
            context.getString(R.string.notif_timer_expired_text)
        } else {
            context.getString(R.string.notif_alarm_ringing_text)
        }

        val alertIntent = Intent(context, AlarmAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piOptions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val mode = if (Build.VERSION.SDK_INT >= 36) {
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
            } else {
                @Suppress("DEPRECATION")
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(mode)
                .toBundle()
        } else {
            null
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            ClockActions.REQ_FULL_SCREEN_ALERT,
            alertIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            piOptions,
        )

        val builder = Notification.Builder(context, ClockActions.CHANNEL_ALARM_ALERT)
            .setSmallIcon(if (isTimer) R.drawable.ic_notif_timer else R.drawable.ic_notif_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)

        if (isTimer) {
            builder.addAction(
                createBroadcastAction(
                    context = context,
                    action = ClockActions.ACTION_TIMER_EXPIRED_ADD_MINUTE,
                    itemId = alert.itemId,
                    requestCode = 3301,
                    title = context.getString(R.string.action_add_minute),
                ),
            )
        } else {
            builder.addAction(
                createBroadcastAction(
                    context = context,
                    action = ClockActions.ACTION_ALARM_SNOOZE,
                    itemId = alert.itemId,
                    requestCode = 3302,
                    title = context.getString(R.string.action_snooze),
                ),
            )
        }

        builder.addAction(
            createBroadcastAction(
                context = context,
                action = ClockActions.ACTION_ALARM_DISMISS,
                itemId = alert.itemId,
                requestCode = 3303,
                title = context.getString(R.string.action_dismiss),
            ),
        )

        return builder.build()
    }

    private fun createOpenTabPendingIntent(
        context: Context,
        tab: ClockTab,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, ClockActivity::class.java).apply {
            putExtra(ClockActions.EXTRA_OPEN_TAB, tab.name)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createBroadcastAction(
        context: Context,
        action: String,
        itemId: Long,
        requestCode: Int,
        title: String,
    ): Notification.Action {
        val intent = Intent(context, ClockActionReceiver::class.java).apply {
            this.action = action
            putExtra(ClockActions.EXTRA_ITEM_ID, itemId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(null as Icon?, title, pi).build()
    }
}
