/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.avium.clock.data.ClockTab
import org.avium.clock.data.TimerStatus
import org.avium.clock.system.AlarmRingingService
import org.avium.clock.system.ClockNotificationManager
import org.avium.clock.ui.ClockViewModel
import org.avium.clock.ui.components.FloatingPillClockNavBar
import org.avium.clock.ui.screens.ActiveRingingBanner
import org.avium.clock.ui.screens.AlarmEditorSheet
import org.avium.clock.ui.screens.AlarmTab
import org.avium.clock.ui.screens.CityPickerSheet
import org.avium.clock.ui.screens.SettingsSheet
import org.avium.clock.ui.screens.StopwatchTab
import org.avium.clock.ui.screens.TimerCreatorSheet
import org.avium.clock.ui.screens.TimerTab
import org.avium.clock.ui.screens.WorldClockTab
import org.avium.clock.ui.theme.AviumClockTheme
import kotlin.math.roundToInt

class ClockActivity : ComponentActivity() {

    private lateinit var viewModel: ClockViewModel

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onNotificationPermissionChanged()
    }

    private val ringtonePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val value = pickedUri?.toString() ?: AlarmRingingService.RINGTONE_SILENT_VALUE
            viewModel.updateEditingAlarmRingtone(value)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application),
        )[ClockViewModel::class.java]

        if (savedInstanceState == null) {
            if (handleIntentAndCheckSkipUi(intent)) {
                finish()
                return
            }
            requestNotificationsIfNeeded()
        }

        setContent {
            AviumClockTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val isNarrow = LocalConfiguration.current.screenWidthDp < 360

                LaunchedEffect(state.snackbarNonce) {
                    val msg = state.snackbarMessage
                    val actionLabel = state.snackbarActionLabel
                    if (!msg.isNullOrBlank()) {
                        val result = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = actionLabel,
                            duration = if (actionLabel != null) {
                                SnackbarDuration.Long
                            } else {
                                SnackbarDuration.Short
                            },
                        )
                        if (result == SnackbarResult.ActionPerformed && actionLabel != null) {
                            viewModel.undoDeleteAlarm()
                        }
                        viewModel.clearSnackbar()
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        FloatingPillClockNavBar(
                            selectedTab = state.selectedTab,
                            hasRunningTimer = state.timers.any { it.status == TimerStatus.RUNNING },
                            hasRunningStopwatch = state.stopwatch.running,
                            onSelectTab = viewModel::selectTab,
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .windowInsetsPadding(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                            )
                            .padding(bottom = innerPadding.calculateBottomPadding()),
                    ) {
                        // Global Active Ringing Banner visible across ALL tabs
                        val activeAlert = state.activeAlert
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeAlert != null,
                            enter = fadeIn(tween(180)) + expandVertically(),
                            exit = fadeOut(tween(140)) + shrinkVertically(),
                        ) {
                            if (activeAlert != null) {
                                ActiveRingingBanner(
                                    alert = activeAlert,
                                    queuedCount = state.queuedAlertCount,
                                    isNarrow = isNarrow,
                                    onOpen = ::openActiveAlertScreen,
                                    onSnoozeOrAddMinute = viewModel::snoozeOrAddMinuteActiveAlert,
                                    onDismiss = viewModel::dismissActiveAlert,
                                    modifier = Modifier.padding(
                                        horizontal = if (isNarrow) 12.dp else 16.dp,
                                        vertical = 8.dp,
                                    ),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            AnimatedContent(
                                targetState = state.selectedTab,
                                transitionSpec = {
                                    val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    (slideInHorizontally(
                                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f),
                                        initialOffsetX = { fullWidth -> (fullWidth * 0.14f * direction).roundToInt() },
                                    ) + fadeIn(tween(210)) + scaleIn(
                                        initialScale = 0.975f,
                                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f),
                                    )) togetherWith (slideOutHorizontally(
                                        animationSpec = tween(160),
                                        targetOffsetX = { fullWidth -> (-fullWidth * 0.10f * direction).roundToInt() },
                                    ) + fadeOut(tween(130)))
                                },
                                label = "clockTabTransition",
                            ) { tab ->
                                when (tab) {
                                    ClockTab.ALARM -> AlarmTab(
                                        alarms = state.alarms,
                                        nextAlarmTriggerMillis = state.nextAlarmTriggerMillis,
                                        onAddAlarm = viewModel::openNewAlarmEditor,
                                        onEditAlarm = viewModel::openEditAlarm,
                                        onToggleAlarm = viewModel::toggleAlarmEnabled,
                                        onToggleDay = viewModel::toggleAlarmDay,
                                        onSkipNext = viewModel::skipNextAlarmOccurrence,
                                        onCancelSkipNext = viewModel::cancelSkipNextAlarmOccurrence,
                                        onOpenSettings = viewModel::openSettingsSheet,
                                    )
                                    ClockTab.CLOCK -> WorldClockTab(
                                        savedCityIds = state.savedCityIds,
                                        showAnalogClock = state.settings.showAnalogClock,
                                        nextAlarmTriggerMillis = state.nextAlarmTriggerMillis,
                                        onAddCityClick = viewModel::openCityPicker,
                                        onRemoveCity = viewModel::removeCity,
                                        onOpenSettings = viewModel::openSettingsSheet,
                                    )
                                    ClockTab.TIMER -> TimerTab(
                                        timers = state.timers,
                                        onCreateAndStartTimer = viewModel::createAndStartTimer,
                                        onPauseTimer = viewModel::pauseTimer,
                                        onResumeTimer = viewModel::resumeTimer,
                                        onAddMinute = viewModel::addMinuteToTimer,
                                        onResetTimer = viewModel::resetTimer,
                                        onDeleteTimer = viewModel::deleteTimer,
                                        onRenameTimer = viewModel::renameTimer,
                                        onOpenNewTimerSheet = viewModel::openTimerCreatorSheet,
                                        onOpenSettings = viewModel::openSettingsSheet,
                                    )
                                    ClockTab.STOPWATCH -> StopwatchTab(
                                        stopwatch = state.stopwatch,
                                        onToggleStartPause = viewModel::toggleStopwatch,
                                        onLap = viewModel::lapStopwatch,
                                        onReset = viewModel::resetStopwatch,
                                        onShowMessage = viewModel::showMessage,
                                        onOpenSettings = viewModel::openSettingsSheet,
                                    )
                                }
                            }
                        }
                    }
                }

                val editingAlarm = state.editingAlarm
                if (state.showAlarmEditor && editingAlarm != null) {
                    AlarmEditorSheet(
                        alarm = editingAlarm,
                        onDismiss = viewModel::dismissAlarmEditor,
                        onSave = viewModel::saveAlarm,
                        onDelete = viewModel::deleteAlarm,
                        onPickRingtone = ::launchRingtonePicker,
                    )
                }

                if (state.showCityPicker) {
                    CityPickerSheet(
                        savedCityIds = state.savedCityIds,
                        onToggleCity = viewModel::toggleCity,
                        onDismiss = viewModel::dismissCityPicker,
                    )
                }

                if (state.showTimerCreatorSheet) {
                    TimerCreatorSheet(
                        onCreateAndStart = viewModel::createAndStartTimer,
                        onDismiss = viewModel::dismissTimerCreatorSheet,
                    )
                }

                if (state.showSettingsSheet) {
                    SettingsSheet(
                        settings = state.settings,
                        hasNotificationPermission = state.hasNotificationPermission,
                        onUpdateSettings = viewModel::updateSettings,
                        onRequestNotificationPermission = ::requestNotificationsIfNeeded,
                        onDismiss = viewModel::dismissSettingsSheet,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reloadFromStorage()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleIntentAndCheckSkipUi(intent)) {
            finish()
        }
    }

    private fun handleIntentAndCheckSkipUi(targetIntent: Intent?): Boolean {
        val shouldFinish = viewModel.handleIncomingIntent(targetIntent)
        if (shouldFinish) {
            val toastMsg = viewModel.uiState.value.snackbarMessage
            if (!toastMsg.isNullOrBlank()) {
                Toast.makeText(applicationContext, toastMsg, Toast.LENGTH_SHORT).show()
                viewModel.clearSnackbar()
            }
        }
        return shouldFinish
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ClockNotificationManager.hasNotificationPermission(this)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun launchRingtonePicker(currentUriString: String?) {
        val existingUri: Uri? = when (currentUriString) {
            AlarmRingingService.RINGTONE_SILENT_VALUE -> null
            null, "" -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            else -> runCatching { Uri.parse(currentUriString) }.getOrNull()
        }
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            )
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getString(R.string.alarm_ringtone))
        }
        runCatching { ringtonePickerLauncher.launch(intent) }
    }

    private fun openActiveAlertScreen() {
        val alertIntent = Intent(this, AlarmAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(alertIntent)
    }
}
