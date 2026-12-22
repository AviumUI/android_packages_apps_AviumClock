/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock

import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.ClockStateBus
import org.avium.clock.data.ClockStorage
import org.avium.clock.data.VolumeButtonAction
import org.avium.clock.system.ClockController
import org.avium.clock.ui.screens.AlarmAlertScreen
import org.avium.clock.ui.theme.AviumClockTheme

class AlarmAlertActivity : ComponentActivity() {

    private lateinit var storage: ClockStorage
    private var isFinishingAlert = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        storage = ClockStorage(applicationContext)

        setContent {
            AviumClockTheme(darkTheme = true) {
                val revision by ClockStateBus.revision.collectAsState()
                val activeAlert = remember(revision) { storage.loadActiveAlert() }
                val queuedCount = remember(revision) { storage.loadQueuedAlerts().size }
                val settings = remember(revision) { storage.loadSettings() }

                BackHandler(enabled = activeAlert != null) {}

                LaunchedEffect(activeAlert) {
                    if (activeAlert == null && !isFinishingAlert) {
                        finish()
                    }
                }

                if (activeAlert != null) {
                    AlarmAlertScreen(
                        alert = activeAlert,
                        queuedCount = queuedCount,
                        volumeButtonAction = settings.volumeButtonAction,
                        onSnoozeOrAddMinute = {
                            if (activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
                                ClockController.addMinuteToExpiredTimer(applicationContext, activeAlert.itemId)
                            } else {
                                ClockController.snoozeActiveAlarm(applicationContext, activeAlert.itemId)
                            }
                            if (storage.loadActiveAlert() == null) {
                                finishAlert(dismissNonSecureKeyguard = false)
                            }
                        },
                        onDismiss = {
                            ClockController.dismissActiveAlert(applicationContext)
                            if (storage.loadActiveAlert() == null) {
                                finishAlert(dismissNonSecureKeyguard = true)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        isFinishingAlert = false
        ClockStateBus.notifyChanged()
    }

    private fun finishAlert(dismissNonSecureKeyguard: Boolean) {
        if (isFinishingAlert) return
        isFinishingAlert = true
        if (dismissNonSecureKeyguard) {
            val km = getSystemService(KeyguardManager::class.java)
            if (km != null && km.isKeyguardLocked && !km.isKeyguardSecure) {
                km.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() { finish() }
                        override fun onDismissCancelled() { finish() }
                        override fun onDismissError() { finish() }
                    },
                )
                return
            }
        }
        finish()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val settings = storage.loadSettings()
            val alert = storage.loadActiveAlert()
            if (alert != null) {
                when (settings.volumeButtonAction) {
                    VolumeButtonAction.SNOOZE -> {
                        if (alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
                            ClockController.addMinuteToExpiredTimer(applicationContext, alert.itemId)
                        } else {
                            ClockController.snoozeActiveAlarm(applicationContext, alert.itemId)
                        }
                        if (storage.loadActiveAlert() == null) {
                            finishAlert(dismissNonSecureKeyguard = false)
                        }
                        return true
                    }
                    VolumeButtonAction.DISMISS -> {
                        ClockController.dismissActiveAlert(applicationContext)
                        if (storage.loadActiveAlert() == null) {
                            finishAlert(dismissNonSecureKeyguard = true)
                        }
                        return true
                    }
                    VolumeButtonAction.VOLUME -> {
                        return super.onKeyDown(keyCode, event)
                    }
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
