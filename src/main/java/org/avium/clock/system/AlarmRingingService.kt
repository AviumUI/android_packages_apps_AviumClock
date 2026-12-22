/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.system

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.avium.clock.AlarmAlertActivity
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.ClockSettings
import org.avium.clock.data.ClockStorage

class AlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var wakeLock: PowerManager.WakeLock? = null
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var fadeInJob: Job? = null
    private var autoSilenceJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val storage = ClockStorage(this)
        val alert = storage.loadActiveAlert()
        if (alert == null) {
            // Satisfy the startForegroundService() contract even if the alert was dismissed
            // concurrently before onStartCommand() ran, preventing ForegroundServiceDidNotStartInTimeException.
            runCatching {
                startForeground(
                    ClockActions.NOTIF_ID_ALARM_ALERT,
                    ClockNotificationManager.buildFallbackSilenceNotification(this),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val notification = ClockNotificationManager.buildRingingAlertNotification(this, alert)
        startForeground(
            ClockActions.NOTIF_ID_ALARM_ALERT,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )

        stopAlertOutputs()
        val settings = storage.loadSettings()
        acquireWakeLock(settings.autoSilenceMinutes)
        startAlarmAudio(alert, settings)
        val effectiveVibrate = if (alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
            settings.timerVibrate
        } else {
            alert.vibrate
        }
        if (effectiveVibrate) {
            startAlarmVibration()
        }
        scheduleAutoSilence(settings.autoSilenceMinutes)
        launchAlertActivity()

        return START_NOT_STICKY
    }

    private fun acquireWakeLock(autoSilenceMinutes: Int) {
        releaseWakeLock()
        val pm = getSystemService(PowerManager::class.java) ?: return
        val timeoutMs = (autoSilenceMinutes.coerceIn(1, 60) + 1) * 60_000L
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "org.avium.clock:AlarmRingingWakeLock",
        ).apply {
            setReferenceCounted(false)
            acquire(timeoutMs)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            if (wl.isHeld) {
                runCatching { wl.release() }
            }
        }
        wakeLock = null
    }

    private fun startAlarmAudio(alert: ActiveAlertState, settings: ClockSettings) {
        val effectiveRingtoneUri = if (alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
            settings.timerRingtoneUri
        } else {
            alert.ringtoneUri
        }
        if (effectiveRingtoneUri == RINGTONE_SILENT_VALUE) return

        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val am = getSystemService(AudioManager::class.java)
        audioManager = am
        if (am != null) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(alarmAttrs)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { }
                .build()
            audioFocusRequest = req
            runCatching { am.requestAudioFocus(req) }
        }

        val candidateUris = buildList<Uri> {
            effectiveRingtoneUri?.takeIf { it.isNotBlank() }?.let { add(Uri.parse(it)) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let { add(it) }
        }

        for (uri in candidateUris) {
            val player = MediaPlayer()
            val prepared = runCatching {
                player.setAudioAttributes(alarmAttrs)
                player.setDataSource(this, uri)
                player.isLooping = true
                player.prepare()
                true
            }.getOrDefault(false)

            if (prepared) {
                mediaPlayer = player
                val crescendoSec = if (alert.alertType == ActiveAlertState.ALERT_TYPE_ALARM && alert.gentleFadeIn) {
                    settings.crescendoDurationSec.coerceIn(0, 60)
                } else {
                    0
                }
                if (crescendoSec > 0) {
                    player.setVolume(0.15f, 0.15f)
                    player.start()
                    startGentleFadeIn(player, crescendoSec)
                } else {
                    player.setVolume(1.0f, 1.0f)
                    player.start()
                }
                return
            } else {
                runCatching { player.release() }
            }
        }
    }

    private fun startGentleFadeIn(player: MediaPlayer, durationSec: Int) {
        fadeInJob?.cancel()
        val totalMs = durationSec.coerceIn(1, 60) * 1000L
        val stepMs = 250L
        val steps = (totalMs / stepMs).toInt().coerceAtLeast(1)
        fadeInJob = serviceScope.launch {
            for (step in 1..steps) {
                if (!isActive) return@launch
                delay(stepMs)
                val vol = (0.15f + (0.85f * (step.toFloat() / steps.toFloat()))).coerceIn(0.15f, 1.0f)
                runCatching { player.setVolume(vol, vol) }
            }
        }
    }

    private fun startAlarmVibration() {
        val vm = getSystemService(VibratorManager::class.java) ?: return
        val vib = vm.defaultVibrator
        if (!vib.hasVibrator()) return
        vibrator = vib

        val timings = longArrayOf(0L, 500L, 400L, 500L, 900L)
        val effect = VibrationEffect.createWaveform(timings, 0)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
                vib.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(effect)
            }
        }
    }

    private fun scheduleAutoSilence(autoSilenceMinutes: Int) {
        autoSilenceJob?.cancel()
        val delayMs = autoSilenceMinutes.coerceIn(1, 60) * 60_000L
        autoSilenceJob = serviceScope.launch {
            delay(delayMs)
            val timedOutAlert = ClockStorage(applicationContext).loadActiveAlert()
            if (timedOutAlert != null && timedOutAlert.alertType == ActiveAlertState.ALERT_TYPE_ALARM) {
                ClockNotificationManager.postMissedAlarmNotification(applicationContext, timedOutAlert)
            }
            ClockController.dismissActiveAlert(applicationContext)
        }
    }

    private fun launchAlertActivity() {
        val alertIntent = Intent(this, AlarmAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { startActivity(alertIntent) }
    }

    private fun stopAlertOutputs() {
        fadeInJob?.cancel()
        fadeInJob = null
        autoSilenceJob?.cancel()
        autoSilenceJob = null

        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) {
                    player.stop()
                }
            }
            runCatching { player.release() }
        }
        mediaPlayer = null

        vibrator?.let { vib ->
            runCatching { vib.cancel() }
        }
        vibrator = null

        val am = audioManager
        val req = audioFocusRequest
        if (am != null && req != null) {
            runCatching { am.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    override fun onDestroy() {
        stopAlertOutputs()
        releaseWakeLock()
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlarmRingingService"
        const val RINGTONE_SILENT_VALUE = "silent"

        fun start(context: Context) {
            val intent = Intent(context, AlarmRingingService::class.java)
            try {
                context.startForegroundService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService failed, falling back to alert notification", e)
                val alert = ClockStorage(context).loadActiveAlert() ?: return
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                runCatching {
                    nm.notify(
                        ClockActions.NOTIF_ID_ALARM_ALERT,
                        ClockNotificationManager.buildRingingAlertNotification(context, alert),
                    )
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AlarmRingingService::class.java)
            context.stopService(intent)
            runCatching {
                context.getSystemService(NotificationManager::class.java)
                    ?.cancel(ClockActions.NOTIF_ID_ALARM_ALERT)
            }
        }
    }
}
