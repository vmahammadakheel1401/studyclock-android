package com.example.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DailyHistoryStats
import com.example.data.HistoryDateUtils
import com.example.data.HistorySnapshot
import com.example.data.SessionType
import com.example.data.TimerStatus
import com.example.ui.theme.AlarmRed
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakOrange
import com.example.ui.theme.BreakOrangeContainer
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StudyBlue
import com.example.ui.theme.StudyBlueContainer
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay

@Composable
fun HistoryScreen(
    history: HistorySnapshot,
    timerStatus: TimerStatus,
    currentSessionType: SessionType,
    onClearHistory: () -> Unit
) {
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val todayKey = HistoryDateUtils.dayKeyFromEpochMs(nowEpochMs)
    var selectedChartDateKey by remember(todayKey) { mutableStateOf(todayKey) }
    var expandedDayKey by remember(todayKey) { mutableStateOf<String?>(todayKey) }

    // Fold live in-progress Study / Break / Idle time cleanly onto Today's stats
    val liveStudyBonusSec = if (
        timerStatus == TimerStatus.RUNNING &&
        history.activeSegmentStartMs > 0L &&
        history.activeSegmentType == SessionType.STUDY &&
        nowEpochMs > history.activeSegmentStartMs
    ) {
        val dayStart = maxOf(history.activeSegmentStartMs, HistoryDateUtils.startOfDayEpochMs(todayKey))
        ((nowEpochMs - dayStart) / 1000L).toInt().coerceAtLeast(0)
    } else {
        0
    }

    val liveBreakBonusSec = if (
        timerStatus == TimerStatus.RUNNING &&
        history.activeSegmentStartMs > 0L &&
        history.activeSegmentType == SessionType.BREAK &&
        nowEpochMs > history.activeSegmentStartMs
    ) {
        val dayStart = maxOf(history.activeSegmentStartMs, HistoryDateUtils.startOfDayEpochMs(todayKey))
        ((nowEpochMs - dayStart) / 1000L).toInt().coerceAtLeast(0)
    } else {
        0
    }

    val liveIdleBonusSec = if (
        timerStatus != TimerStatus.RUNNING &&
        history.lastActivityEndMs > 0L &&
        history.lastActivityDayKey == todayKey &&
        nowEpochMs > history.lastActivityEndMs
    ) {
        ((nowEpochMs - history.lastActivityEndMs) / 1000L).toInt().coerceAtLeast(0)
    } else {
        0
    }

    val liveDays = remember(history, todayKey, liveStudyBonusSec, liveBreakBonusSec, liveIdleBonusSec) {
        val map = history.days.associateBy { it.dateKey }.toMutableMap()
        if (liveStudyBonusSec > 0 || liveBreakBonusSec > 0 || liveIdleBonusSec > 0) {
            val base = map[todayKey] ?: DailyHistoryStats(dateKey = todayKey)
            map[todayKey] = base.copy(
                studySeconds = base.studySeconds + liveStudyBonusSec,
                breakSeconds = base.breakSeconds + liveBreakBonusSec,
                idleSeconds = base.idleSeconds + liveIdleBonusSec
            )
        }
        map.values.sortedByDescending { it.dateKey }
    }

    val effectiveSnapshot = remember(liveDays, history) {
        history.copy(days = liveDays)
    }

    val daysByKey = remember(liveDays) {
        liveDays.associateBy { it.dateKey }
    }

    val streakSummary = remember(effectiveSnapshot, todayKey) {
        effectiveSnapshot.computeStreakSummary(todayKey)
    }
    val todayStats = effectiveSnapshot.statsForDay(todayKey)
    val weekDays = remember(effectiveSnapshot, todayKey) {
        effectiveSnapshot.lastSevenDays(todayKey)
    }
    val visibleDays = remember(liveDays) {
        liveDays.filter { it.totalTrackedSeconds > 0 }
    }

    val liveBadge: Pair<String, Color>? = when {
        timerStatus == TimerStatus.RUNNING && currentSessionType == SessionType.STUDY ->
            stringResource(R.string.history_live_study_badge) to StudyBlue
        timerStatus == TimerStatus.RUNNING && currentSessionType == SessionType.BREAK ->
            stringResource(R.string.history_live_break_badge) to BreakOrange
        liveIdleBonusSec > 0 ->
            stringResource(R.string.history_live_idle_badge) to TextSecondary
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (streakSummary.activeDaysCount > 0) {
                            stringResource(
                                R.string.history_subtitle_active_days,
                                streakSummary.activeDaysCount
                            )
                        } else {
                            stringResource(R.string.history_subtitle_default)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                if (history.days.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("history_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.history_clear_cd),
                            tint = TextSecondary
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Streak Card
                item {
                    StreakHeroCard(
                        currentStreakDays = streakSummary.currentStreakDays,
                        bestStreakDays = streakSummary.bestStreakDays,
                        totalStudySeconds = streakSummary.totalStudySeconds
                    )
                }

                // Monthly Streak Calendar Card
                item {
                    StreakCalendarCard(
                        daysByKey = daysByKey,
                        todayKey = todayKey,
                        selectedDateKey = selectedChartDateKey,
                        onSelectDate = { dateKey ->
                            selectedChartDateKey = dateKey
                            if (daysByKey.containsKey(dateKey)) {
                                expandedDayKey = dateKey
                            }
                        }
                    )
                }

                // Today's Breakdown Card
                item {
                    TodayBreakdownCard(
                        todayStats = todayStats,
                        liveBadge = liveBadge
                    )
                }

                // Weekly 7-Day Activity Chart
                item {
                    WeeklyActivityCard(
                        weekDays = weekDays,
                        todayKey = todayKey,
                        selectedDateKey = selectedChartDateKey,
                        onSelectDate = { selectedChartDateKey = it }
                    )
                }

                if (visibleDays.isEmpty()) {
                    item {
                        EmptyHistoryCard()
                    }
                } else {
                    item {
                        Text(
                            text = stringResource(R.string.history_daily_log_title),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }

                    items(visibleDays, key = { it.dateKey }) { day ->
                        DayHistoryCard(
                            day = day,
                            todayKey = todayKey,
                            expanded = expandedDayKey == day.dateKey,
                            onToggleExpand = {
                                expandedDayKey = if (expandedDayKey == day.dateKey) null else day.dateKey
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(text = stringResource(R.string.history_clear_dialog_title))
            },
            text = {
                Text(text = stringResource(R.string.history_clear_dialog_body))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("history_clear_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.history_clear_confirm),
                        color = AlarmRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = TextSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun StreakHeroCard(
    currentStreakDays: Int,
    bestStreakDays: Int,
    totalStudySeconds: Long
) {
    val isLit = currentStreakDays > 0
    val flameAccent = if (isLit) BreakOrange else TextTertiary
    val currentLabel = if (currentStreakDays == 1) {
        stringResource(R.string.history_streak_days_singular, currentStreakDays)
    } else {
        stringResource(R.string.history_streak_days_plural, currentStreakDays)
    }
    val bestLabel = if (bestStreakDays == 1) {
        stringResource(R.string.history_streak_days_singular, bestStreakDays)
    } else {
        stringResource(R.string.history_streak_days_plural, bestStreakDays)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_streak_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            if (isLit) BreakOrangeContainer.copy(alpha = 0.85f) else SurfaceCard,
                            SurfaceCard
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLit) BreakOrange.copy(alpha = 0.22f) else SurfaceElevated
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = stringResource(R.string.history_current_streak),
                                tint = flameAccent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.history_current_streak),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Text(
                                text = currentLabel,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isLit) BreakAmber else TextPrimary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(38.dp)
                                .background(HairlineBorder)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = StudyBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.history_best_streak),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = bestLabel,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = StudyBlueContainer
                ) {
                    Text(
                        text = stringResource(
                            R.string.history_total_all_time,
                            HistoryDateUtils.formatTrackedDuration(totalStudySeconds)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudyBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayBreakdownCard(
    todayStats: DailyHistoryStats,
    liveBadge: Pair<String, Color>?
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceCard,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_today_card")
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
                    text = stringResource(R.string.history_today_breakdown),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary
                )

                if (liveBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = liveBadge.second.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(liveBadge.second)
                            )
                            Text(
                                text = liveBadge.first,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = liveBadge.second
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.history_focus_score, todayStats.focusPercent),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudyBlue
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TodayMetricTile(
                    label = stringResource(R.string.history_label_study),
                    value = HistoryDateUtils.formatTrackedDuration(todayStats.studySeconds),
                    accentColor = StudyBlue,
                    modifier = Modifier.weight(1f)
                )
                TodayMetricTile(
                    label = stringResource(R.string.history_label_break),
                    value = HistoryDateUtils.formatTrackedDuration(todayStats.breakSeconds),
                    accentColor = BreakOrange,
                    modifier = Modifier.weight(1f)
                )
                TodayMetricTile(
                    label = stringResource(R.string.history_label_idle),
                    value = HistoryDateUtils.formatTrackedDuration(todayStats.idleSeconds),
                    accentColor = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            BreakdownBar(
                studySeconds = todayStats.studySeconds,
                breakSeconds = todayStats.breakSeconds,
                idleSeconds = todayStats.idleSeconds
            )
        }
    }
}

@Composable
private fun TodayMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            color = TextPrimary
        )
    }
}

@Composable
private fun EmptyHistoryCard() {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SurfaceCard,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.history_empty_body),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
