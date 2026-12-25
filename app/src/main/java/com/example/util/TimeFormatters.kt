package com.example.util

import com.example.data.ScheduledAlarm
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ScheduledWindowTimes(
    val startEpochMs: Long,
    val endEpochMs: Long,
    val isCurrentlyActive: Boolean,
    val isTomorrow: Boolean
)

object TimeFormatters {

    fun formatCountdown(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    fun formatEndTime(endTimeEpochMs: Long): String {
        if (endTimeEpochMs <= 0L) return ""
        val formatter = SimpleDateFormat("h:mm a", Locale.getDefault())
        return formatter.format(Date(endTimeEpochMs))
    }

    fun computeProjectedEndTimeMs(remainingSeconds: Int): Long {
        return System.currentTimeMillis() + remainingSeconds.coerceAtLeast(0) * 1000L
    }

    /**
     * Rounds a projected session end time to the nearest `stepMinutes` clock mark
     * (e.g., 9:43 AM with step 5 -> 9:45 AM; 9:41 AM -> 9:40 AM; 9:58 AM -> 10:00 AM).
     * Always guarantees the returned timestamp is at least 1 minute ahead of `nowMs`.
     */
    fun roundEndTimeEpochMs(
        rawEndEpochMs: Long,
        stepMinutes: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val step = stepMinutes.coerceIn(1, 30)
        val cal = Calendar.getInstance().apply {
            timeInMillis = rawEndEpochMs
        }
        val minuteOfHour = cal.get(Calendar.MINUTE)
        val secondOfMin = cal.get(Calendar.SECOND)
        val fractionalMinutes = minuteOfHour + (secondOfMin / 60.0)
        val roundedMinute = (kotlin.math.round(fractionalMinutes / step) * step).toInt()
        val deltaMinutes = roundedMinute - minuteOfHour

        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MINUTE, deltaMinutes)

        while (cal.timeInMillis < nowMs + 60_000L) {
            cal.add(Calendar.MINUTE, step)
        }
        return cal.timeInMillis
    }

    fun computeEffectiveEndTimeMs(
        nowMs: Long,
        durationSeconds: Int,
        roundEnabled: Boolean,
        roundStepMinutes: Int = 5
    ): Long {
        val rawEndMs = nowMs + durationSeconds.coerceAtLeast(0) * 1000L
        return if (roundEnabled) {
            roundEndTimeEpochMs(rawEndMs, roundStepMinutes, nowMs)
        } else {
            rawEndMs
        }
    }

    fun formatClockTime(hour24: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
    }

    fun formatClockTimeParts(hour24: Int, minute: Int): Pair<String, String> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
        }
        val digits = SimpleDateFormat("h:mm", Locale.getDefault()).format(cal.time)
        val period = SimpleDateFormat("a", Locale.getDefault()).format(cal.time)
        return digits to period
    }

    fun formatDurationHuman(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "$mins min"
        }
    }

    fun formatRelativeDuration(deltaMs: Long): String {
        val totalMinutes = ((deltaMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }

    /**
     * Computes exact upcoming start/end timestamps for a time-range alarm.
     * Supports overnight windows (e.g., 11:30 PM -> 12:15 AM).
     * If `nowMs` is currently inside today's window (e.g. 4:50 PM during 4:40 -> 5:30 PM),
     * marks `isCurrentlyActive = true` with `endEpochMs` pointing to today's end time.
     */
    fun computeNextWindowTimes(
        alarm: ScheduledAlarm,
        nowMs: Long = System.currentTimeMillis()
    ): ScheduledWindowTimes {
        val todayStart = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, alarm.startHour)
            set(Calendar.MINUTE, alarm.startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val durationMs = alarm.durationMinutes * 60_000L
        val todayEndMs = todayStart.timeInMillis + durationMs

        // Case 1: Start is still ahead today
        if (todayStart.timeInMillis > nowMs) {
            return ScheduledWindowTimes(
                startEpochMs = todayStart.timeInMillis,
                endEpochMs = todayEndMs,
                isCurrentlyActive = false,
                isTomorrow = false
            )
        }

        // Case 2: We are currently inside today's window
        if (todayEndMs > nowMs) {
            val nextStart = Calendar.getInstance().apply {
                timeInMillis = todayStart.timeInMillis
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
            return ScheduledWindowTimes(
                startEpochMs = nextStart,
                endEpochMs = todayEndMs,
                isCurrentlyActive = true,
                isTomorrow = true
            )
        }

        // Case 3: Both start and end passed today; check yesterday's overnight window just in case
        if (alarm.isOvernight) {
            val yestStart = Calendar.getInstance().apply {
                timeInMillis = todayStart.timeInMillis
                add(Calendar.DAY_OF_YEAR, -1)
            }.timeInMillis
            val yestEnd = yestStart + durationMs
            if (yestEnd > nowMs) {
                return ScheduledWindowTimes(
                    startEpochMs = todayStart.timeInMillis,
                    endEpochMs = yestEnd,
                    isCurrentlyActive = true,
                    isTomorrow = false
                )
            }
        }

        // Case 4: Schedule for tomorrow
        val tomorrowStart = Calendar.getInstance().apply {
            timeInMillis = todayStart.timeInMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        return ScheduledWindowTimes(
            startEpochMs = tomorrowStart,
            endEpochMs = tomorrowStart + durationMs,
            isCurrentlyActive = false,
            isTomorrow = true
        )
    }

    fun addMinutesToClock(hour24: Int, minute: Int, deltaMinutes: Int): Pair<Int, Int> {
        val total = ((hour24 * 60 + minute + deltaMinutes) % 1440 + 1440) % 1440
        return (total / 60) to (total % 60)
    }
}
