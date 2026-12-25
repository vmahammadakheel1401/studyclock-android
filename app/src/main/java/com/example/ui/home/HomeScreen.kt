package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SessionType
import com.example.data.TimerStatus
import com.example.ui.components.DurationPickerSheet
import com.example.ui.components.TimerDial
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.BreakOrangeContainer
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueContainer
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeFormatters
import com.example.viewmodel.StudyClockUiState

@Composable
fun HomeScreen(
    uiState: StudyClockUiState,
    onStartOrPause: () -> Unit,
    onReset: () -> Unit,
    onSelectSession: (SessionType) -> Unit,
    onEndBreakAndStartStudy: () -> Unit,
    onAdjustCurrentMinutes: (Int) -> Unit,
    onAdjustCurrentEndTime: (Long) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenSettings: () -> Unit,
    onFixPermissions: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var showEditPicker by remember { mutableStateOf(false) }

    val snapshot = uiState.snapshot
    val settings = uiState.settings
    val accentColor by animateColorAsState(
        targetValue = if (snapshot.sessionType == SessionType.STUDY) StudyBlue else BreakOrange,
        animationSpec = tween(320),
        label = "homeAccent"
    )

    val currentPickerInitialMinutes = remember(snapshot, uiState.displayRemainingSeconds) {
        if (snapshot.status == TimerStatus.IDLE) {
            (snapshot.sessionTotalSeconds / 60).coerceIn(1, 180)
        } else {
            ((uiState.displayRemainingSeconds + 59) / 60).coerceIn(1, 180)
        }
    }

    val nextActiveRangeLabel = remember(uiState.scheduledAlarms) {
        val enabledAlarms = uiState.scheduledAlarms.filter { it.enabled }
        val next = enabledAlarms.minByOrNull { alarm ->
            val w = TimeFormatters.computeNextWindowTimes(alarm)
            if (w.isCurrentlyActive) w.endEpochMs else w.startEpochMs
        }
        next?.let { alarm ->
            "${TimeFormatters.formatClockTime(alarm.startHour, alarm.startMinute)}–${
                TimeFormatters.formatClockTime(alarm.endHour, alarm.endMinute)
            }"
        }
    }

    Scaffold(
        containerColor = VoidBlack,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            HomeTopBar(
                completedToday = snapshot.completedStudyToday,
                nextScheduleLabel = nextActiveRangeLabel,
                onOpenSchedule = onOpenSchedule,
                onOpenSettings = onOpenSettings
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val availableHeight = maxHeight
            val isLandscapeWide = maxWidth > 620.dp && maxWidth > maxHeight

            if (isLandscapeWide) {
                // Canonical wide/landscape two-column layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        TimerDial(
                            sessionType = snapshot.sessionType,
                            status = snapshot.status,
                            remainingSeconds = uiState.displayRemainingSeconds,
                            progress = uiState.displayProgress,
                            endTimeEpochMs = snapshot.endTimeEpochMs,
                            roundEndTimeEnabled = settings.roundEndTimeEnabled,
                            roundEndTimeStepMinutes = settings.roundEndTimeStepMinutes,
                            onEditDurationClick = { showEditPicker = true },
                            modifier = Modifier.size(minOf(availableHeight * 0.85f, 340.dp))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 420.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        PermissionWarningBanner(
                            visible = !uiState.permissions.canPostNotifications ||
                                !uiState.permissions.canScheduleExactAlarms,
                            onFixClick = onFixPermissions
                        )

                        SessionSegmentSelector(
                            selectedType = snapshot.sessionType,
                            defaultStudyMinutes = settings.defaultStudyMinutes,
                            defaultBreakMinutes = settings.defaultBreakMinutes,
                            lockBreakTab = snapshot.sessionType == SessionType.STUDY &&
                                snapshot.status == TimerStatus.RUNNING,
                            onSelectSession = { type ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectSession(type)
                            }
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        TimerControlRow(
                            status = snapshot.status,
                            accentColor = accentColor,
                            onStartOrPause = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStartOrPause()
                            },
                            onReset = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onReset()
                            },
                            onEdit = { showEditPicker = true }
                        )

                        EndBreakStartStudyButton(
                            visible = snapshot.sessionType == SessionType.BREAK &&
                                (snapshot.status == TimerStatus.RUNNING || snapshot.status == TimerStatus.PAUSED),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEndBreakAndStartStudy()
                            },
                            modifier = Modifier.padding(top = 18.dp)
                        )
                    }
                }
            } else {
                // Classic vertical Vivo Clock portrait layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 460.dp)
                        .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PermissionWarningBanner(
                        visible = !uiState.permissions.canPostNotifications ||
                            !uiState.permissions.canScheduleExactAlarms,
                        onFixClick = onFixPermissions
                    )

                    Spacer(modifier = Modifier.weight(0.55f))

                    TimerDial(
                        sessionType = snapshot.sessionType,
                        status = snapshot.status,
                        remainingSeconds = uiState.displayRemainingSeconds,
                        progress = uiState.displayProgress,
                        endTimeEpochMs = snapshot.endTimeEpochMs,
                        roundEndTimeEnabled = settings.roundEndTimeEnabled,
                        roundEndTimeStepMinutes = settings.roundEndTimeStepMinutes,
                        onEditDurationClick = { showEditPicker = true },
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .widthIn(max = 350.dp)
                    )

                    Spacer(modifier = Modifier.weight(0.75f))

                    SessionSegmentSelector(
                        selectedType = snapshot.sessionType,
                        defaultStudyMinutes = settings.defaultStudyMinutes,
                        defaultBreakMinutes = settings.defaultBreakMinutes,
                        lockBreakTab = snapshot.sessionType == SessionType.STUDY &&
                            snapshot.status == TimerStatus.RUNNING,
                        onSelectSession = { type ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectSession(type)
                        }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    TimerControlRow(
                        status = snapshot.status,
                        accentColor = accentColor,
                        onStartOrPause = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onStartOrPause()
                        },
                        onReset = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReset()
                        },
                        onEdit = { showEditPicker = true }
                    )

                    EndBreakStartStudyButton(
                        visible = snapshot.sessionType == SessionType.BREAK &&
                            (snapshot.status == TimerStatus.RUNNING || snapshot.status == TimerStatus.PAUSED),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEndBreakAndStartStudy()
                        },
                        modifier = Modifier.padding(top = 18.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showEditPicker) {
        val label = if (snapshot.sessionType == SessionType.STUDY) {
            stringResource(R.string.session_study)
        } else {
            stringResource(R.string.session_break)
        }
        val presets = if (snapshot.sessionType == SessionType.STUDY) {
            listOf(25, 45, 50, 60, 75, 90)
        } else {
            listOf(5, 10, 15, 20, 25, 30)
        }
        val existingEndMs = if (snapshot.status == TimerStatus.RUNNING && snapshot.endTimeEpochMs > 0L) {
            snapshot.endTimeEpochMs
        } else {
            System.currentTimeMillis() + uiState.displayRemainingSeconds.coerceAtLeast(60) * 1000L
        }
        DurationPickerSheet(
            title = stringResource(R.string.edit_current_session_title, label),
            subtitle = stringResource(R.string.edit_current_session_subtitle),
            initialMinutes = currentPickerInitialMinutes,
            accentColor = accentColor,
            quickPresets = presets,
            confirmLabel = stringResource(R.string.action_apply),
            endTimeFormatRes = if (snapshot.sessionType == SessionType.BREAK) {
                R.string.picker_break_ends_at
            } else {
                R.string.picker_study_ends_at
            },
            initialEndTimeEpochMs = existingEndMs,
            startInEndTimeMode = snapshot.status == TimerStatus.RUNNING,
            onConfirmEndTimeEpochMs = { targetEndMs ->
                showEditPicker = false
                onAdjustCurrentEndTime(targetEndMs)
            },
            onDismiss = { showEditPicker = false },
            onConfirm = { newMinutes ->
                showEditPicker = false
                onAdjustCurrentMinutes(newMinutes)
            }
        )
    }
}

@Composable
private fun HomeTopBar(
    completedToday: Int,
    nextScheduleLabel: String?,
    onOpenSchedule: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            if (completedToday > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = StudyBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = stringResource(R.string.cycles_completed_format, completedToday),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        if (nextScheduleLabel != null) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenSchedule)
                    .testTag("home_next_schedule_chip"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = StudyBlueContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = StudyBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = nextScheduleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                color = SurfaceCard,
                modifier = Modifier.testTag("settings_button_surface")
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionWarningBanner(
    visible: Boolean,
    onFixClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BreakOrangeContainer.copy(alpha = 0.72f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clickable(onClick = onFixClick)
                .testTag("permission_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = BreakOrange,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.perm_banner_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.perm_banner_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = BreakOrange.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = stringResource(R.string.perm_banner_action),
                        style = MaterialTheme.typography.labelMedium,
                        color = BreakOrange,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EndBreakStartStudyButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(50),
            color = StudyBlueContainer,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("end_break_start_study_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = StudyBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.end_break_start_study_label),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SessionSegmentSelector(
    selectedType: SessionType,
    defaultStudyMinutes: Int,
    defaultBreakMinutes: Int,
    lockBreakTab: Boolean = false,
    onSelectSession: (SessionType) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_selector")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SegmentOption(
                label = stringResource(
                    R.string.session_duration_pill,
                    stringResource(R.string.session_study),
                    defaultStudyMinutes
                ),
                icon = Icons.Rounded.School,
                selected = selectedType == SessionType.STUDY,
                enabled = true,
                locked = false,
                selectedBg = StudyBlueContainer,
                selectedTint = StudyBlue,
                onClick = { onSelectSession(SessionType.STUDY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("select_study_tab")
            )
            SegmentOption(
                label = stringResource(
                    R.string.session_duration_pill,
                    stringResource(R.string.session_break),
                    defaultBreakMinutes
                ),
                icon = Icons.Rounded.Coffee,
                selected = selectedType == SessionType.BREAK,
                enabled = !lockBreakTab,
                locked = lockBreakTab,
                selectedBg = BreakOrangeContainer,
                selectedTint = BreakOrange,
                onClick = { onSelectSession(SessionType.BREAK) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("select_break_tab")
            )
        }
    }
}

@Composable
private fun SegmentOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    enabled: Boolean = true,
    locked: Boolean = false,
    selectedBg: Color,
    selectedTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedBg else Color.Transparent,
        animationSpec = tween(250),
        label = "segmentBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedTint else TextSecondary,
        animationSpec = tween(250),
        label = "segmentContent"
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (locked) Icons.Rounded.Lock else icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp
            ),
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TimerControlRow(
    status: TimerStatus,
    accentColor: Color,
    onStartOrPause: () -> Unit,
    onReset: () -> Unit,
    onEdit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        // Reset button
        Surface(
            onClick = onReset,
            shape = CircleShape,
            color = SurfaceCard,
            modifier = Modifier
                .size(64.dp)
                .testTag("reset_timer_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_reset),
                    tint = if (status == TimerStatus.IDLE) TextSecondary else TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // Primary Start / Pause / Resume pill button
        val isRunning = status == TimerStatus.RUNNING
        val primaryLabel = when (status) {
            TimerStatus.RUNNING -> stringResource(R.string.action_pause)
            TimerStatus.PAUSED -> stringResource(R.string.action_resume)
            else -> stringResource(R.string.action_start)
        }
        val primaryIcon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow

        Button(
            onClick = onStartOrPause,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) SurfaceElevated else accentColor,
                contentColor = TextPrimary
            ),
            modifier = Modifier
                .height(68.dp)
                .widthIn(min = 160.dp)
                .testTag("start_pause_button")
        ) {
            Icon(
                imageVector = primaryIcon,
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp
                )
            )
        }

        // Quick Edit current session duration button
        Surface(
            onClick = onEdit,
            shape = CircleShape,
            color = SurfaceCard,
            modifier = Modifier
                .size(64.dp)
                .testTag("edit_duration_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.action_edit_duration),
                    tint = TextPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}
