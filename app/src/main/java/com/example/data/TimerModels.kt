package com.example.data

enum class SessionType {
    STUDY,
    BREAK;

    val opposite: SessionType
        get() = if (this == STUDY) BREAK else STUDY

    companion object {
        fun fromKey(value: String?): SessionType =
            if (value == BREAK.name) BREAK else STUDY
    }
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    RINGING;

    companion object {
        fun fromKey(value: String?): TimerStatus =
            entries.firstOrNull { it.name == value } ?: IDLE
    }
}

data class TimerSettings(
    val defaultStudyMinutes: Int = DEFAULT_STUDY_MINUTES,
    val defaultBreakMinutes: Int = DEFAULT_BREAK_MINUTES,
    val alarmSoundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val roundEndTimeEnabled: Boolean = false,
    val roundEndTimeStepMinutes: Int = DEFAULT_ROUND_STEP_MINUTES
) {
    companion object {
        const val DEFAULT_STUDY_MINUTES = 50
        const val DEFAULT_BREAK_MINUTES = 15
        const val MIN_DURATION_MINUTES = 1
        const val MAX_DURATION_MINUTES = 180
        const val DEFAULT_ROUND_STEP_MINUTES = 5
        val ROUND_STEP_OPTIONS = listOf(5, 10, 15)
    }
}

data class TimerSnapshot(
    val sessionType: SessionType = SessionType.STUDY,
    val status: TimerStatus = TimerStatus.IDLE,
    val sessionTotalSeconds: Int = TimerSettings.DEFAULT_STUDY_MINUTES * 60,
    val remainingSeconds: Int = TimerSettings.DEFAULT_STUDY_MINUTES * 60,
    val endTimeEpochMs: Long = 0L,
    val lastFinishedSession: SessionType = SessionType.STUDY,
    val completedStudyToday: Int = 0,
    val completedDateEpochDay: Long = 0L
)

data class PermissionStatus(
    val canPostNotifications: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val canUseFullScreenIntent: Boolean = true
) {
    val allGranted: Boolean
        get() = canPostNotifications && canScheduleExactAlarms && canUseFullScreenIntent
}

enum class AlarmTriggerKind {
    TIMER_COMPLETE,
    SCHEDULE_START,
    SCHEDULE_END;

    companion object {
        fun fromKey(value: String?): AlarmTriggerKind =
            entries.firstOrNull { it.name == value } ?: TIMER_COMPLETE
    }
}

data class ScheduledAlarm(
    val id: Int,
    val label: String,
    val sessionType: SessionType = SessionType.STUDY,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val enabled: Boolean = true,
    val repeatDaily: Boolean = false
) {
    val durationMinutes: Int
        get() {
            val startTotal = startHour * 60 + startMinute
            val endTotal = endHour * 60 + endMinute
            val diff = endTotal - startTotal
            return if (diff > 0) diff else if (diff < 0) diff + 1440 else 0
        }

    val isOvernight: Boolean
        get() = (endHour * 60 + endMinute) < (startHour * 60 + startMinute)
}
