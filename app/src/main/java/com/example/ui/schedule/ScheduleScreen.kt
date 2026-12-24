package com.example.ui.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ScheduledAlarm
import com.example.data.SessionType
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeFormatters
import kotlinx.coroutines.delay

@Composable
fun ScheduleScreen(
    alarms: List<ScheduledAlarm>,
    defaultStudyMinutes: Int,
    onSaveAlarm: (ScheduledAlarm) -> Unit,
    onToggleAlarm: (Int, Boolean) -> Unit,
    onDeleteAlarm: (Int) -> Unit,
    onStartBlockNow: (ScheduledAlarm) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSheet by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<ScheduledAlarm?>(null) }

    // Refresh relative countdown strings gently every 30s while visible
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val activeCount = alarms.count { it.enabled }

    Scaffold(
        modifier = modifier,
        containerColor = VoidBlack,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.schedule_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = when {
                    alarms.isEmpty() -> stringResource(R.string.schedule_subtitle_empty)
                    activeCount == 0 -> stringResource(R.string.schedule_subtitle_none_active)
                    else -> stringResource(R.string.schedule_subtitle_count, activeCount)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        },
        floatingActionButton = {
            if (alarms.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingAlarm = null
                        showSheet = true
                    },
                    containerColor = StudyBlue,
                    contentColor = TextPrimary,
                    shape = RoundedCornerShape(50),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.schedule_new_alarm),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("add_scheduled_alarm_fab")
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
            if (alarms.isEmpty()) {
                ScheduleEmptyState(
                    onCreateClick = {
                        editingAlarm = null
                        showSheet = true
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 6.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = alarms, key = { it.id }) { alarm ->
                        ScheduledAlarmCard(
                            alarm = alarm,
                            nowMs = nowEpochMs,
                            onToggle = { enabled -> onToggleAlarm(alarm.id, enabled) },
                            onEdit = {
                                editingAlarm = alarm
                                showSheet = true
                            },
                            onStartNow = { onStartBlockNow(alarm) }
                        )
                    }
                }
            }
        }
    }

    if (showSheet) {
        ScheduledAlarmSheet(
            existingAlarm = editingAlarm,
            defaultStudyMinutes = defaultStudyMinutes,
            onDismiss = { showSheet = false },
            onSave = { saved ->
                onSaveAlarm(saved)
                showSheet = false
            },
            onDelete = if (editingAlarm != null) {
                { id ->
                    onDeleteAlarm(id)
                    showSheet = false
                }
            } else {
                null
            }
        )
    }
}

@Composable
private fun ScheduleEmptyState(
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .widthIn(max = 420.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(StudyBlue.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = null,
                tint = StudyBlue,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = stringResource(R.string.schedule_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.schedule_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onCreateClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudyBlue,
                contentColor = TextPrimary
            ),
            modifier = Modifier
                .height(54.dp)
                .testTag("create_first_alarm_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.schedule_create_first),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun ScheduledAlarmCard(
    alarm: ScheduledAlarm,
    nowMs: Long,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onStartNow: () -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = if (!alarm.enabled) TextSecondary
        else if (alarm.sessionType == SessionType.STUDY) StudyBlue else BreakOrange,
        animationSpec = tween(220),
        label = "alarmCardAccent"
    )
    val contentAlpha = if (alarm.enabled) 1f else 0.58f
    val (startDigits, startPeriod) = TimeFormatters.formatClockTimeParts(alarm.startHour, alarm.startMinute)
    val (endDigits, endPeriod) = TimeFormatters.formatClockTimeParts(alarm.endHour, alarm.endMinute)
    val window = remember(alarm, nowMs) { TimeFormatters.computeNextWindowTimes(alarm, nowMs) }

    val statusText = when {
        !alarm.enabled -> stringResource(R.string.schedule_status_off)
        window.isCurrentlyActive -> stringResource(
            R.string.schedule_status_active_ends,
            TimeFormatters.formatClockTime(alarm.endHour, alarm.endMinute)
        )
        window.isTomorrow -> stringResource(
            R.string.schedule_status_tomorrow,
            TimeFormatters.formatClockTime(alarm.startHour, alarm.startMinute)
        )
        else -> stringResource(
            R.string.schedule_status_starts_in,
            TimeFormatters.formatRelativeDuration(window.startEpochMs - nowMs)
        )
    }

    val displayLabel = alarm.label.ifBlank {
        stringResource(
            if (alarm.sessionType == SessionType.STUDY) R.string.schedule_label_default_study
            else R.string.schedule_label_default_break
        )
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("scheduled_alarm_card_${alarm.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Top row: Session chip + Repeat badge + Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha)
                ) {
                    Icon(
                        imageVector = if (alarm.sessionType == SessionType.STUDY) {
                            Icons.Rounded.School
                        } else {
                            Icons.Rounded.Coffee
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (alarm.repeatDaily) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SurfaceElevated
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.schedule_daily_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = TextPrimary,
                        checkedTrackColor = if (alarm.sessionType == SessionType.STUDY) StudyBlue else BreakOrange,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = SurfaceElevated,
                        uncheckedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("scheduled_alarm_switch_${alarm.id}")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Prominent start -> end time display
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(contentAlpha)
            ) {
                Text(
                    text = startDigits,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = startPeriod,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .size(20.dp)
                )

                Text(
                    text = endDigits,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = endPeriod,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Footer metadata: Duration + countdown status + quick Start button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = TimeFormatters.formatDurationHuman(alarm.durationMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (alarm.enabled && window.isCurrentlyActive) StatusGreen else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onStartNow,
                    shape = RoundedCornerShape(50),
                    color = SurfaceElevated,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("scheduled_alarm_start_now_${alarm.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (alarm.sessionType == SessionType.STUDY) StudyBlue else BreakOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_start),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
