package com.example.ui.alarm

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alarm.AlarmAlertPayload
import com.example.data.AlarmTriggerKind
import com.example.data.SessionType
import com.example.ui.components.DurationPickerSheet
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.BreakOrangeContainer
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueContainer
import com.example.ui.theme.StudyCyan
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeFormatters

@Composable
fun AlarmScreen(
    payload: AlarmAlertPayload,
    defaultStudyMinutes: Int,
    defaultBreakMinutes: Int,
    roundEndTimeEnabled: Boolean = false,
    roundEndTimeStepMinutes: Int = 5,
    onStartScheduledNow: () -> Unit,
    onStartStudy: (Int) -> Unit,
    onStartBreak: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val finishedSession = payload.sessionType
    val isScheduledStart = payload.triggerKind == AlarmTriggerKind.SCHEDULE_START
    val isScheduledEnd = payload.triggerKind == AlarmTriggerKind.SCHEDULE_END

    var nextStudyMinutes by remember(defaultStudyMinutes) { mutableIntStateOf(defaultStudyMinutes) }
    var nextBreakMinutes by remember(defaultBreakMinutes) { mutableIntStateOf(defaultBreakMinutes) }
    var editingTarget by remember { mutableStateOf<SessionType?>(null) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(15_000L)
        }
    }

    val primaryAccent = if (finishedSession == SessionType.STUDY) StudyBlue else BreakOrange
    val secondaryAccent = if (finishedSession == SessionType.STUDY) StudyCyan else BreakAmber

    val infiniteTransition = rememberInfiniteTransition(label = "alarmPulse")
    val pulseOuter by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseOuter"
    )
    val pulseOuterAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseOuterAlpha"
    )
    val pulseInner by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseInner"
    )

    val badgeText = when (payload.triggerKind) {
        AlarmTriggerKind.SCHEDULE_START -> stringResource(R.string.schedule_alarm_start_badge)
        AlarmTriggerKind.SCHEDULE_END -> stringResource(R.string.schedule_alarm_end_badge)
        AlarmTriggerKind.TIMER_COMPLETE -> stringResource(R.string.alarm_active_badge)
    }

    val headlineText = when (payload.triggerKind) {
        AlarmTriggerKind.SCHEDULE_START -> payload.label.ifBlank {
            stringResource(R.string.schedule_alarm_start_title_fallback)
        }
        AlarmTriggerKind.SCHEDULE_END -> payload.label.ifBlank {
            stringResource(R.string.schedule_alarm_end_title_fallback)
        }
        AlarmTriggerKind.TIMER_COMPLETE -> if (finishedSession == SessionType.STUDY) {
            stringResource(R.string.session_study_complete)
        } else {
            stringResource(R.string.session_break_over)
        }
    }

    val subtitleText = when {
        (isScheduledStart || isScheduledEnd) && payload.rangeText.isNotBlank() -> payload.rangeText
        finishedSession == SessionType.STUDY -> stringResource(R.string.session_study_complete_sub)
        else -> stringResource(R.string.session_break_over_sub)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.22f),
                        VoidBlack,
                        VoidBlack
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = primaryAccent.copy(alpha = 0.18f),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryAccent,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val baseR = size.minDimension * 0.34f
                        drawCircle(
                            color = primaryAccent.copy(alpha = pulseOuterAlpha),
                            radius = baseR * pulseOuter,
                            center = center
                        )
                        drawCircle(
                            color = primaryAccent.copy(alpha = 0.16f),
                            radius = baseR * pulseInner * 1.18f,
                            center = center
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(secondaryAccent, primaryAccent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isScheduledStart) Icons.Rounded.Schedule else Icons.Rounded.AlarmOn,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp),
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("alarm_title_text")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isScheduledStart) {
                    val remainingMin = if (payload.targetEndEpochMs > System.currentTimeMillis()) {
                        ((payload.targetEndEpochMs - System.currentTimeMillis() + 59_999L) / 60_000L)
                            .toInt()
                            .coerceAtLeast(1)
                    } else {
                        if (finishedSession == SessionType.STUDY) nextStudyMinutes else nextBreakMinutes
                    }
                    val endTimeFormatted = if (payload.targetEndEpochMs > 0L) {
                        TimeFormatters.formatEndTime(payload.targetEndEpochMs)
                    } else {
                        ""
                    }

                    Surface(
                        onClick = onStartScheduledNow,
                        shape = RoundedCornerShape(26.dp),
                        color = primaryAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .testTag("alarm_start_scheduled_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (finishedSession == SessionType.STUDY) {
                                            Icons.Rounded.School
                                        } else {
                                            Icons.Rounded.Coffee
                                        },
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            R.string.schedule_alarm_start_action,
                                            TimeFormatters.formatDurationHuman(remainingMin)
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (endTimeFormatted.isNotBlank()) {
                                        Text(
                                            text = stringResource(
                                                R.string.schedule_alarm_start_sub,
                                                endTimeFormatted
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                } else {
                    val studyEndFormatted = TimeFormatters.formatEndTime(
                        TimeFormatters.computeEffectiveEndTimeMs(
                            nowMs = nowEpochMs,
                            durationSeconds = nextStudyMinutes * 60,
                            roundEnabled = roundEndTimeEnabled,
                            roundStepMinutes = roundEndTimeStepMinutes
                        )
                    )
                    val breakEndFormatted = TimeFormatters.formatEndTime(
                        TimeFormatters.computeEffectiveEndTimeMs(
                            nowMs = nowEpochMs,
                            durationSeconds = nextBreakMinutes * 60,
                            roundEnabled = roundEndTimeEnabled,
                            roundStepMinutes = roundEndTimeStepMinutes
                        )
                    )

                    // Quick extend chips (+5 / +10 / +15 min) appear ONLY when a Study session ends
                    if (finishedSession == SessionType.STUDY) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.alarm_extend_study_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(5, 10, 15).forEach { extraMin ->
                                    Surface(
                                        onClick = { onStartStudy(extraMin) },
                                        shape = RoundedCornerShape(50),
                                        color = StudyBlueContainer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("alarm_extend_${extraMin}_button")
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.alarm_extend_minutes_chip, extraMin),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = StudyBlue,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AlarmNextSessionCard(
                        title = stringResource(R.string.start_study_label),
                        subtitle = stringResource(
                            R.string.alarm_session_pill_with_end,
                            stringResource(R.string.session_study),
                            nextStudyMinutes,
                            studyEndFormatted
                        ),
                        icon = Icons.Rounded.School,
                        accentColor = StudyBlue,
                        containerColor = if (finishedSession == SessionType.BREAK) StudyBlue else StudyBlueContainer,
                        isRecommended = finishedSession == SessionType.BREAK,
                        editContentDescription = stringResource(R.string.edit_next_study_cd),
                        onStartClick = { onStartStudy(nextStudyMinutes) },
                        onEditClick = { editingTarget = SessionType.STUDY },
                        startTestTag = "alarm_start_study_button",
                        editTestTag = "alarm_edit_study_button"
                    )

                    AlarmNextSessionCard(
                        title = stringResource(R.string.start_break_label),
                        subtitle = stringResource(
                            R.string.alarm_session_pill_with_end,
                            stringResource(R.string.session_break),
                            nextBreakMinutes,
                            breakEndFormatted
                        ),
                        icon = Icons.Rounded.Coffee,
                        accentColor = BreakOrange,
                        containerColor = if (finishedSession == SessionType.STUDY) BreakOrange else BreakOrangeContainer,
                        isRecommended = finishedSession == SessionType.STUDY,
                        editContentDescription = stringResource(R.string.edit_next_break_cd),
                        onStartClick = { onStartBreak(nextBreakMinutes) },
                        onEditClick = { editingTarget = SessionType.BREAK },
                        startTestTag = "alarm_start_break_button",
                        editTestTag = "alarm_edit_break_button"
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(52.dp)
                        .fillMaxWidth(0.7f)
                        .testTag("alarm_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.dismiss_alarm),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }

    val activeEdit = editingTarget
    if (activeEdit != null) {
        val isStudy = activeEdit == SessionType.STUDY
        val currentMinutes = if (isStudy) nextStudyMinutes else nextBreakMinutes
        DurationPickerSheet(
            title = stringResource(
                R.string.edit_current_session_title,
                stringResource(if (isStudy) R.string.session_study else R.string.session_break)
            ),
            subtitle = stringResource(R.string.edit_current_session_subtitle),
            initialMinutes = currentMinutes,
            accentColor = if (isStudy) StudyBlue else BreakOrange,
            quickPresets = if (isStudy) listOf(25, 45, 50, 60, 75, 90) else listOf(5, 10, 15, 20, 25, 30),
            confirmLabel = stringResource(R.string.action_apply),
            endTimeFormatRes = if (isStudy) {
                R.string.picker_study_ends_at
            } else {
                R.string.picker_break_ends_at
            },
            initialEndTimeEpochMs = nowEpochMs + currentMinutes * 60_000L,
            onConfirmEndTimeEpochMs = { targetEndMs ->
                val computedMinutes = ((targetEndMs - System.currentTimeMillis() + 59_999L) / 60_000L)
                    .toInt()
                    .coerceIn(
                        com.example.data.TimerSettings.MIN_DURATION_MINUTES,
                        com.example.data.TimerSettings.MAX_DURATION_MINUTES
                    )
                if (isStudy) {
                    nextStudyMinutes = computedMinutes
                } else {
                    nextBreakMinutes = computedMinutes
                }
                editingTarget = null
            },
            onDismiss = { editingTarget = null },
            onConfirm = { newMinutes ->
                if (isStudy) {
                    nextStudyMinutes = newMinutes
                } else {
                    nextBreakMinutes = newMinutes
                }
                editingTarget = null
            }
        )
    }
}

@Composable
private fun AlarmNextSessionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    isRecommended: Boolean,
    editContentDescription: String,
    onStartClick: () -> Unit,
    onEditClick: () -> Unit,
    startTestTag: String,
    editTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = onStartClick,
            shape = RoundedCornerShape(26.dp),
            color = containerColor,
            modifier = Modifier
                .weight(1f)
                .height(74.dp)
                .testTag(startTestTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isRecommended) Color.White.copy(alpha = 0.2f)
                                else accentColor.copy(alpha = 0.2f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isRecommended) TextPrimary else accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isRecommended) TextPrimary.copy(alpha = 0.85f) else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SurfaceCard,
            modifier = Modifier.size(width = 60.dp, height = 74.dp)
        ) {
            IconButton(
                onClick = onEditClick,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(editTestTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = editContentDescription,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
