package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HistoryEntryType {
    STUDY,
    BREAK,
    IDLE;

    companion object {
        fun fromKey(value: String?): HistoryEntryType =
            entries.firstOrNull { it.name == value } ?: STUDY
    }
}

data class HistoryEntry(
    val id: Long,
    val type: HistoryEntryType,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val durationSeconds: Int,
    val completed: Boolean = true
)

data class DailyHistoryStats(
    val dateKey: String,
    val studySeconds: Int = 0,
    val breakSeconds: Int = 0,
    val idleSeconds: Int = 0,
    val studySessionsCompleted: Int = 0,
    val breakSessionsCompleted: Int = 0,
    val entries: List<HistoryEntry> = emptyList()
) {
    val totalTrackedSeconds: Int
        get() = studySeconds + breakSeconds + idleSeconds

    val totalSessionsCompleted: Int
        get() = studySessionsCompleted + breakSessionsCompleted

    val focusPercent: Int
        get() {
            val total = totalTrackedSeconds
            return if (total > 0) ((studySeconds * 100f) / total).toInt().coerceIn(0, 100) else 0
        }
}

data class StreakSummary(
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val totalStudySeconds: Long = 0L,
    val totalBreakSeconds: Long = 0L,
    val totalIdleSeconds: Long = 0L,
    val activeDaysCount: Int = 0
)

data class HistorySnapshot(
    val days: List<DailyHistoryStats> = emptyList(),
    val activeSegmentStartMs: Long = 0L,
    val activeSegmentType: SessionType? = null,
    val lastActivityEndMs: Long = 0L,
    val lastActivityDayKey: String = ""
) {
    fun statsForDay(dateKey: String): DailyHistoryStats =
        days.firstOrNull { it.dateKey == dateKey } ?: DailyHistoryStats(dateKey = dateKey)

    fun computeStreakSummary(todayKey: String = HistoryDateUtils.todayKey()): StreakSummary {
        val studyDayKeys = days
            .filter { it.studySeconds >= 60 }
            .map { it.dateKey }
            .toSortedSet()

        val totalStudy = days.sumOf { it.studySeconds.toLong() }
        val totalBreak = days.sumOf { it.breakSeconds.toLong() }
        val totalIdle = days.sumOf { it.idleSeconds.toLong() }

        if (studyDayKeys.isEmpty()) {
            return StreakSummary(
                currentStreakDays = 0,
                bestStreakDays = 0,
                totalStudySeconds = totalStudy,
                totalBreakSeconds = totalBreak,
                totalIdleSeconds = totalIdle,
                activeDaysCount = 0
            )
        }

        // Compute best streak across all recorded study days
        var bestStreak = 0
        var runLength = 0
        var prevKey: String? = null
        for (key in studyDayKeys) {
            if (prevKey != null && HistoryDateUtils.areConsecutiveDays(prevKey, key)) {
                runLength++
            } else {
                runLength = 1
            }
            if (runLength > bestStreak) bestStreak = runLength
            prevKey = key
        }

        // Compute current streak ending today or yesterday
        val yesterdayKey = HistoryDateUtils.shiftDayKey(todayKey, -1)
        var cursorKey = when {
            studyDayKeys.contains(todayKey) -> todayKey
            studyDayKeys.contains(yesterdayKey) -> yesterdayKey
            else -> null
        }

        var currentStreak = 0
        while (cursorKey != null && studyDayKeys.contains(cursorKey)) {
            currentStreak++
            cursorKey = HistoryDateUtils.shiftDayKey(cursorKey, -1)
        }

        return StreakSummary(
            currentStreakDays = currentStreak,
            bestStreakDays = maxOf(bestStreak, currentStreak),
            totalStudySeconds = totalStudy,
            totalBreakSeconds = totalBreak,
            totalIdleSeconds = totalIdle,
            activeDaysCount = studyDayKeys.size
        )
    }

    /** Returns the last 7 calendar days oldest -> newest, filling empty days cleanly. */
    fun lastSevenDays(todayKey: String = HistoryDateUtils.todayKey()): List<DailyHistoryStats> {
        return (6 downTo 0).map { offset ->
            val key = HistoryDateUtils.shiftDayKey(todayKey, -offset)
            statsForDay(key)
        }
    }
}

object HistoryDateUtils {
    private const val DATE_PATTERN = "yyyy-MM-dd"

    fun todayKey(): String = dayKeyFromEpochMs(System.currentTimeMillis())

    fun dayKeyFromEpochMs(epochMs: Long): String {
        val formatter = SimpleDateFormat(DATE_PATTERN, Locale.US)
        return formatter.format(Date(epochMs))
    }

    fun shiftDayKey(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKey(dateKey) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return SimpleDateFormat(DATE_PATTERN, Locale.US).format(cal.time)
    }

    fun areConsecutiveDays(earlierKey: String, laterKey: String): Boolean {
        return shiftDayKey(earlierKey, 1) == laterKey
    }

    fun startOfDayEpochMs(dateKey: String): Long {
        val cal = parseDateKey(dateKey) ?: Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfNextDayEpochMs(dateKey: String): Long {
        val cal = parseDateKey(dateKey) ?: Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun weekdayLetter(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return ""
        return SimpleDateFormat("EEEEE", Locale.getDefault()).format(cal.time)
    }

    fun weekdayShort(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return ""
        return SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
    }

    fun monthDayShort(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("MMM d", Locale.getDefault()).format(cal.time)
    }

    fun fullDisplayDate(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(cal.time)
    }

    fun formatTrackedDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            mins > 0L -> "${mins}m"
            secs > 0L -> "${secs}s"
            else -> "0m"
        }
    }

    fun formatTrackedDuration(totalSeconds: Int): String =
        formatTrackedDuration(totalSeconds.toLong())

    private fun parseDateKey(dateKey: String): Calendar? {
        return try {
            val date = SimpleDateFormat(DATE_PATTERN, Locale.US).parse(dateKey) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }
}
