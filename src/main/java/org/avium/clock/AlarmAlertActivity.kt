/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.avium.clock.data.ActiveAlertState
import org.avium.clock.data.ClockStateBus
import org.avium.clock.data.ClockStorage
import org.avium.clock.system.ClockController
import org.avium.clock.ui.screens.AlarmAlertScreen
import org.avium.clock.ui.theme.AviumClockTheme

class AlarmAlertActivity : ComponentActivity() {

    private lateinit var storage: ClockStorage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        storage = ClockStorage(applicationContext)

        setContent {
            AviumClockTheme(darkTheme = true) {
                val revision by ClockStateBus.revision.collectAsState()
                val activeAlert = remember(revision) { storage.loadActiveAlert() }
                val settings = remember(revision) { storage.loadSettings() }

                LaunchedEffect(activeAlert) {
                    if (activeAlert == null) {
                        finish()
                    }
                }

                if (activeAlert != null) {
                    AlarmAlertScreen(
                        alert = activeAlert,
                        volumeButtonSnooze = settings.volumeButtonSnooze,
                        onSnoozeOrAddMinute = {
                            if (activeAlert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
                                ClockController.addMinuteToExpiredTimer(applicationContext, activeAlert.itemId)
                            } else {
                                ClockController.snoozeActiveAlarm(applicationContext, activeAlert.itemId)
                            }
                            finish()
                        },
                        onDismiss = {
                            ClockController.dismissActiveAlert(applicationContext)
                            finish()
                        },
                    )
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val settings = storage.loadSettings()
            val alert = storage.loadActiveAlert()
            if (alert != null && settings.volumeButtonSnooze) {
                if (alert.alertType == ActiveAlertState.ALERT_TYPE_TIMER) {
                    ClockController.dismissActiveAlert(applicationContext)
                } else {
                    ClockController.snoozeActiveAlarm(applicationContext, alert.itemId)
                }
                finish()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
