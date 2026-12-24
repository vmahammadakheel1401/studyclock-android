package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.TimerSettings
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WheelNumberTextStyle
import com.example.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

private enum class PickerMode {
    DURATION,
    END_TIME
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DurationPickerSheet(
    title: String,
    subtitle: String,
    initialMinutes: Int,
    accentColor: Color,
    quickPresets: List<Int>,
    confirmLabel: String = stringResource(R.string.action_apply),
    endTimeFormatRes: Int? = null,
    initialEndTimeEpochMs: Long? = null,
    startInEndTimeMode: Boolean = false,
    onConfirmEndTimeEpochMs: ((Long) -> Unit)? = null,
    minMinutes: Int = TimerSettings.MIN_DURATION_MINUTES,
    maxMinutes: Int = TimerSettings.MAX_DURATION_MINUTES,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val supportsEndTime = onConfirmEndTimeEpochMs != null

    var mode by remember(startInEndTimeMode, supportsEndTime) {
        mutableStateOf(
            if (supportsEndTime && startInEndTimeMode) PickerMode.END_TIME else PickerMode.DURATION
        )
    }

    var selectedMinutes by remember(initialMinutes) {
        mutableIntStateOf(initialMinutes.coerceIn(minMinutes, maxMinutes))
    }

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val baseEndMs = remember(initialEndTimeEpochMs, initialMinutes) {
        val candidate = initialEndTimeEpochMs ?: 0L
        if (candidate > System.currentTimeMillis() + 30_000L) candidate
        else System.currentTimeMillis() + initialMinutes.coerceAtLeast(1) * 60_000L
    }

    val initialEndCal = remember(baseEndMs) {
        Calendar.getInstance().apply { timeInMillis = baseEndMs }
    }
    var targetEndHour by remember(baseEndMs) {
        mutableIntStateOf(initialEndCal.get(Calendar.HOUR_OF_DAY))
    }
    var targetEndMinute by remember(baseEndMs) {
        mutableIntStateOf(initialEndCal.get(Calendar.MINUTE))
    }
    var endPickerSeed by remember { mutableIntStateOf(0) }

    LaunchedEffect(endTimeFormatRes, supportsEndTime) {
        if (endTimeFormatRes == null && !supportsEndTime) return@LaunchedEffect
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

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
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            // Mode switcher: Duration wheel vs direct End Time clock input
            if (supportsEndTime) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(SurfaceDark)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PickerModeTab(
                        label = stringResource(R.string.picker_mode_duration),
                        icon = Icons.Rounded.Timer,
                        selected = mode == PickerMode.DURATION,
                        accentColor = accentColor,
                        onClick = { mode = PickerMode.DURATION },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("picker_tab_duration")
                    )
                    PickerModeTab(
                        label = stringResource(R.string.picker_mode_end_time),
                        icon = Icons.Rounded.Schedule,
                        selected = mode == PickerMode.END_TIME,
                        accentColor = accentColor,
                        onClick = { mode = PickerMode.END_TIME },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("picker_tab_end_time")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (mode == PickerMode.END_TIME && supportsEndTime) {
                // Quick nudge & smart round-to-:00/:30 chips (e.g. 12:57 -> 1:00 PM in 1 tap!)
                val currentEndMs = computeUpcomingClockEpochMs(targetEndHour, targetEndMinute, nowEpochMs)
                val quickEndChips = remember(currentEndMs) {
                    val cal = Calendar.getInstance().apply { timeInMillis = currentEndMs }
                    val minNow = cal.get(Calendar.MINUTE)
                    val chips = mutableListOf<Pair<String, Long>>()

                    // Smart snap to next :30 or :00
                    val deltaToHalf = if (minNow < 30) 30 - minNow else 60 - minNow
                    if (deltaToHalf in 1..29) {
                        val snapMs = currentEndMs + deltaToHalf * 60_000L
                        chips.add(TimeFormatters.formatEndTime(snapMs) to snapMs)
                    }
                    chips.add("+5m" to currentEndMs + 5 * 60_000L)
                    chips.add("+10m" to currentEndMs + 10 * 60_000L)
                    chips.add("+15m" to currentEndMs + 15 * 60_000L)
                    chips
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items(quickEndChips) { (chipLabel, chipMs) ->
                        Surface(
                            onClick = {
                                val nextCal = Calendar.getInstance().apply { timeInMillis = chipMs }
                                targetEndHour = nextCal.get(Calendar.HOUR_OF_DAY)
                                targetEndMinute = nextCal.get(Calendar.MINUTE)
                                endPickerSeed++
                            },
                            shape = RoundedCornerShape(50),
                            color = SurfaceElevated,
                            modifier = Modifier.testTag("end_time_nudge_$chipLabel")
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Exact hour/minute TimeInput so picking 1:00 PM takes 2 seconds!
                val timePickerState = key(endPickerSeed) {
                    rememberTimePickerState(
                        initialHour = targetEndHour,
                        initialMinute = targetEndMinute,
                        is24Hour = false
                    )
                }

                LaunchedEffect(timePickerState.hour, timePickerState.minute) {
                    targetEndHour = timePickerState.hour
                    targetEndMinute = timePickerState.minute
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TimeInput(
                            state = timePickerState,
                            colors = TimePickerDefaults.colors(
                                containerColor = SurfaceDark,
                                periodSelectorBorderColor = HairlineBorder,
                                periodSelectorSelectedContainerColor = accentColor.copy(alpha = 0.24f),
                                periodSelectorUnselectedContainerColor = SurfaceCard,
                                periodSelectorSelectedContentColor = accentColor,
                                periodSelectorUnselectedContentColor = TextSecondary,
                                timeSelectorSelectedContainerColor = accentColor.copy(alpha = 0.20f),
                                timeSelectorUnselectedContainerColor = SurfaceCard,
                                timeSelectorSelectedContentColor = accentColor,
                                timeSelectorUnselectedContentColor = TextPrimary
                            )
                        )
                    }
                }

                val targetMs = computeUpcomingClockEpochMs(targetEndHour, targetEndMinute, nowEpochMs)
                val isTomorrow = isNextCalendarDay(targetMs, nowEpochMs)
                val formattedTarget = TimeFormatters.formatEndTime(targetMs)
                val remainingLabel = TimeFormatters.formatRelativeDuration(targetMs - nowEpochMs)

                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("picker_end_time_summary")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isTomorrow) R.string.picker_end_time_tomorrow_summary
                                else R.string.picker_end_time_summary,
                                remainingLabel,
                                formattedTarget
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("picker_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }

                    Button(
                        onClick = { onConfirmEndTimeEpochMs?.invoke(targetMs) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1.5f)
                            .height(52.dp)
                            .testTag("picker_confirm_end_time_button")
                    ) {
                        Text(
                            text = "$confirmLabel · $formattedTarget",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else {
                // Quick preset pills
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items(quickPresets) { preset ->
                        val isSelected = selectedMinutes == preset
                        Surface(
                            onClick = { selectedMinutes = preset },
                            shape = RoundedCornerShape(50),
                            color = if (isSelected) accentColor.copy(alpha = 0.22f) else SurfaceElevated,
                            modifier = Modifier.testTag("preset_chip_$preset")
                        ) {
                            Text(
                                text = stringResource(R.string.duration_minutes_short, preset),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) accentColor else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                MinuteScrollWheel(
                    selectedMinutes = selectedMinutes,
                    minMinutes = minMinutes,
                    maxMinutes = maxMinutes,
                    accentColor = accentColor,
                    onMinutesChanged = { selectedMinutes = it }
                )

                if (endTimeFormatRes != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val projectedEnd = TimeFormatters.formatEndTime(
                        nowEpochMs + selectedMinutes * 60_000L
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("picker_projected_end_time")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(endTimeFormatRes, projectedEnd),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accentColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("picker_cancel_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }

                    Button(
                        onClick = { onConfirm(selectedMinutes) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("picker_confirm_button")
                    ) {
                        Text(
                            text = "$confirmLabel · $selectedMinutes min",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerModeTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accentColor else TextSecondary,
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

private fun computeUpcomingClockEpochMs(hour24: Int, minute: Int, nowMs: Long): Long {
    val target = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (target.timeInMillis <= nowMs + 10_000L) {
        target.add(Calendar.DAY_OF_YEAR, 1)
    }
    return target.timeInMillis
}

private fun isNextCalendarDay(targetMs: Long, nowMs: Long): Boolean {
    val t = Calendar.getInstance().apply { timeInMillis = targetMs }
    val n = Calendar.getInstance().apply { timeInMillis = nowMs }
    return t.get(Calendar.YEAR) != n.get(Calendar.YEAR) ||
        t.get(Calendar.DAY_OF_YEAR) != n.get(Calendar.DAY_OF_YEAR)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinuteScrollWheel(
    selectedMinutes: Int,
    minMinutes: Int,
    maxMinutes: Int,
    accentColor: Color,
    onMinutesChanged: (Int) -> Unit
) {
    val itemHeight = 56.dp
    val visibleCount = 5
    val totalHeight = itemHeight * visibleCount
    val values = remember(minMinutes, maxMinutes) { (minMinutes..maxMinutes).toList() }
    val paddedIndex = (selectedMinutes - minMinutes).coerceIn(0, values.lastIndex)

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = paddedIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = layoutInfo.viewportStartOffset +
                (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) / 2
            layoutInfo.visibleItemsInfo
                .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                ?.index
                ?.coerceIn(0, values.lastIndex)
                ?: paddedIndex
        }
    }

    LaunchedEffect(listState) {
        var firstEmission = true
        snapshotFlow { centerIndex }
            .distinctUntilChanged()
            .collect { idx ->
                val value = values[idx]
                if (firstEmission) {
                    firstEmission = false
                } else {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMinutesChanged(value)
                }
            }
    }

    LaunchedEffect(selectedMinutes) {
        val targetIndex = (selectedMinutes - minMinutes).coerceIn(0, values.lastIndex)
        if (centerIndex != targetIndex && !listState.isScrollInProgress) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF141416)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(itemHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(accentColor.copy(alpha = 0.14f))
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight * 2),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
                .testTag("minute_scroll_wheel")
        ) {
            items(count = values.size, key = { values[it] }) { index ->
                val value = values[index]
                val distance = abs(index - centerIndex)
                val alpha = when (distance) {
                    0 -> 1f
                    1 -> 0.52f
                    2 -> 0.24f
                    else -> 0.12f
                }
                val textColor = if (distance == 0) accentColor else TextPrimary

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable {
                            scope.launch {
                                listState.animateScrollToItem(index)
                            }
                            onMinutesChanged(value)
                        }
                        .alpha(alpha),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = value.toString(),
                        style = WheelNumberTextStyle.copy(
                            fontSize = if (distance == 0) 38.sp else 26.sp,
                            fontWeight = if (distance == 0) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = textColor
                    )
                    if (distance == 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.picker_unit_minutes),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF141416), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(itemHeight * 1.4f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFF141416))
                    )
                )
        )
    }
}
