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
import android.provider.Settings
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.avium.clock.data.ClockTab
import org.avium.clock.data.TimerStatus
import org.avium.clock.system.AlarmRingingService
import org.avium.clock.system.ClockNotificationManager
import org.avium.clock.ui.ClockViewModel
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

    private enum class RingtonePickerTarget {
        ALARM,
        TIMER,
    }

    private lateinit var viewModel: ClockViewModel
    private var ringtonePickerTarget: RingtonePickerTarget = RingtonePickerTarget.ALARM

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onPermissionsChanged()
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
            when (ringtonePickerTarget) {
                RingtonePickerTarget.ALARM -> viewModel.updateEditingAlarmRingtone(value)
                RingtonePickerTarget.TIMER -> viewModel.updateTimerRingtone(value)
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
                val config = LocalConfiguration.current
                val isNarrow = config.screenWidthDp < 360
                val isWideOrLandscape = config.screenWidthDp >= 600
                val haptic = LocalHapticFeedback.current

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
                        val hasRunningTimer = state.timers.any { it.status == TimerStatus.RUNNING }
                        val hasRunningStopwatch = state.stopwatch.running
                        val navItems = listOf(
                            Triple(ClockTab.ALARM, R.string.tab_alarm, Icons.Rounded.Alarm),
                            Triple(ClockTab.CLOCK, R.string.tab_clock, Icons.Rounded.Schedule),
                            Triple(ClockTab.TIMER, R.string.tab_timer, Icons.Rounded.HourglassTop),
                            Triple(ClockTab.STOPWATCH, R.string.tab_stopwatch, Icons.Rounded.Timer),
                        )
                        ShortNavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            arrangement = if (isWideOrLandscape) {
                                ShortNavigationBarArrangement.Centered
                            } else {
                                ShortNavigationBarArrangement.EqualWeight
                            },
                            windowInsets = ShortNavigationBarDefaults.windowInsets.union(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                            ),
                        ) {
                            navItems.forEach { (tab, labelRes, iconVector) ->
                                val showActiveDot = when (tab) {
                                    ClockTab.TIMER -> hasRunningTimer
                                    ClockTab.STOPWATCH -> hasRunningStopwatch
                                    else -> false
                                }
                                ShortNavigationBarItem(
                                    selected = state.selectedTab == tab,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectTab(tab)
                                    },
                                    iconPosition = if (isWideOrLandscape) {
                                        NavigationItemIconPosition.Start
                                    } else {
                                        NavigationItemIconPosition.Top
                                    },
                                    icon = {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = iconVector,
                                                contentDescription = stringResource(labelRes),
                                                modifier = Modifier.size(if (isNarrow) 21.dp else 22.dp),
                                            )
                                            if (showActiveDot) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .offset(x = 6.dp, y = (-2).dp)
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary),
                                                )
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(labelRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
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

                        // Actionable permission recovery banner for revoked exact-alarm or denied notifications
                        val showExactAlarmWarning = !state.canScheduleExactAlarms
                        val showNotifWarning = !showExactAlarmWarning && !state.hasNotificationPermission
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showExactAlarmWarning || showNotifWarning,
                            enter = fadeIn(tween(180)) + expandVertically(),
                            exit = fadeOut(tween(140)) + shrinkVertically(),
                        ) {
                            val isExact = showExactAlarmWarning
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = if (isExact) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = if (isNarrow) 12.dp else 16.dp,
                                        vertical = 6.dp,
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isNarrow) 12.dp else 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val fgColor = if (isExact) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    }
                                    Icon(
                                        imageVector = if (isExact) {
                                            Icons.Rounded.WarningAmber
                                        } else {
                                            Icons.Rounded.NotificationsOff
                                        },
                                        contentDescription = null,
                                        tint = fgColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(
                                                if (isExact) {
                                                    R.string.perm_exact_alarm_banner_title
                                                } else {
                                                    R.string.perm_notif_banner_title
                                                },
                                            ),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = fgColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stringResource(
                                                if (isExact) {
                                                    R.string.perm_exact_alarm_banner_desc
                                                } else {
                                                    R.string.perm_notif_banner_desc
                                                },
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = fgColor.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (isExact) {
                                                openExactAlarmSettings()
                                            } else {
                                                requestOrOpenNotificationSettings()
                                            }
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isExact) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.tertiary
                                            },
                                            contentColor = if (isExact) {
                                                MaterialTheme.colorScheme.onError
                                            } else {
                                                MaterialTheme.colorScheme.onTertiary
                                            },
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_open_settings),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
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
                                        onMoveCity = viewModel::moveWorldCity,
                                        onPinCityToTop = viewModel::pinWorldCityToTop,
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
                        canScheduleExactAlarms = state.canScheduleExactAlarms,
                        chinaHolidayCache = state.chinaHolidayCache,
                        isSyncingChinaHolidays = state.isSyncingChinaHolidays,
                        onUpdateSettings = viewModel::updateSettings,
                        onPickTimerRingtone = ::launchTimerRingtonePicker,
                        onSyncChinaHolidaysNow = { viewModel.syncChinaHolidaysNow(showFeedback = true) },
                        onRequestNotificationPermission = ::requestOrOpenNotificationSettings,
                        onOpenExactAlarmSettings = ::openExactAlarmSettings,
                        onDismiss = viewModel::dismissSettingsSheet,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reloadFromStorage()
        viewModel.onPermissionsChanged()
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
            val uiPrefs = getSharedPreferences(UI_PREFS_NAME, MODE_PRIVATE)
            val requestedBefore = uiPrefs.getBoolean(KEY_NOTIF_PERM_REQUESTED, false)
            if (!requestedBefore || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                uiPrefs.edit().putBoolean(KEY_NOTIF_PERM_REQUESTED, true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun requestOrOpenNotificationSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ClockNotificationManager.hasNotificationPermission(this)
        ) {
            val uiPrefs = getSharedPreferences(UI_PREFS_NAME, MODE_PRIVATE)
            val requestedBefore = uiPrefs.getBoolean(KEY_NOTIF_PERM_REQUESTED, false)
            val permanentlyDenied =
                requestedBefore && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
            if (permanentlyDenied) {
                openAppNotificationSettings()
            } else {
                uiPrefs.edit().putBoolean(KEY_NOTIF_PERM_REQUESTED, true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            openAppNotificationSettings()
        }
    }

    private fun openAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        val launched = runCatching { startActivity(intent); true }.getOrDefault(false)
        if (!launched) {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            )
            runCatching { startActivity(fallback) }
        }
    }

    private fun openExactAlarmSettings() {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        val launched = runCatching { startActivity(intent); true }.getOrDefault(false)
        if (!launched) {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            )
            runCatching { startActivity(fallback) }
        }
    }

    private fun launchRingtonePicker(currentUriString: String?) {
        ringtonePickerTarget = RingtonePickerTarget.ALARM
        openRingtonePickerIntent(currentUriString, getString(R.string.alarm_ringtone))
    }

    private fun launchTimerRingtonePicker(currentUriString: String?) {
        ringtonePickerTarget = RingtonePickerTarget.TIMER
        openRingtonePickerIntent(currentUriString, getString(R.string.settings_timer_sound))
    }

    private fun openRingtonePickerIntent(currentUriString: String?, title: String) {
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
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
        }
        runCatching { ringtonePickerLauncher.launch(intent) }
    }

    private fun openActiveAlertScreen() {
        val alertIntent = Intent(this, AlarmAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(alertIntent)
    }

    companion object {
        private const val UI_PREFS_NAME = "clock_ui_prefs"
        private const val KEY_NOTIF_PERM_REQUESTED = "notif_perm_requested"
    }
}
