package com.example.ui.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ScheduledAlarm
import com.example.data.SessionType
import com.example.ui.theme.AlarmRed
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.BreakOrangeContainer
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueContainer
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.TimeFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledAlarmSheet(
    existingAlarm: ScheduledAlarm?,
    defaultStudyMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (ScheduledAlarm) -> Unit,
    onDelete: ((Int) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialStart = remember(existingAlarm) {
        if (existingAlarm != null) {
            existingAlarm.startHour to existingAlarm.startMinute
        } else {
            val cal = java.util.Calendar.getInstance()
            cal.get(java.util.Calendar.HOUR_OF_DAY) to cal.get(java.util.Calendar.MINUTE)
        }
    }
    val initialEnd = remember(existingAlarm, initialStart, defaultStudyMinutes) {
        if (existingAlarm != null) {
            existingAlarm.endHour to existingAlarm.endMinute
        } else {
            TimeFormatters.addMinutesToClock(
                initialStart.first,
                initialStart.second,
                defaultStudyMinutes.coerceIn(10, 120)
            )
        }
    }

    var sessionType by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.sessionType ?: SessionType.STUDY)
    }
    var label by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.label ?: "")
    }
    var startHour by remember(existingAlarm) { mutableIntStateOf(initialStart.first) }
    var startMinute by remember(existingAlarm) { mutableIntStateOf(initialStart.second) }
    var endHour by remember(existingAlarm) { mutableIntStateOf(initialEnd.first) }
    var endMinute by remember(existingAlarm) { mutableIntStateOf(initialEnd.second) }
    var repeatDaily by remember(existingAlarm) {
        mutableStateOf(existingAlarm?.repeatDaily ?: false)
    }

    var userEditedStart by remember(existingAlarm) { mutableStateOf(existingAlarm != null) }
    var userEditedEnd by remember(existingAlarm) { mutableStateOf(existingAlarm != null) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    // Keep the Start time synced to the device's live clock while adding a new block until edited
    androidx.compose.runtime.LaunchedEffect(existingAlarm, userEditedStart, userEditedEnd, defaultStudyMinutes) {
        if (existingAlarm != null || userEditedStart) return@LaunchedEffect
        while (true) {
            val cal = java.util.Calendar.getInstance()
            val liveH = cal.get(java.util.Calendar.HOUR_OF_DAY)
            val liveM = cal.get(java.util.Calendar.MINUTE)
            if (liveH != startHour || liveM != startMinute) {
                startHour = liveH
                startMinute = liveM
                if (!userEditedEnd) {
                    val shifted = TimeFormatters.addMinutesToClock(
                        liveH,
                        liveM,
                        defaultStudyMinutes.coerceIn(10, 120)
                    )
                    endHour = shifted.first
                    endMinute = shifted.second
                }
            }
            val delayMs = ((60 - cal.get(java.util.Calendar.SECOND)).coerceIn(1, 60)) * 1000L
            kotlinx.coroutines.delay(delayMs)
        }
    }

    val accentColor by animateColorAsState(
        targetValue = if (sessionType == SessionType.STUDY) StudyBlue else BreakOrange,
        animationSpec = tween(250),
        label = "sheetAccent"
    )

    val previewAlarm = ScheduledAlarm(
        id = existingAlarm?.id ?: 0,
        label = label.trim(),
        sessionType = sessionType,
        startHour = startHour,
        startMinute = startMinute,
        endHour = endHour,
        endMinute = endMinute,
        enabled = true,
        repeatDaily = repeatDaily
    )
    val isValidRange = previewAlarm.durationMinutes > 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard,
        contentColor = TextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HairlineBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (existingAlarm == null) R.string.schedule_sheet_new_title
                        else R.string.schedule_sheet_edit_title
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                if (existingAlarm != null && onDelete != null) {
                    IconButton(
                        onClick = { onDelete(existingAlarm.id) },
                        modifier = Modifier.testTag("schedule_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.schedule_delete_cd),
                            tint = AlarmRed
                        )
                    }
                }
            }

            // Study / Break type toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceDark)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TypeChip(
                    label = stringResource(R.string.session_study),
                    icon = Icons.Rounded.School,
                    selected = sessionType == SessionType.STUDY,
                    selectedBg = StudyBlueContainer,
                    selectedTint = StudyBlue,
                    onClick = { sessionType = SessionType.STUDY },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("schedule_type_study")
                )
                TypeChip(
                    label = stringResource(R.string.session_break),
                    icon = Icons.Rounded.Coffee,
                    selected = sessionType == SessionType.BREAK,
                    selectedBg = BreakOrangeContainer,
                    selectedTint = BreakOrange,
                    onClick = { sessionType = SessionType.BREAK },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("schedule_type_break")
                )
            }

            // Start -> End time cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimeSlotCard(
                    title = stringResource(R.string.schedule_start_label),
                    hour24 = startHour,
                    minute = startMinute,
                    accentColor = accentColor,
                    onClick = { pickingStart = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("schedule_pick_start_card")
                )

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(22.dp)
                )

                TimeSlotCard(
                    title = stringResource(R.string.schedule_end_label),
                    hour24 = endHour,
                    minute = endMinute,
                    accentColor = accentColor,
                    onClick = { pickingEnd = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("schedule_pick_end_card")
                )
            }

            // Live duration pill + error notice
            if (isValidRange) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.schedule_duration_format,
                                    TimeFormatters.formatDurationHuman(previewAlarm.durationMinutes)
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = accentColor
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.schedule_same_time_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = AlarmRed
                )
            }

            // Quick length chips (updates End relative to Start in 1 tap)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.schedule_quick_length_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                val lengths = if (sessionType == SessionType.STUDY) {
                    listOf(30, 45, 50, 60, 90, 120)
                } else {
                    listOf(10, 15, 20, 30, 45)
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(lengths) { minutes ->
                        val isMatch = previewAlarm.durationMinutes == minutes
                        Surface(
                            onClick = {
                                userEditedEnd = true
                                val nextEnd = TimeFormatters.addMinutesToClock(
                                    startHour,
                                    startMinute,
                                    minutes
                                )
                                endHour = nextEnd.first
                                endMinute = nextEnd.second
                            },
                            shape = RoundedCornerShape(50),
                            color = if (isMatch) accentColor.copy(alpha = 0.22f) else SurfaceElevated,
                            modifier = Modifier.testTag("schedule_length_chip_$minutes")
                        ) {
                            Text(
                                text = TimeFormatters.formatDurationHuman(minutes),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isMatch) accentColor else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Optional label
            OutlinedTextField(
                value = label,
                onValueChange = { if (it.length <= 40) label = it },
                label = { Text(stringResource(R.string.schedule_label_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = HairlineBorder,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = TextSecondary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = accentColor,
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_label_input")
            )

            // Repeat daily toggle
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { repeatDaily = !repeatDaily }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.schedule_repeat_daily),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.schedule_repeat_daily_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = repeatDaily,
                        onCheckedChange = { repeatDaily = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = accentColor,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = SurfaceElevated,
                            uncheckedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.testTag("schedule_repeat_switch")
                    )
                }
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                }

                Button(
                    onClick = { onSave(previewAlarm) },
                    enabled = isValidRange,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(54.dp)
                        .testTag("schedule_save_button")
                ) {
                    Text(
                        text = stringResource(R.string.schedule_save),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }

    if (pickingStart) {
        ClockTimePickerDialog(
            title = stringResource(R.string.schedule_pick_start_title),
            initialHour = startHour,
            initialMinute = startMinute,
            accentColor = accentColor,
            onDismiss = { pickingStart = false },
            onConfirm = { h, m ->
                val prevDuration = previewAlarm.durationMinutes.takeIf { it > 0 } ?: 50
                userEditedStart = true
                startHour = h
                startMinute = m
                if (existingAlarm == null && !userEditedEnd) {
                    val shifted = TimeFormatters.addMinutesToClock(h, m, prevDuration)
                    endHour = shifted.first
                    endMinute = shifted.second
                }
                pickingStart = false
            }
        )
    }

    if (pickingEnd) {
        ClockTimePickerDialog(
            title = stringResource(R.string.schedule_pick_end_title),
            initialHour = endHour,
            initialMinute = endMinute,
            accentColor = accentColor,
            onDismiss = { pickingEnd = false },
            onConfirm = { h, m ->
                userEditedEnd = true
                endHour = h
                endMinute = m
                pickingEnd = false
            }
        )
    }
}

@Composable
private fun TypeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    selectedBg: Color,
    selectedTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) selectedTint else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) TextPrimary else TextSecondary
        )
    }
}

@Composable
private fun TimeSlotCard(
    title: String,
    hour24: Int,
    minute: Int,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (digits, period) = TimeFormatters.formatClockTimeParts(hour24, minute)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = SurfaceDark,
        modifier = modifier
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = 0.28f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                letterSpacing = 1.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = digits,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 30.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = period,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClockTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = false
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = SurfaceCard,
            tonalElevation = 0.dp,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = SurfaceDark,
                        selectorColor = accentColor,
                        containerColor = SurfaceCard,
                        periodSelectorBorderColor = HairlineBorder,
                        periodSelectorSelectedContainerColor = accentColor.copy(alpha = 0.24f),
                        periodSelectorUnselectedContainerColor = SurfaceDark,
                        periodSelectorSelectedContentColor = accentColor,
                        periodSelectorUnselectedContentColor = TextSecondary,
                        clockDialSelectedContentColor = TextPrimary,
                        clockDialUnselectedContentColor = TextSecondary,
                        timeSelectorSelectedContainerColor = accentColor.copy(alpha = 0.22f),
                        timeSelectorUnselectedContainerColor = SurfaceDark,
                        timeSelectorSelectedContentColor = accentColor,
                        timeSelectorUnselectedContentColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(state.hour, state.minute) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("time_picker_ok_button")
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}
