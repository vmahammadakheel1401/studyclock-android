package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private val Context.studyClockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "studyclock_prefs"
)

class StudyClockStore(private val context: Context) {

    private object Keys {
        val DEFAULT_STUDY_MIN = intPreferencesKey("default_study_min")
        val DEFAULT_BREAK_MIN = intPreferencesKey("default_break_min")
        val ALARM_SOUND_ENABLED = booleanPreferencesKey("alarm_sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val ROUND_END_TIME_ENABLED = booleanPreferencesKey("round_end_time_enabled")
        val ROUND_END_TIME_STEP_MIN = intPreferencesKey("round_end_time_step_min")

        val SESSION_TYPE = stringPreferencesKey("session_type")
        val TIMER_STATUS = stringPreferencesKey("timer_status")
        val SESSION_TOTAL_SEC = intPreferencesKey("session_total_sec")
        val REMAINING_SEC = intPreferencesKey("remaining_sec")
        val END_TIME_MS = longPreferencesKey("end_time_ms")
        val LAST_FINISHED_SESSION = stringPreferencesKey("last_finished_session")
        val COMPLETED_STUDY_TODAY = intPreferencesKey("completed_study_today")
        val COMPLETED_DATE_KEY = longPreferencesKey("completed_date_key")

        val SCHEDULED_ALARMS_JSON = stringPreferencesKey("scheduled_alarms_json")
        val NEXT_ALARM_ID = intPreferencesKey("next_alarm_id")

        val HISTORY_JSON = stringPreferencesKey("history_json")
        val HISTORY_NEXT_ID = longPreferencesKey("history_next_id")
        val ACTIVE_SEGMENT_START_MS = longPreferencesKey("active_segment_start_ms")
        val ACTIVE_SEGMENT_TYPE = stringPreferencesKey("active_segment_type")
        val LAST_ACTIVITY_END_MS = longPreferencesKey("last_activity_end_ms")
        val LAST_ACTIVITY_DAY_KEY = stringPreferencesKey("last_activity_day_key")
    }

    val settingsFlow: Flow<TimerSettings> = context.studyClockDataStore.data.map { prefs ->
        TimerSettings(
            defaultStudyMinutes = (prefs[Keys.DEFAULT_STUDY_MIN]
                ?: TimerSettings.DEFAULT_STUDY_MINUTES)
                .coerceIn(TimerSettings.MIN_DURATION_MINUTES, TimerSettings.MAX_DURATION_MINUTES),
            defaultBreakMinutes = (prefs[Keys.DEFAULT_BREAK_MIN]
                ?: TimerSettings.DEFAULT_BREAK_MINUTES)
                .coerceIn(TimerSettings.MIN_DURATION_MINUTES, TimerSettings.MAX_DURATION_MINUTES),
            alarmSoundEnabled = prefs[Keys.ALARM_SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            roundEndTimeEnabled = prefs[Keys.ROUND_END_TIME_ENABLED] ?: false,
            roundEndTimeStepMinutes = (prefs[Keys.ROUND_END_TIME_STEP_MIN]
                ?: TimerSettings.DEFAULT_ROUND_STEP_MINUTES)
                .let { if (it in TimerSettings.ROUND_STEP_OPTIONS) it else TimerSettings.DEFAULT_ROUND_STEP_MINUTES }
        )
    }

    val snapshotFlow: Flow<TimerSnapshot> = context.studyClockDataStore.data.map { prefs ->
        val defaultStudySec = (prefs[Keys.DEFAULT_STUDY_MIN]
            ?: TimerSettings.DEFAULT_STUDY_MINUTES) * 60
        val todayKey = currentDayKey()
        val savedDateKey = prefs[Keys.COMPLETED_DATE_KEY] ?: todayKey
        val completedCount = if (savedDateKey == todayKey) {
            prefs[Keys.COMPLETED_STUDY_TODAY] ?: 0
        } else {
            0
        }
        TimerSnapshot(
            sessionType = SessionType.fromKey(prefs[Keys.SESSION_TYPE]),
            status = TimerStatus.fromKey(prefs[Keys.TIMER_STATUS]),
            sessionTotalSeconds = prefs[Keys.SESSION_TOTAL_SEC] ?: defaultStudySec,
            remainingSeconds = prefs[Keys.REMAINING_SEC] ?: defaultStudySec,
            endTimeEpochMs = prefs[Keys.END_TIME_MS] ?: 0L,
            lastFinishedSession = SessionType.fromKey(prefs[Keys.LAST_FINISHED_SESSION]),
            completedStudyToday = completedCount,
            completedDateEpochDay = todayKey
        )
    }

    val scheduledAlarmsFlow: Flow<List<ScheduledAlarm>> = context.studyClockDataStore.data.map { prefs ->
        decodeScheduledAlarms(prefs[Keys.SCHEDULED_ALARMS_JSON])
    }

    val historyFlow: Flow<HistorySnapshot> = context.studyClockDataStore.data.map { prefs ->
        val rawType = prefs[Keys.ACTIVE_SEGMENT_TYPE]
        val activeType = if (rawType.isNullOrBlank()) null else SessionType.fromKey(rawType)
        HistorySnapshot(
            days = HistoryCodec.decodeDays(prefs[Keys.HISTORY_JSON]),
            activeSegmentStartMs = prefs[Keys.ACTIVE_SEGMENT_START_MS] ?: 0L,
            activeSegmentType = activeType,
            lastActivityEndMs = prefs[Keys.LAST_ACTIVITY_END_MS] ?: 0L,
            lastActivityDayKey = prefs[Keys.LAST_ACTIVITY_DAY_KEY] ?: ""
        )
    }

    suspend fun getSettings(): TimerSettings = settingsFlow.first()

    suspend fun getSnapshot(): TimerSnapshot = snapshotFlow.first()

    suspend fun getScheduledAlarms(): List<ScheduledAlarm> = scheduledAlarmsFlow.first()

    suspend fun getScheduledAlarmById(id: Int): ScheduledAlarm? =
        getScheduledAlarms().firstOrNull { it.id == id }

    suspend fun upsertScheduledAlarm(alarm: ScheduledAlarm): ScheduledAlarm {
        var saved = alarm
        context.studyClockDataStore.edit { prefs ->
            val current = decodeScheduledAlarms(prefs[Keys.SCHEDULED_ALARMS_JSON]).toMutableList()
            if (alarm.id <= 0) {
                val nextId = (prefs[Keys.NEXT_ALARM_ID] ?: 1).coerceAtLeast(1)
                prefs[Keys.NEXT_ALARM_ID] = nextId + 1
                saved = alarm.copy(id = nextId)
                current.add(saved)
            } else {
                val index = current.indexOfFirst { it.id == alarm.id }
                if (index >= 0) {
                    current[index] = alarm
                } else {
                    current.add(alarm)
                }
            }
            val sorted = current.sortedWith(compareBy({ it.startHour }, { it.startMinute }, { it.id }))
            prefs[Keys.SCHEDULED_ALARMS_JSON] = encodeScheduledAlarms(sorted)
        }
        return saved
    }

    suspend fun setScheduledAlarmEnabled(id: Int, enabled: Boolean): ScheduledAlarm? {
        var updated: ScheduledAlarm? = null
        context.studyClockDataStore.edit { prefs ->
            val current = decodeScheduledAlarms(prefs[Keys.SCHEDULED_ALARMS_JSON]).toMutableList()
            val index = current.indexOfFirst { it.id == id }
            if (index >= 0) {
                val next = current[index].copy(enabled = enabled)
                current[index] = next
                updated = next
                prefs[Keys.SCHEDULED_ALARMS_JSON] = encodeScheduledAlarms(current)
            }
        }
        return updated
    }

    suspend fun deleteScheduledAlarm(id: Int) {
        context.studyClockDataStore.edit { prefs ->
            val current = decodeScheduledAlarms(prefs[Keys.SCHEDULED_ALARMS_JSON])
                .filterNot { it.id == id }
            prefs[Keys.SCHEDULED_ALARMS_JSON] = encodeScheduledAlarms(current)
        }
    }

    suspend fun updateDefaultStudyMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            TimerSettings.MIN_DURATION_MINUTES,
            TimerSettings.MAX_DURATION_MINUTES
        )
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_STUDY_MIN] = clamped
        }
    }

    suspend fun updateDefaultBreakMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            TimerSettings.MIN_DURATION_MINUTES,
            TimerSettings.MAX_DURATION_MINUTES
        )
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_BREAK_MIN] = clamped
        }
    }

    suspend fun setAlarmSoundEnabled(enabled: Boolean) {
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.ALARM_SOUND_ENABLED] = enabled
        }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.VIBRATION_ENABLED] = enabled
        }
    }

    suspend fun setRoundEndTimeEnabled(enabled: Boolean) {
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.ROUND_END_TIME_ENABLED] = enabled
        }
    }

    suspend fun setRoundEndTimeStepMinutes(stepMinutes: Int) {
        val safeStep = if (stepMinutes in TimerSettings.ROUND_STEP_OPTIONS) {
            stepMinutes
        } else {
            TimerSettings.DEFAULT_ROUND_STEP_MINUTES
        }
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.ROUND_END_TIME_STEP_MIN] = safeStep
        }
    }

    suspend fun resetDefaults() {
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_STUDY_MIN] = TimerSettings.DEFAULT_STUDY_MINUTES
            prefs[Keys.DEFAULT_BREAK_MIN] = TimerSettings.DEFAULT_BREAK_MINUTES
        }
    }

    suspend fun saveSnapshot(snapshot: TimerSnapshot) {
        context.studyClockDataStore.edit { prefs ->
            prefs[Keys.SESSION_TYPE] = snapshot.sessionType.name
            prefs[Keys.TIMER_STATUS] = snapshot.status.name
            prefs[Keys.SESSION_TOTAL_SEC] = snapshot.sessionTotalSeconds
            prefs[Keys.REMAINING_SEC] = snapshot.remainingSeconds
            prefs[Keys.END_TIME_MS] = snapshot.endTimeEpochMs
            prefs[Keys.LAST_FINISHED_SESSION] = snapshot.lastFinishedSession.name
            prefs[Keys.COMPLETED_STUDY_TODAY] = snapshot.completedStudyToday
            prefs[Keys.COMPLETED_DATE_KEY] = snapshot.completedDateEpochDay
        }
    }

    suspend fun markSessionRinging(finishedType: SessionType, countCompletion: Boolean) {
        val nowMs = System.currentTimeMillis()
        context.studyClockDataStore.edit { prefs ->
            val todayKey = currentDayKey()
            val savedDateKey = prefs[Keys.COMPLETED_DATE_KEY] ?: todayKey
            val currentCount = if (savedDateKey == todayKey) {
                prefs[Keys.COMPLETED_STUDY_TODAY] ?: 0
            } else {
                0
            }
            val updatedCount = if (countCompletion && finishedType == SessionType.STUDY) {
                currentCount + 1
            } else {
                currentCount
            }

            // Flush active session segment as completed when the timer hits 00:00
            flushActiveSegment(prefs, nowMs, completed = countCompletion)

            prefs[Keys.TIMER_STATUS] = TimerStatus.RINGING.name
            prefs[Keys.LAST_FINISHED_SESSION] = finishedType.name
            prefs[Keys.REMAINING_SEC] = 0
            prefs[Keys.END_TIME_MS] = 0L
            prefs[Keys.COMPLETED_STUDY_TODAY] = updatedCount
            prefs[Keys.COMPLETED_DATE_KEY] = todayKey
        }
    }

    suspend fun startNewSession(type: SessionType, durationMinutes: Int): TimerSnapshot {
        val clamped = durationMinutes.coerceIn(
            TimerSettings.MIN_DURATION_MINUTES,
            TimerSettings.MAX_DURATION_MINUTES
        )
        val settings = getSettings()
        val nowMs = System.currentTimeMillis()
        val endTimeMs = com.example.util.TimeFormatters.computeEffectiveEndTimeMs(
            nowMs = nowMs,
            durationSeconds = clamped * 60,
            roundEnabled = settings.roundEndTimeEnabled,
            roundStepMinutes = settings.roundEndTimeStepMinutes
        )
        return startSessionUntilEpochMs(type, endTimeMs)
    }

    suspend fun startSessionUntilEpochMs(type: SessionType, endTimeEpochMs: Long): TimerSnapshot {
        val nowMs = System.currentTimeMillis()
        val remainingSec = ((endTimeEpochMs - nowMs + 999L) / 1000L)
            .toInt()
            .coerceAtLeast(1)
        var result = TimerSnapshot()
        context.studyClockDataStore.edit { prefs ->
            val todayKey = currentDayKey()
            val savedDateKey = prefs[Keys.COMPLETED_DATE_KEY] ?: todayKey
            val completedCount = if (savedDateKey == todayKey) {
                prefs[Keys.COMPLETED_STUDY_TODAY] ?: 0
            } else {
                0
            }
            val lastFinished = SessionType.fromKey(prefs[Keys.LAST_FINISHED_SESSION])

            beginActiveSegment(prefs, type, nowMs)

            prefs[Keys.SESSION_TYPE] = type.name
            prefs[Keys.TIMER_STATUS] = TimerStatus.RUNNING.name
            prefs[Keys.SESSION_TOTAL_SEC] = remainingSec
            prefs[Keys.REMAINING_SEC] = remainingSec
            prefs[Keys.END_TIME_MS] = endTimeEpochMs

            result = TimerSnapshot(
                sessionType = type,
                status = TimerStatus.RUNNING,
                sessionTotalSeconds = remainingSec,
                remainingSeconds = remainingSec,
                endTimeEpochMs = endTimeEpochMs,
                lastFinishedSession = lastFinished,
                completedStudyToday = completedCount,
                completedDateEpochDay = todayKey
            )
        }
        return result
    }

    suspend fun recordSessionStarted(type: SessionType, nowMs: Long = System.currentTimeMillis()) {
        context.studyClockDataStore.edit { prefs ->
            beginActiveSegment(prefs, type, nowMs)
        }
    }

    suspend fun recordSessionStopped(
        nowMs: Long = System.currentTimeMillis(),
        completed: Boolean = false
    ) {
        context.studyClockDataStore.edit { prefs ->
            flushActiveSegment(prefs, nowMs, completed = completed)
        }
    }

    suspend fun clearHistory() {
        context.studyClockDataStore.edit { prefs ->
            prefs.remove(Keys.HISTORY_JSON)
            prefs.remove(Keys.LAST_ACTIVITY_END_MS)
            prefs.remove(Keys.LAST_ACTIVITY_DAY_KEY)
            // Keep activeSegmentStartMs if a session is currently running so it still logs cleanly
        }
    }

    suspend fun dismissRingingToIdle(nextType: SessionType): TimerSnapshot {
        val settings = getSettings()
        val durationMin = if (nextType == SessionType.STUDY) {
            settings.defaultStudyMinutes
        } else {
            settings.defaultBreakMinutes
        }
        val totalSec = durationMin * 60
        val current = getSnapshot()
        val updated = current.copy(
            sessionType = nextType,
            status = TimerStatus.IDLE,
            sessionTotalSeconds = totalSec,
            remainingSeconds = totalSec,
            endTimeEpochMs = 0L
        )
        saveSnapshot(updated)
        return updated
    }

    private fun beginActiveSegment(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        newType: SessionType,
        nowMs: Long
    ) {
        // If another segment was already running, flush it before starting the new one
        val existingStart = prefs[Keys.ACTIVE_SEGMENT_START_MS] ?: 0L
        if (existingStart > 0L) {
            flushActiveSegment(prefs, nowMs, completed = false)
        }

        // Log same-day idle gap between previous activity ending and this session starting
        val lastEndMs = prefs[Keys.LAST_ACTIVITY_END_MS] ?: 0L
        val lastEndDayKey = prefs[Keys.LAST_ACTIVITY_DAY_KEY] ?: ""
        val todayHistoryKey = HistoryDateUtils.dayKeyFromEpochMs(nowMs)
        if (lastEndMs > 0L && lastEndDayKey == todayHistoryKey && nowMs > lastEndMs) {
            val days = HistoryCodec.decodeDays(prefs[Keys.HISTORY_JSON])
            var nextId = (prefs[Keys.HISTORY_NEXT_ID] ?: 1L).coerceAtLeast(1L)
            val updatedDays = HistoryCodec.appendSegment(
                existingDays = days,
                type = HistoryEntryType.IDLE,
                startEpochMs = lastEndMs,
                endEpochMs = nowMs,
                completed = true,
                nextEntryId = { nextId++ }
            )
            prefs[Keys.HISTORY_NEXT_ID] = nextId
            prefs[Keys.HISTORY_JSON] = HistoryCodec.encodeDays(updatedDays)
        }

        prefs[Keys.ACTIVE_SEGMENT_START_MS] = nowMs
        prefs[Keys.ACTIVE_SEGMENT_TYPE] = newType.name
        prefs[Keys.LAST_ACTIVITY_END_MS] = 0L
        prefs[Keys.LAST_ACTIVITY_DAY_KEY] = todayHistoryKey
    }

    private fun flushActiveSegment(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        endMs: Long,
        completed: Boolean
    ) {
        val startMs = prefs[Keys.ACTIVE_SEGMENT_START_MS] ?: 0L
        val rawType = prefs[Keys.ACTIVE_SEGMENT_TYPE]
        if (startMs > 0L && !rawType.isNullOrBlank()) {
            val entryType = if (rawType == SessionType.BREAK.name) {
                HistoryEntryType.BREAK
            } else {
                HistoryEntryType.STUDY
            }
            val days = HistoryCodec.decodeDays(prefs[Keys.HISTORY_JSON])
            var nextId = (prefs[Keys.HISTORY_NEXT_ID] ?: 1L).coerceAtLeast(1L)
            val updatedDays = HistoryCodec.appendSegment(
                existingDays = days,
                type = entryType,
                startEpochMs = startMs,
                endEpochMs = endMs,
                completed = completed,
                nextEntryId = { nextId++ }
            )
            prefs[Keys.HISTORY_NEXT_ID] = nextId
            prefs[Keys.HISTORY_JSON] = HistoryCodec.encodeDays(updatedDays)
            prefs[Keys.LAST_ACTIVITY_END_MS] = endMs
            prefs[Keys.LAST_ACTIVITY_DAY_KEY] = HistoryDateUtils.dayKeyFromEpochMs(endMs)
        } else if ((prefs[Keys.LAST_ACTIVITY_END_MS] ?: 0L) <= 0L && completed) {
            prefs[Keys.LAST_ACTIVITY_END_MS] = endMs
            prefs[Keys.LAST_ACTIVITY_DAY_KEY] = HistoryDateUtils.dayKeyFromEpochMs(endMs)
        }

        prefs[Keys.ACTIVE_SEGMENT_START_MS] = 0L
        prefs[Keys.ACTIVE_SEGMENT_TYPE] = ""
    }

    private fun encodeScheduledAlarms(list: List<ScheduledAlarm>): String {
        val arr = JSONArray()
        for (alarm in list) {
            val obj = JSONObject().apply {
                put("id", alarm.id)
                put("label", alarm.label)
                put("sessionType", alarm.sessionType.name)
                put("startHour", alarm.startHour)
                put("startMinute", alarm.startMinute)
                put("endHour", alarm.endHour)
                put("endMinute", alarm.endMinute)
                put("enabled", alarm.enabled)
                put("repeatDaily", alarm.repeatDaily)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeScheduledAlarms(raw: String?): List<ScheduledAlarm> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ScheduledAlarm(
                            id = obj.optInt("id", i + 1),
                            label = obj.optString("label", ""),
                            sessionType = SessionType.fromKey(obj.optString("sessionType")),
                            startHour = obj.optInt("startHour", 16).coerceIn(0, 23),
                            startMinute = obj.optInt("startMinute", 40).coerceIn(0, 59),
                            endHour = obj.optInt("endHour", 17).coerceIn(0, 23),
                            endMinute = obj.optInt("endMinute", 30).coerceIn(0, 59),
                            enabled = obj.optBoolean("enabled", true),
                            repeatDaily = obj.optBoolean("repeatDaily", false)
                        )
                    )
                }
            }.sortedWith(compareBy({ it.startHour }, { it.startMinute }, { it.id }))
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        fun currentDayKey(): Long {
            val cal = Calendar.getInstance()
            val year = cal.get(Calendar.YEAR)
            val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
            return year * 1000L + dayOfYear
        }
    }
}
