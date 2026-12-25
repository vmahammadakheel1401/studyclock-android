package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.AlarmNotificationHelper
import com.example.data.SessionType
import com.example.ui.alarm.AlarmScreen
import com.example.ui.history.HistoryScreen
import com.example.ui.home.HomeScreen
import com.example.ui.schedule.ScheduleScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueContainer
import com.example.ui.theme.StudyClockTheme
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.StudyClockViewModel

private enum class AppDestination {
    TIMER,
    SCHEDULE,
    HISTORY,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private val viewModel: StudyClockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            StudyClockTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                var destination by rememberSaveable { mutableStateOf(AppDestination.TIMER) }

                val notificationPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    viewModel.refreshPermissions()
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !uiState.permissions.canPostNotifications
                    ) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                if (uiState.isRinging) {
                    AlarmScreen(
                        payload = uiState.ringingPayload,
                        defaultStudyMinutes = uiState.settings.defaultStudyMinutes,
                        defaultBreakMinutes = uiState.settings.defaultBreakMinutes,
                        roundEndTimeEnabled = uiState.settings.roundEndTimeEnabled,
                        roundEndTimeStepMinutes = uiState.settings.roundEndTimeStepMinutes,
                        onStartScheduledNow = {
                            viewModel.startScheduledFromAlarm(uiState.ringingPayload)
                            destination = AppDestination.TIMER
                        },
                        onStartStudy = { minutes ->
                            viewModel.startNextFromAlarm(SessionType.STUDY, minutes)
                            destination = AppDestination.TIMER
                        },
                        onStartBreak = { minutes ->
                            viewModel.startNextFromAlarm(SessionType.BREAK, minutes)
                            destination = AppDestination.TIMER
                        },
                        onDismiss = { viewModel.dismissAlarm() }
                    )
                } else {
                    if (destination != AppDestination.TIMER) {
                        BackHandler { destination = AppDestination.TIMER }
                    }

                    Scaffold(
                        containerColor = VoidBlack,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            Column {
                                HorizontalDivider(
                                    color = HairlineBorder.copy(alpha = 0.5f),
                                    thickness = 0.75.dp
                                )
                                NavigationBar(
                                    containerColor = SurfaceDark,
                                    contentColor = TextPrimary,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars,
                                    modifier = Modifier.testTag("bottom_nav_bar")
                                ) {
                                    NavigationBarItem(
                                        selected = destination == AppDestination.TIMER,
                                        onClick = { destination = AppDestination.TIMER },
                                        icon = {
                                            Icon(
                                                imageVector = if (destination == AppDestination.TIMER) {
                                                    Icons.Rounded.Timer
                                                } else {
                                                    Icons.Outlined.Timer
                                                },
                                                contentDescription = stringResource(R.string.nav_timer)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.nav_timer),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = StudyBlue,
                                            selectedTextColor = TextPrimary,
                                            indicatorColor = StudyBlueContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_tab_timer")
                                    )

                                    NavigationBarItem(
                                        selected = destination == AppDestination.SCHEDULE,
                                        onClick = { destination = AppDestination.SCHEDULE },
                                        icon = {
                                            Icon(
                                                imageVector = if (destination == AppDestination.SCHEDULE) {
                                                    Icons.Rounded.Alarm
                                                } else {
                                                    Icons.Outlined.Alarm
                                                },
                                                contentDescription = stringResource(R.string.nav_schedule)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.nav_schedule),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = StudyBlue,
                                            selectedTextColor = TextPrimary,
                                            indicatorColor = StudyBlueContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_tab_schedule")
                                    )

                                    NavigationBarItem(
                                        selected = destination == AppDestination.HISTORY,
                                        onClick = { destination = AppDestination.HISTORY },
                                        icon = {
                                            Icon(
                                                imageVector = if (destination == AppDestination.HISTORY) {
                                                    Icons.Rounded.BarChart
                                                } else {
                                                    Icons.Outlined.BarChart
                                                },
                                                contentDescription = stringResource(R.string.nav_history)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.nav_history),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = StudyBlue,
                                            selectedTextColor = TextPrimary,
                                            indicatorColor = StudyBlueContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_tab_history")
                                    )

                                    NavigationBarItem(
                                        selected = destination == AppDestination.SETTINGS,
                                        onClick = { destination = AppDestination.SETTINGS },
                                        icon = {
                                            Icon(
                                                imageVector = if (destination == AppDestination.SETTINGS) {
                                                    Icons.Rounded.Settings
                                                } else {
                                                    Icons.Outlined.Settings
                                                },
                                                contentDescription = stringResource(R.string.nav_settings)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.nav_settings),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = StudyBlue,
                                            selectedTextColor = TextPrimary,
                                            indicatorColor = StudyBlueContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_tab_settings")
                                    )
                                }
                            }
                        }
                    ) { outerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = outerPadding.calculateBottomPadding())
                        ) {
                            Crossfade(
                                targetState = destination,
                                animationSpec = tween(200),
                                label = "screenCrossfade"
                            ) { screen ->
                                when (screen) {
                                    AppDestination.TIMER -> {
                                        HomeScreen(
                                            uiState = uiState,
                                            onStartOrPause = viewModel::startOrPause,
                                            onReset = viewModel::resetTimer,
                                            onSelectSession = viewModel::switchSession,
                                            onEndBreakAndStartStudy = viewModel::endBreakAndStartStudy,
                                            onAdjustCurrentMinutes = viewModel::adjustCurrentSessionMinutes,
                                            onAdjustCurrentEndTime = viewModel::adjustCurrentSessionEndTime,
                                            onOpenSchedule = { destination = AppDestination.SCHEDULE },
                                            onOpenSettings = { destination = AppDestination.SETTINGS },
                                            onFixPermissions = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    !uiState.permissions.canPostNotifications
                                                ) {
                                                    notificationPermLauncher.launch(
                                                        Manifest.permission.POST_NOTIFICATIONS
                                                    )
                                                } else if (!uiState.permissions.canScheduleExactAlarms) {
                                                    context.startActivity(
                                                        AlarmNotificationHelper.buildExactAlarmSettingsIntent(
                                                            context
                                                        )
                                                    )
                                                } else {
                                                    destination = AppDestination.SETTINGS
                                                }
                                            }
                                        )
                                    }

                                    AppDestination.SCHEDULE -> {
                                        ScheduleScreen(
                                            alarms = uiState.scheduledAlarms,
                                            defaultStudyMinutes = uiState.settings.defaultStudyMinutes,
                                            onSaveAlarm = viewModel::saveScheduledAlarm,
                                            onToggleAlarm = viewModel::toggleScheduledAlarm,
                                            onDeleteAlarm = viewModel::deleteScheduledAlarm,
                                            onStartBlockNow = { alarm ->
                                                viewModel.startScheduledBlockNow(alarm)
                                                destination = AppDestination.TIMER
                                            }
                                        )
                                    }

                                    AppDestination.HISTORY -> {
                                        HistoryScreen(
                                            history = uiState.history,
                                            timerStatus = uiState.snapshot.status,
                                            currentSessionType = uiState.snapshot.sessionType,
                                            onClearHistory = viewModel::clearHistory
                                        )
                                    }

                                    AppDestination.SETTINGS -> {
                                        SettingsScreen(
                                            settings = uiState.settings,
                                            permissions = uiState.permissions,
                                            showBackButton = false,
                                            onBack = { destination = AppDestination.TIMER },
                                            onUpdateDefaultStudy = viewModel::updateDefaultStudyMinutes,
                                            onUpdateDefaultBreak = viewModel::updateDefaultBreakMinutes,
                                            onToggleAlarmSound = viewModel::setAlarmSoundEnabled,
                                            onToggleVibration = viewModel::setVibrationEnabled,
                                            onToggleRoundEndTime = viewModel::setRoundEndTimeEnabled,
                                            onSelectRoundStepMinutes = viewModel::setRoundEndTimeStepMinutes,
                                            onRequestNotifications = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    !uiState.permissions.canPostNotifications
                                                ) {
                                                    notificationPermLauncher.launch(
                                                        Manifest.permission.POST_NOTIFICATIONS
                                                    )
                                                } else {
                                                    context.startActivity(
                                                        AlarmNotificationHelper.buildNotificationSettingsIntent(
                                                            context
                                                        )
                                                    )
                                                }
                                            },
                                            onRequestExactAlarms = {
                                                context.startActivity(
                                                    AlarmNotificationHelper.buildExactAlarmSettingsIntent(
                                                        context
                                                    )
                                                )
                                            },
                                            onRequestFullScreenIntent = {
                                                context.startActivity(
                                                    AlarmNotificationHelper.buildFullScreenIntentSettingsIntent(
                                                        context
                                                    )
                                                )
                                            },
                                            onPreviewAlarm = viewModel::triggerPreviewAlarm,
                                            onResetDefaults = viewModel::resetDefaultsTo5015
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
