package com.example.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.DailyHistoryStats
import com.example.data.HistoryDateUtils
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.BreakOrangeContainer
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueContainer
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class CalendarDayCell(
    val dayOfMonth: Int,
    val dateKey: String,
    val isFuture: Boolean
)

@Composable
internal fun StreakCalendarCard(
    daysByKey: Map<String, DailyHistoryStats>,
    todayKey: String,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit
) {
    val todayCal = remember(todayKey) {
        Calendar.getInstance().apply {
            timeInMillis = HistoryDateUtils.startOfDayEpochMs(todayKey)
        }
    }
    var monthOffset by remember { mutableIntStateOf(0) } // 0 = current month, -1 = previous, etc.

    val displayMonthCal = remember(todayKey, monthOffset) {
        (todayCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val displayYear = displayMonthCal.get(Calendar.YEAR)
    val displayMonth = displayMonthCal.get(Calendar.MONTH)
    val monthTitle = remember(displayYear, displayMonth) {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(displayMonthCal.time)
    }

    val studyDaySet = remember(daysByKey) {
        daysByKey.values
            .filter { it.studySeconds >= 60 }
            .map { it.dateKey }
            .toSet()
    }

    // Build weekday headers (Sun..Sat)
    val weekdayLabels = remember {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
        listOf(
            Calendar.SUNDAY,
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY
        ).map { day ->
            cal.set(Calendar.DAY_OF_WEEK, day)
            fmt.format(cal.time)
        }
    }

    // Build month cells padded with nulls for leading blank days
    val monthCells = remember(displayYear, displayMonth, todayKey) {
        val firstDayOfWeek = displayMonthCal.get(Calendar.DAY_OF_WEEK) // 1 = Sun .. 7 = Sat
        val leadingBlanks = (firstDayOfWeek - Calendar.SUNDAY).coerceIn(0, 6)
        val daysInMonth = displayMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<CalendarDayCell?>()
        repeat(leadingBlanks) { cells.add(null) }

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val iterCal = displayMonthCal.clone() as Calendar
        for (d in 1..daysInMonth) {
            iterCal.set(Calendar.DAY_OF_MONTH, d)
            val key = dateFmt.format(iterCal.time)
            cells.add(
                CalendarDayCell(
                    dayOfMonth = d,
                    dateKey = key,
                    isFuture = key > todayKey
                )
            )
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        cells.chunked(7)
    }

    val studyDaysInMonth = remember(monthCells, studyDaySet) {
        monthCells.flatten().count { it != null && studyDaySet.contains(it.dateKey) }
    }

    val selectedStats = daysByKey[selectedDateKey] ?: DailyHistoryStats(dateKey = selectedDateKey)
    val selectedIsStudy = studyDaySet.contains(selectedDateKey)
    val selectedPrevStudy = studyDaySet.contains(HistoryDateUtils.shiftDayKey(selectedDateKey, -1))
    val selectedNextStudy = studyDaySet.contains(HistoryDateUtils.shiftDayKey(selectedDateKey, 1))
    val selectedIsPartOfStreak = selectedIsStudy && (selectedPrevStudy || selectedNextStudy)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_streak_calendar_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            // Card header: Month navigation + study days badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.history_calendar_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                    Text(
                        text = "$monthTitle · " + if (studyDaysInMonth == 1) {
                            stringResource(R.string.history_calendar_month_count_singular, studyDaysInMonth)
                        } else {
                            stringResource(R.string.history_calendar_month_count_plural, studyDaysInMonth)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (studyDaysInMonth > 0) BreakAmber else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { monthOffset -= 1 },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_prev_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.history_calendar_prev_month_cd),
                            tint = TextPrimary
                        )
                    }
                    IconButton(
                        onClick = { if (monthOffset < 0) monthOffset += 1 },
                        enabled = monthOffset < 0,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_next_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.history_calendar_next_month_cd),
                            tint = if (monthOffset < 0) TextPrimary else TextTertiary.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Weekday labels row
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = TextTertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Calendar month grid with connected streak bands & heatmap intensity
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                monthCells.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        week.forEachIndexed { colIndex, cell ->
                            if (cell == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                            } else {
                                val stats = daysByKey[cell.dateKey]
                                val studyMin = (stats?.studySeconds ?: 0) / 60
                                val hasStudy = studyDaySet.contains(cell.dateKey)
                                val hasOtherActivity = !hasStudy && ((stats?.breakSeconds ?: 0) > 0 || (stats?.idleSeconds ?: 0) > 0)
                                val isToday = cell.dateKey == todayKey
                                val isSelected = cell.dateKey == selectedDateKey

                                val prevKey = HistoryDateUtils.shiftDayKey(cell.dateKey, -1)
                                val nextKey = HistoryDateUtils.shiftDayKey(cell.dateKey, 1)
                                val connectsPrev = hasStudy &&
                                    colIndex > 0 &&
                                    week[colIndex - 1]?.let { studyDaySet.contains(it.dateKey) } == true
                                val connectsNext = hasStudy &&
                                    colIndex < 6 &&
                                    week[colIndex + 1]?.let { studyDaySet.contains(it.dateKey) } == true
                                val isPartOfStreak = hasStudy &&
                                    (studyDaySet.contains(prevKey) || studyDaySet.contains(nextKey))

                                CalendarDayItem(
                                    cell = cell,
                                    studyMinutes = studyMin,
                                    hasStudy = hasStudy,
                                    hasOtherActivity = hasOtherActivity,
                                    isToday = isToday,
                                    isSelected = isSelected,
                                    isPartOfStreak = isPartOfStreak,
                                    connectsPrev = connectsPrev,
                                    connectsNext = connectsNext,
                                    onClick = { onSelectDate(cell.dateKey) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Intensity legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = BreakOrange,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(R.string.history_calendar_streak_legend),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.history_calendar_less),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(SurfaceElevated)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(StudyBlue.copy(alpha = 0.35f))
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(StudyBlue.copy(alpha = 0.65f))
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(StudyBlue)
                    )
                    Text(
                        text = stringResource(R.string.history_calendar_more),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f), thickness = 0.75.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Selected day detail strip
            val selectedTitle = when (selectedDateKey) {
                todayKey -> "${stringResource(R.string.history_today_label)} · ${HistoryDateUtils.monthDayShort(selectedDateKey)}"
                HistoryDateUtils.shiftDayKey(todayKey, -1) ->
                    "${stringResource(R.string.history_yesterday_label)} · ${HistoryDateUtils.monthDayShort(selectedDateKey)}"
                else -> HistoryDateUtils.fullDisplayDate(selectedDateKey)
            }
            val statusLabel = when {
                selectedIsPartOfStreak -> stringResource(R.string.history_calendar_status_streak)
                selectedIsStudy -> stringResource(R.string.history_calendar_status_studied)
                selectedStats.totalTrackedSeconds > 0 -> stringResource(R.string.history_calendar_status_rest)
                else -> stringResource(R.string.history_calendar_status_none)
            }
            val statusAccent = when {
                selectedIsPartOfStreak -> BreakOrange
                selectedIsStudy -> StudyBlue
                selectedStats.totalTrackedSeconds > 0 -> BreakAmber
                else -> TextTertiary
            }
            val statusContainer = when {
                selectedIsPartOfStreak -> BreakOrangeContainer
                selectedIsStudy -> StudyBlueContainer
                else -> SurfaceElevated
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedTitle,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            if (selectedIsPartOfStreak) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = BreakOrange,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = statusAccent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalendarMetricInline(
                        dotColor = StudyBlue,
                        label = stringResource(R.string.history_label_study),
                        value = HistoryDateUtils.formatTrackedDuration(selectedStats.studySeconds)
                    )
                    CalendarMetricInline(
                        dotColor = BreakOrange,
                        label = stringResource(R.string.history_label_break),
                        value = HistoryDateUtils.formatTrackedDuration(selectedStats.breakSeconds)
                    )
                    CalendarMetricInline(
                        dotColor = TextTertiary,
                        label = stringResource(R.string.history_label_idle),
                        value = HistoryDateUtils.formatTrackedDuration(selectedStats.idleSeconds)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayItem(
    cell: CalendarDayCell,
    studyMinutes: Int,
    hasStudy: Boolean,
    hasOtherActivity: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    isPartOfStreak: Boolean,
    connectsPrev: Boolean,
    connectsNext: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fillColor = when {
        hasStudy && studyMinutes >= 90 -> StudyBlue
        hasStudy && studyMinutes >= 40 -> StudyBlue.copy(alpha = 0.68f)
        hasStudy -> StudyBlue.copy(alpha = 0.36f)
        hasOtherActivity -> SurfaceElevated
        else -> Color.Transparent
    }

    val bandColor = if (connectsPrev || connectsNext) {
        BreakOrange.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }

    val bandShape = RoundedCornerShape(
        topStart = if (connectsPrev) 0.dp else 20.dp,
        bottomStart = if (connectsPrev) 0.dp else 20.dp,
        topEnd = if (connectsNext) 0.dp else 20.dp,
        bottomEnd = if (connectsNext) 0.dp else 20.dp
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(enabled = !cell.isFuture, onClick = onClick)
            .alpha(if (cell.isFuture) 0.28f else 1f)
            .testTag("calendar_day_${cell.dateKey}"),
        contentAlignment = Alignment.Center
    ) {
        // Horizontal streak connector band behind consecutive studied days
        if (hasStudy && (connectsPrev || connectsNext)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(bandColor, shape = bandShape)
            )
        }

        // Day circle
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(fillColor)
                .then(
                    when {
                        isSelected -> Modifier.border(2.dp, TextPrimary, CircleShape)
                        isToday -> Modifier.border(1.5.dp, BreakAmber, CircleShape)
                        isPartOfStreak ->
                            Modifier.border(1.dp, BreakOrange.copy(alpha = 0.72f), CircleShape)
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = cell.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (hasStudy || isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 13.sp
                    ),
                    color = when {
                        hasStudy || isSelected || isToday -> TextPrimary
                        else -> TextSecondary
                    }
                )
            }
            if (hasOtherActivity) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(BreakOrange.copy(alpha = 0.85f))
                )
            }
        }
    }
}

@Composable
private fun CalendarMetricInline(
    dotColor: Color,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
