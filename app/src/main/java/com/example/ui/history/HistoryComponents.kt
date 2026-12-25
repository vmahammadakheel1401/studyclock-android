package com.example.ui.history

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DailyHistoryStats
import com.example.data.HistoryDateUtils
import com.example.data.HistoryEntry
import com.example.data.HistoryEntryType
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.util.TimeFormatters

@Composable
internal fun BreakdownBar(
    studySeconds: Int,
    breakSeconds: Int,
    idleSeconds: Int,
    modifier: Modifier = Modifier
) {
    val total = (studySeconds + breakSeconds + idleSeconds).toFloat()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(SurfaceDark),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (total <= 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .background(SurfaceElevated)
            )
        } else {
            if (studySeconds > 0) {
                Box(
                    modifier = Modifier
                        .weight(studySeconds / total)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(StudyBlue)
                )
            }
            if (breakSeconds > 0) {
                Box(
                    modifier = Modifier
                        .weight(breakSeconds / total)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(BreakOrange)
                )
            }
            if (idleSeconds > 0) {
                Box(
                    modifier = Modifier
                        .weight(idleSeconds / total)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(TextTertiary)
                )
            }
        }
    }
}

@Composable
internal fun WeeklyActivityCard(
    weekDays: List<DailyHistoryStats>,
    todayKey: String,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit
) {
    val maxTotalSec = weekDays.maxOfOrNull { it.totalTrackedSeconds }?.coerceAtLeast(1) ?: 1
    val selectedStats = weekDays.firstOrNull { it.dateKey == selectedDateKey }
        ?: weekDays.lastOrNull()
        ?: DailyHistoryStats(dateKey = todayKey)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_weekly_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_weekly_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = StudyBlue, label = stringResource(R.string.history_label_study))
                    LegendDot(color = BreakOrange, label = stringResource(R.string.history_label_break))
                    LegendDot(color = TextTertiary, label = stringResource(R.string.history_label_idle))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                weekDays.forEach { day ->
                    val isSelected = day.dateKey == selectedStats.dateKey
                    val isToday = day.dateKey == todayKey
                    val totalRatio = (day.totalTrackedSeconds.toFloat() / maxTotalSec.toFloat())
                        .coerceIn(0f, 1f)
                    val barHeightFraction = if (day.totalTrackedSeconds > 0) {
                        totalRatio.coerceAtLeast(0.08f)
                    } else {
                        0.04f
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) SurfaceElevated else Color.Transparent)
                            .clickable { onSelectDate(day.dateKey) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("history_chart_day_${day.dateKey}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(16.dp)
                                    .fillMaxHeight(barHeightFraction)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                    .background(if (day.totalTrackedSeconds > 0) Color.Transparent else HairlineBorder),
                                verticalArrangement = Arrangement.spacedBy(1.5.dp, Alignment.Bottom)
                            ) {
                                if (day.idleSeconds > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(day.idleSeconds.toFloat())
                                            .background(TextTertiary)
                                    )
                                }
                                if (day.breakSeconds > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(day.breakSeconds.toFloat())
                                            .background(BreakOrange)
                                    )
                                }
                                if (day.studySeconds > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(day.studySeconds.toFloat())
                                            .background(StudyBlue)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isToday) {
                                stringResource(R.string.history_today_label).take(3)
                            } else {
                                HistoryDateUtils.weekdayShort(day.dateKey)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = when {
                                isSelected -> TextPrimary
                                isToday -> StudyBlue
                                else -> TextSecondary
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f), thickness = 0.75.dp)
            Spacer(modifier = Modifier.height(12.dp))

            val dayTitle = when (selectedStats.dateKey) {
                todayKey -> "${stringResource(R.string.history_today_label)} · ${HistoryDateUtils.monthDayShort(selectedStats.dateKey)}"
                HistoryDateUtils.shiftDayKey(todayKey, -1) ->
                    "${stringResource(R.string.history_yesterday_label)} · ${HistoryDateUtils.monthDayShort(selectedStats.dateKey)}"
                else -> HistoryDateUtils.fullDisplayDate(selectedStats.dateKey)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dayTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.history_focus_score, selectedStats.focusPercent),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedStats.focusPercent > 0) StudyBlue else TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CompactDurationPill(
                    color = StudyBlue,
                    label = stringResource(R.string.history_label_study),
                    duration = HistoryDateUtils.formatTrackedDuration(selectedStats.studySeconds)
                )
                CompactDurationPill(
                    color = BreakOrange,
                    label = stringResource(R.string.history_label_break),
                    duration = HistoryDateUtils.formatTrackedDuration(selectedStats.breakSeconds)
                )
                CompactDurationPill(
                    color = TextTertiary,
                    label = stringResource(R.string.history_label_idle),
                    duration = HistoryDateUtils.formatTrackedDuration(selectedStats.idleSeconds)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactDurationPill(
    color: Color,
    label: String,
    duration: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label $duration",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DayHistoryCard(
    day: DailyHistoryStats,
    todayKey: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val dateLabel = when (day.dateKey) {
        todayKey -> "${stringResource(R.string.history_today_label)} · ${HistoryDateUtils.monthDayShort(day.dateKey)}"
        HistoryDateUtils.shiftDayKey(todayKey, -1) ->
            "${stringResource(R.string.history_yesterday_label)} · ${HistoryDateUtils.monthDayShort(day.dateKey)}"
        else -> HistoryDateUtils.fullDisplayDate(day.dateKey)
    }

    val sessionsLabel = when (day.totalSessionsCompleted) {
        1 -> stringResource(R.string.history_session_single)
        else -> stringResource(R.string.history_sessions_count, day.totalSessionsCompleted)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("history_day_card_${day.dateKey}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (day.totalSessionsCompleted > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SurfaceElevated
                            ) {
                                Text(
                                    text = sessionsLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CompactDurationPill(
                        color = StudyBlue,
                        label = stringResource(R.string.history_label_study),
                        duration = HistoryDateUtils.formatTrackedDuration(day.studySeconds)
                    )
                    CompactDurationPill(
                        color = BreakOrange,
                        label = stringResource(R.string.history_label_break),
                        duration = HistoryDateUtils.formatTrackedDuration(day.breakSeconds)
                    )
                    CompactDurationPill(
                        color = TextTertiary,
                        label = stringResource(R.string.history_label_idle),
                        duration = HistoryDateUtils.formatTrackedDuration(day.idleSeconds)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                BreakdownBar(
                    studySeconds = day.studySeconds,
                    breakSeconds = day.breakSeconds,
                    idleSeconds = day.idleSeconds
                )
            }

            if (expanded) {
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f), thickness = 0.75.dp)
                if (day.entries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.history_timeline_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        day.entries.asReversed().forEach { entry ->
                            HistoryTimelineRow(entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTimelineRow(entry: HistoryEntry) {
    val (accent, icon, labelRes) = when (entry.type) {
        HistoryEntryType.STUDY -> Triple(StudyBlue, Icons.Rounded.School, R.string.history_label_study)
        HistoryEntryType.BREAK -> Triple(BreakOrange, Icons.Rounded.Coffee, R.string.history_label_break)
        HistoryEntryType.IDLE -> Triple(TextTertiary, Icons.Rounded.HourglassEmpty, R.string.history_label_idle)
    }

    val timeRange = "${TimeFormatters.formatEndTime(entry.startEpochMs)} – ${TimeFormatters.formatEndTime(entry.endEpochMs)}"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Text(
                    text = timeRange,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Text(
            text = HistoryDateUtils.formatTrackedDuration(entry.durationSeconds),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent
        )
    }
}
