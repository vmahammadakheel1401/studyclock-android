package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PermissionStatus
import com.example.data.SessionType
import com.example.data.TimerSettings
import com.example.ui.components.DurationPickerSheet
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenContainer
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun SettingsScreen(
    settings: TimerSettings,
    permissions: PermissionStatus,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onUpdateDefaultStudy: (Int) -> Unit,
    onUpdateDefaultBreak: (Int) -> Unit,
    onToggleAlarmSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onToggleRoundEndTime: (Boolean) -> Unit,
    onSelectRoundStepMinutes: (Int) -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestExactAlarms: () -> Unit,
    onRequestFullScreenIntent: () -> Unit,
    onPreviewAlarm: () -> Unit,
    onResetDefaults: () -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    var editingDefaultType by remember { mutableStateOf<SessionType?>(null) }

    Scaffold(
        containerColor = VoidBlack,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (showBackButton) 8.dp else 24.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Default Intervals Section
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_defaults))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGroupCard {
                        DefaultDurationRow(
                            icon = Icons.Rounded.School,
                            iconTint = StudyBlue,
                            title = stringResource(R.string.settings_default_study),
                            minutes = settings.defaultStudyMinutes,
                            onClick = { editingDefaultType = SessionType.STUDY },
                            testTag = "setting_default_study_row"
                        )
                        RowDivider()
                        DefaultDurationRow(
                            icon = Icons.Rounded.Coffee,
                            iconTint = BreakOrange,
                            title = stringResource(R.string.settings_default_break),
                            minutes = settings.defaultBreakMinutes,
                            onClick = { editingDefaultType = SessionType.BREAK },
                            testTag = "setting_default_break_row"
                        )
                        RowDivider()
                        ToggleSettingRow(
                            icon = Icons.Rounded.Schedule,
                            iconTint = StudyBlue,
                            title = stringResource(R.string.settings_round_end_time),
                            subtitle = stringResource(R.string.settings_round_end_time_desc),
                            checked = settings.roundEndTimeEnabled,
                            onCheckedChange = onToggleRoundEndTime,
                            testTag = "setting_round_end_time_switch"
                        )
                        if (settings.roundEndTimeEnabled) {
                            RoundStepSelectorRow(
                                selectedStep = settings.roundEndTimeStepMinutes,
                                onSelectStep = onSelectRoundStepMinutes
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_section_defaults_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                // Alarm Sound & Vibration Section
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_alert))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGroupCard {
                        ToggleSettingRow(
                            icon = Icons.Rounded.VolumeUp,
                            iconTint = StudyBlue,
                            title = stringResource(R.string.settings_alarm_sound),
                            subtitle = stringResource(R.string.settings_alarm_sound_desc),
                            checked = settings.alarmSoundEnabled,
                            onCheckedChange = onToggleAlarmSound,
                            testTag = "setting_sound_switch"
                        )
                        RowDivider()
                        ToggleSettingRow(
                            icon = Icons.Rounded.Vibration,
                            iconTint = BreakOrange,
                            title = stringResource(R.string.settings_vibration),
                            subtitle = stringResource(R.string.settings_vibration_desc),
                            checked = settings.vibrationEnabled,
                            onCheckedChange = onToggleVibration,
                            testTag = "setting_vibration_switch"
                        )
                    }
                }

                // Permissions Section
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_permissions))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGroupCard {
                        PermissionSettingRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = stringResource(R.string.settings_notifications_perm),
                            granted = permissions.canPostNotifications,
                            grantedDesc = stringResource(R.string.settings_notifications_perm_desc_granted),
                            deniedDesc = stringResource(R.string.settings_notifications_perm_desc_denied),
                            onClick = onRequestNotifications,
                            testTag = "setting_perm_notifications"
                        )
                        RowDivider()
                        PermissionSettingRow(
                            icon = Icons.Rounded.Alarm,
                            title = stringResource(R.string.settings_exact_alarm_perm),
                            granted = permissions.canScheduleExactAlarms,
                            grantedDesc = stringResource(R.string.settings_exact_alarm_perm_desc_granted),
                            deniedDesc = stringResource(R.string.settings_exact_alarm_perm_desc_denied),
                            onClick = onRequestExactAlarms,
                            testTag = "setting_perm_exact_alarm"
                        )
                        RowDivider()
                        PermissionSettingRow(
                            icon = Icons.Rounded.Fullscreen,
                            title = stringResource(R.string.settings_fullscreen_perm),
                            granted = permissions.canUseFullScreenIntent,
                            grantedDesc = stringResource(R.string.settings_fullscreen_perm_desc_granted),
                            deniedDesc = stringResource(R.string.settings_fullscreen_perm_desc_denied),
                            onClick = onRequestFullScreenIntent,
                            testTag = "setting_perm_fullscreen"
                        )
                    }
                }

                // Verification / Utilities Section
                item {
                    SettingsSectionHeader(stringResource(R.string.settings_section_test))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGroupCard {
                        ActionSettingRow(
                            icon = Icons.Rounded.Alarm,
                            iconTint = StudyBlue,
                            title = stringResource(R.string.settings_preview_alarm),
                            subtitle = stringResource(R.string.settings_preview_alarm_desc),
                            onClick = onPreviewAlarm,
                            testTag = "setting_preview_alarm_row"
                        )
                        RowDivider()
                        ActionSettingRow(
                            icon = Icons.Rounded.RestartAlt,
                            iconTint = BreakOrange,
                            title = stringResource(R.string.settings_reset_defaults),
                            subtitle = null,
                            onClick = onResetDefaults,
                            testTag = "setting_reset_defaults_row"
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    val activeEdit = editingDefaultType
    if (activeEdit != null) {
        val isStudy = activeEdit == SessionType.STUDY
        DurationPickerSheet(
            title = stringResource(
                if (isStudy) R.string.edit_default_study_title else R.string.edit_default_break_title
            ),
            subtitle = stringResource(R.string.edit_default_subtitle),
            initialMinutes = if (isStudy) settings.defaultStudyMinutes else settings.defaultBreakMinutes,
            accentColor = if (isStudy) StudyBlue else BreakOrange,
            quickPresets = if (isStudy) listOf(25, 45, 50, 60, 75, 90) else listOf(5, 10, 15, 20, 25, 30),
            confirmLabel = stringResource(R.string.action_save),
            endTimeFormatRes = if (isStudy) {
                R.string.picker_study_ends_at
            } else {
                R.string.picker_break_ends_at
            },
            onDismiss = { editingDefaultType = null },
            onConfirm = { newMinutes ->
                if (isStudy) {
                    onUpdateDefaultStudy(newMinutes)
                } else {
                    onUpdateDefaultBreak(newMinutes)
                }
                editingDefaultType = null
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = HairlineBorder,
        thickness = 1.dp,
        modifier = Modifier.padding(start = 68.dp, end = 16.dp)
    )
}

@Composable
private fun DefaultDurationRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    minutes: Int,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon = icon, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = iconTint.copy(alpha = 0.16f)
        ) {
            Text(
                text = stringResource(R.string.duration_minutes_short, minutes),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = iconTint,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ToggleSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon = icon, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = iconTint,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceElevated,
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionSettingRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    grantedDesc: String,
    deniedDesc: String,
    onClick: () -> Unit,
    testTag: String
) {
    val badgeColor = if (granted) StatusGreen else BreakOrange
    val badgeBg = if (granted) StatusGreenContainer else BreakOrange.copy(alpha = 0.16f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon = icon, tint = badgeColor)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = if (granted) grantedDesc else deniedDesc,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = badgeBg
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        if (granted) R.string.settings_status_allowed else R.string.settings_status_action
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
            }
        }
    }
}

@Composable
private fun ActionSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon = icon, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun RoundStepSelectorRow(
    selectedStep: Int,
    onSelectStep: (Int) -> Unit
) {
    val sampleRawMs = remember {
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 9)
            set(java.util.Calendar.MINUTE, 43)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val sampleRoundedMs = remember(selectedStep) {
        com.example.util.TimeFormatters.roundEndTimeEpochMs(
            rawEndEpochMs = sampleRawMs,
            stepMinutes = selectedStep,
            nowMs = sampleRawMs - 50 * 60_000L
        )
    }
    val exampleText = stringResource(
        R.string.settings_round_example_format,
        com.example.util.TimeFormatters.formatEndTime(sampleRawMs),
        com.example.util.TimeFormatters.formatEndTime(sampleRoundedMs)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 70.dp, end = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimerSettings.ROUND_STEP_OPTIONS.forEach { step ->
                val isSelected = step == selectedStep
                Surface(
                    onClick = { onSelectStep(step) },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) StudyBlue.copy(alpha = 0.22f) else SurfaceElevated,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("setting_round_step_$step")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.duration_minutes_short, step),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) StudyBlue else TextSecondary
                        )
                    }
                }
            }
        }
        Text(
            text = exampleText,
            style = MaterialTheme.typography.labelSmall,
            color = StudyBlue
        )
    }
}

@Composable
private fun IconBubble(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}
