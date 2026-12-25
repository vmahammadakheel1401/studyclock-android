package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmAlertPayload
import com.example.alarm.AlarmNotificationHelper
import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmService
import com.example.data.AlarmTriggerKind
import com.example.data.HistorySnapshot
import com.example.data.PermissionStatus
import com.example.data.ScheduledAlarm
import com.example.data.SessionType
import com.example.data.StudyClockStore
import com.example.data.TimerSettings
import com.example.data.TimerSnapshot
import com.example.data.TimerStatus
import com.example.util.TimeFormatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class StudyClockUiState(
    val settings: TimerSettings = TimerSettings(),
    val snapshot: TimerSnapshot = TimerSnapshot(),
    val scheduledAlarms: List<ScheduledAlarm> = emptyList(),
    val history: HistorySnapshot = HistorySnapshot(),
    val displayRemainingSeconds: Int = TimerSettings.DEFAULT_STUDY_MINUTES * 60,
    val displayProgress: Float = 1f,
    val permissions: PermissionStatus = PermissionStatus(),
    val isRinging: Boolean = false,
    val ringingPayload: AlarmAlertPayload = AlarmAlertPayload(),
    val isLoaded: Boolean = false
)

class StudyClockViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = StudyClockStore(appContext)

    private val _uiState = MutableStateFlow(StudyClockUiState())
    val uiState: StateFlow<StudyClockUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var latestSnapshot = TimerSnapshot()
    private var latestSettings = TimerSettings()

    init {
        AlarmNotificationHelper.ensureChannels(appContext)
        refreshPermissions()

        viewModelScope.launch {
            val dataFlow = combine(
                store.settingsFlow,
                store.snapshotFlow,
                store.scheduledAlarmsFlow,
                store.historyFlow
            ) { settings, snapshot, alarms, history ->
                DataBundle(settings, snapshot, alarms, history)
            }
            combine(
                dataFlow,
                AlarmService.isRingingFlow,
                AlarmService.ringingPayloadFlow
            ) { data, serviceRinging, payload ->
                StateBundle(data.settings, data.snapshot, data.alarms, data.history, serviceRinging, payload)
            }.collect { bundle ->
                val settings = bundle.settings
                val snapshot = bundle.snapshot
                val serviceRinging = bundle.serviceRinging
                latestSettings = settings
                latestSnapshot = snapshot

                val now = System.currentTimeMillis()
                val effectiveStatus = when {
                    serviceRinging -> TimerStatus.RINGING
                    snapshot.status == TimerStatus.RUNNING && snapshot.endTimeEpochMs <= now -> {
                        TimerStatus.RINGING
                    }
                    else -> snapshot.status
                }

                val remainingSec = when (effectiveStatus) {
                    TimerStatus.RUNNING -> ((snapshot.endTimeEpochMs - now + 999L) / 1000L)
                        .toInt()
                        .coerceAtLeast(0)
                    TimerStatus.RINGING -> 0
                    else -> snapshot.remainingSeconds.coerceAtLeast(0)
                }

                val totalSec = snapshot.sessionTotalSeconds.coerceAtLeast(1)
                val progress = (remainingSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)

                _uiState.update {
                    it.copy(
                        settings = settings,
                        snapshot = snapshot.copy(status = effectiveStatus),
                        scheduledAlarms = bundle.alarms,
                        history = bundle.history,
                        displayRemainingSeconds = remainingSec,
                        displayProgress = progress,
                        isRinging = effectiveStatus == TimerStatus.RINGING || serviceRinging,
                        ringingPayload = if (serviceRinging) {
                            bundle.payload
                        } else {
                            AlarmAlertPayload(
                                triggerKind = AlarmTriggerKind.TIMER_COMPLETE,
                                sessionType = snapshot.lastFinishedSession
                            )
                        },
                        isLoaded = true
                    )
                }

                if (effectiveStatus == TimerStatus.RUNNING) {
                    startTickerLoop(snapshot.endTimeEpochMs, totalSec)
                } else {
                    stopTickerLoop()
                }
            }
        }
    }

    private data class DataBundle(
        val settings: TimerSettings,
        val snapshot: TimerSnapshot,
        val alarms: List<ScheduledAlarm>,
        val history: HistorySnapshot
    )

    private data class StateBundle(
        val settings: TimerSettings,
        val snapshot: TimerSnapshot,
        val alarms: List<ScheduledAlarm>,
        val history: HistorySnapshot,
        val serviceRinging: Boolean,
        val payload: AlarmAlertPayload
    )

    private fun startTickerLoop(endTimeEpochMs: Long, totalSeconds: Int) {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val remainingMs = endTimeEpochMs - System.currentTimeMillis()
                if (remainingMs <= 0L) {
                    _uiState.update {
                        it.copy(
                            displayRemainingSeconds = 0,
                            displayProgress = 0f,
                            snapshot = it.snapshot.copy(status = TimerStatus.RINGING),
                            isRinging = true
                        )
                    }
                    if (!AlarmService.isRingingFlow.value && latestSnapshot.status == TimerStatus.RUNNING) {
                        AlarmScheduler.cancel(appContext)
                        AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
                        AlarmService.startAlarm(
                            appContext,
                            finishedSession = latestSnapshot.sessionType,
                            isPreview = false
                        )
                    }
                    break
                }

                val remainingSec = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                val progress = (remainingMs.toFloat() / (totalSeconds * 1000f)).coerceIn(0f, 1f)
                _uiState.update {
                    it.copy(
                        displayRemainingSeconds = remainingSec,
                        displayProgress = progress
                    )
                }
                delay(150L)
            }
        }
    }

    private fun stopTickerLoop() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun refreshPermissions() {
        val status = AlarmNotificationHelper.checkPermissions(appContext)
        _uiState.update { it.copy(permissions = status) }
    }

    fun startOrPause() {
        viewModelScope.launch {
            val snapshot = _uiState.value.snapshot
            when (snapshot.status) {
                TimerStatus.IDLE -> {
                    val settings = _uiState.value.settings
                    val nowMs = System.currentTimeMillis()
                    val baseSec = snapshot.remainingSeconds.coerceAtLeast(60)
                    val endTimeMs = TimeFormatters.computeEffectiveEndTimeMs(
                        nowMs = nowMs,
                        durationSeconds = baseSec,
                        roundEnabled = settings.roundEndTimeEnabled,
                        roundStepMinutes = settings.roundEndTimeStepMinutes
                    )
                    val effectiveSec = ((endTimeMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(60)
                    val updated = snapshot.copy(
                        status = TimerStatus.RUNNING,
                        sessionTotalSeconds = effectiveSec,
                        remainingSeconds = effectiveSec,
                        endTimeEpochMs = endTimeMs
                    )
                    store.recordSessionStarted(snapshot.sessionType)
                    store.saveSnapshot(updated)
                    AlarmScheduler.schedule(appContext, endTimeMs, snapshot.sessionType)
                    AlarmNotificationHelper.showRunningTimerNotification(
                        appContext,
                        snapshot.sessionType,
                        endTimeMs
                    )
                }

                TimerStatus.PAUSED -> {
                    val settings = _uiState.value.settings
                    val nowMs = System.currentTimeMillis()
                    val baseSec = snapshot.remainingSeconds.coerceAtLeast(1)
                    val endTimeMs = TimeFormatters.computeEffectiveEndTimeMs(
                        nowMs = nowMs,
                        durationSeconds = baseSec,
                        roundEnabled = settings.roundEndTimeEnabled,
                        roundStepMinutes = settings.roundEndTimeStepMinutes
                    )
                    val effectiveSec = ((endTimeMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                    val updated = snapshot.copy(
                        status = TimerStatus.RUNNING,
                        sessionTotalSeconds = maxOf(snapshot.sessionTotalSeconds, effectiveSec),
                        remainingSeconds = effectiveSec,
                        endTimeEpochMs = endTimeMs
                    )
                    store.recordSessionStarted(snapshot.sessionType)
                    store.saveSnapshot(updated)
                    AlarmScheduler.schedule(appContext, endTimeMs, snapshot.sessionType)
                    AlarmNotificationHelper.showRunningTimerNotification(
                        appContext,
                        snapshot.sessionType,
                        endTimeMs
                    )
                }

                TimerStatus.RUNNING -> {
                    val remainingSec = ((snapshot.endTimeEpochMs - System.currentTimeMillis() + 999L) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    AlarmScheduler.cancel(appContext)
                    AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
                    store.recordSessionStopped(completed = false)
                    val updated = snapshot.copy(
                        status = TimerStatus.PAUSED,
                        remainingSeconds = remainingSec,
                        endTimeEpochMs = 0L
                    )
                    store.saveSnapshot(updated)
                }

                TimerStatus.RINGING -> {
                    dismissAlarm()
                }
            }
        }
    }

    fun resetTimer() {
        viewModelScope.launch {
            AlarmScheduler.cancel(appContext)
            AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
            val snapshot = _uiState.value.snapshot
            if (snapshot.status == TimerStatus.RUNNING) {
                store.recordSessionStopped(completed = false)
            }
            val settings = _uiState.value.settings
            val defaultMin = if (snapshot.sessionType == SessionType.STUDY) {
                settings.defaultStudyMinutes
            } else {
                settings.defaultBreakMinutes
            }
            val totalSec = defaultMin * 60
            store.saveSnapshot(
                snapshot.copy(
                    status = TimerStatus.IDLE,
                    sessionTotalSeconds = totalSec,
                    remainingSeconds = totalSec,
                    endTimeEpochMs = 0L
                )
            )
        }
    }

    fun switchSession(type: SessionType) {
        viewModelScope.launch {
            val current = _uiState.value.snapshot
            if (current.sessionType == type && current.status == TimerStatus.IDLE) return@launch
            // Never allow ending/switching away from an active Study session into Break
            if (current.sessionType == SessionType.STUDY &&
                current.status == TimerStatus.RUNNING &&
                type == SessionType.BREAK
            ) {
                return@launch
            }
            AlarmScheduler.cancel(appContext)
            AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
            if (current.status == TimerStatus.RUNNING) {
                store.recordSessionStopped(completed = false)
            }
            val settings = _uiState.value.settings
            val defaultMin = if (type == SessionType.STUDY) {
                settings.defaultStudyMinutes
            } else {
                settings.defaultBreakMinutes
            }
            val totalSec = defaultMin * 60
            store.saveSnapshot(
                current.copy(
                    sessionType = type,
                    status = TimerStatus.IDLE,
                    sessionTotalSeconds = totalSec,
                    remainingSeconds = totalSec,
                    endTimeEpochMs = 0L
                )
            )
        }
    }

    /**
     * Ends an active or paused Break early (recording elapsed break time in History)
     * and immediately starts a new Study session using the saved default duration
     * and Round End Time preference.
     */
    fun endBreakAndStartStudy() {
        viewModelScope.launch {
            val current = _uiState.value.snapshot
            if (current.sessionType != SessionType.BREAK) return@launch
            AlarmScheduler.cancel(appContext)
            AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
            val updated = store.startNewSession(
                SessionType.STUDY,
                latestSettings.defaultStudyMinutes
            )
            AlarmScheduler.schedule(appContext, updated.endTimeEpochMs, SessionType.STUDY)
            AlarmNotificationHelper.showRunningTimerNotification(
                appContext,
                SessionType.STUDY,
                updated.endTimeEpochMs
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            store.clearHistory()
        }
    }

    fun adjustCurrentSessionMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceIn(
                TimerSettings.MIN_DURATION_MINUTES,
                TimerSettings.MAX_DURATION_MINUTES
            )
            val totalSec = clamped * 60
            val snapshot = _uiState.value.snapshot

            if (snapshot.status == TimerStatus.RUNNING) {
                val settings = _uiState.value.settings
                val nowMs = System.currentTimeMillis()
                val endTimeMs = TimeFormatters.computeEffectiveEndTimeMs(
                    nowMs = nowMs,
                    durationSeconds = totalSec,
                    roundEnabled = settings.roundEndTimeEnabled,
                    roundStepMinutes = settings.roundEndTimeStepMinutes
                )
                val effectiveSec = ((endTimeMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(60)
                store.saveSnapshot(
                    snapshot.copy(
                        sessionTotalSeconds = effectiveSec,
                        remainingSeconds = effectiveSec,
                        endTimeEpochMs = endTimeMs
                    )
                )
                AlarmScheduler.schedule(appContext, endTimeMs, snapshot.sessionType)
                AlarmNotificationHelper.showRunningTimerNotification(
                    appContext,
                    snapshot.sessionType,
                    endTimeMs
                )
            } else {
                store.saveSnapshot(
                    snapshot.copy(
                        status = if (snapshot.status == TimerStatus.RINGING) {
                            TimerStatus.IDLE
                        } else {
                            snapshot.status
                        },
                        sessionTotalSeconds = totalSec,
                        remainingSeconds = totalSec,
                        endTimeEpochMs = 0L
                    )
                )
            }
        }
    }

    /**
     * Adjusts ONLY the current Study or Break session to finish at a specific clock time
     * (e.g., extend 12:57 PM -> 1:00 PM) without changing saved defaults.
     */
    fun adjustCurrentSessionEndTime(targetEndEpochMs: Long) {
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val remainingSec = ((targetEndEpochMs - nowMs + 999L) / 1000L)
                .toInt()
                .coerceAtLeast(60)
            val effectiveEndMs = nowMs + remainingSec * 1000L
            val snapshot = _uiState.value.snapshot

            if (snapshot.status == TimerStatus.RUNNING) {
                val updatedTotal = maxOf(snapshot.sessionTotalSeconds, remainingSec)
                store.saveSnapshot(
                    snapshot.copy(
                        sessionTotalSeconds = updatedTotal,
                        remainingSeconds = remainingSec,
                        endTimeEpochMs = effectiveEndMs
                    )
                )
                AlarmScheduler.schedule(appContext, effectiveEndMs, snapshot.sessionType)
                AlarmNotificationHelper.showRunningTimerNotification(
                    appContext,
                    snapshot.sessionType,
                    effectiveEndMs
                )
            } else {
                store.saveSnapshot(
                    snapshot.copy(
                        status = if (snapshot.status == TimerStatus.RINGING) {
                            TimerStatus.IDLE
                        } else {
                            snapshot.status
                        },
                        sessionTotalSeconds = remainingSec,
                        remainingSeconds = remainingSec,
                        endTimeEpochMs = 0L
                    )
                )
            }
        }
    }

    fun saveScheduledAlarm(alarm: ScheduledAlarm) {
        viewModelScope.launch {
            val saved = store.upsertScheduledAlarm(alarm.copy(enabled = true))
            AlarmScheduler.scheduleTimeRangeAlarm(appContext, saved)
        }
    }

    fun toggleScheduledAlarm(alarmId: Int, enabled: Boolean) {
        viewModelScope.launch {
            val updated = store.setScheduledAlarmEnabled(alarmId, enabled) ?: return@launch
            if (enabled) {
                AlarmScheduler.scheduleTimeRangeAlarm(appContext, updated)
            } else {
                AlarmScheduler.cancelTimeRangeAlarm(appContext, alarmId)
            }
        }
    }

    fun deleteScheduledAlarm(alarmId: Int) {
        viewModelScope.launch {
            AlarmScheduler.cancelTimeRangeAlarm(appContext, alarmId)
            store.deleteScheduledAlarm(alarmId)
        }
    }

    fun startScheduledBlockNow(alarm: ScheduledAlarm) {
        viewModelScope.launch {
            val window = TimeFormatters.computeNextWindowTimes(alarm)
            val updated = if (window.isCurrentlyActive) {
                store.startSessionUntilEpochMs(alarm.sessionType, window.endEpochMs)
            } else {
                store.startNewSession(alarm.sessionType, alarm.durationMinutes.coerceIn(1, 180))
            }
            AlarmScheduler.schedule(appContext, updated.endTimeEpochMs, alarm.sessionType)
            AlarmNotificationHelper.showRunningTimerNotification(
                appContext,
                alarm.sessionType,
                updated.endTimeEpochMs
            )
        }
    }

    fun startScheduledFromAlarm(payload: AlarmAlertPayload) {
        viewModelScope.launch {
            AlarmService.stopAlarm(appContext)
            val endMs = payload.targetEndEpochMs
            val updated = if (endMs > System.currentTimeMillis() + 5_000L) {
                store.startSessionUntilEpochMs(payload.sessionType, endMs)
            } else {
                val min = if (payload.sessionType == SessionType.STUDY) {
                    latestSettings.defaultStudyMinutes
                } else {
                    latestSettings.defaultBreakMinutes
                }
                store.startNewSession(payload.sessionType, min)
            }
            AlarmScheduler.schedule(appContext, updated.endTimeEpochMs, payload.sessionType)
            AlarmNotificationHelper.showRunningTimerNotification(
                appContext,
                payload.sessionType,
                updated.endTimeEpochMs
            )
        }
    }

    fun startNextFromAlarm(type: SessionType, durationMinutes: Int) {
        viewModelScope.launch {
            AlarmService.stopAlarm(appContext)
            val updated = store.startNewSession(type, durationMinutes)
            AlarmScheduler.schedule(appContext, updated.endTimeEpochMs, type)
            AlarmNotificationHelper.showRunningTimerNotification(
                appContext,
                type,
                updated.endTimeEpochMs
            )
        }
    }

    fun dismissAlarm() {
        val wasPreview = AlarmService.isPreviewFlow.value
        val triggerKind = AlarmService.ringingPayloadFlow.value.triggerKind
        viewModelScope.launch {
            AlarmService.stopAlarm(appContext)
            if (!wasPreview && triggerKind != AlarmTriggerKind.SCHEDULE_START) {
                val nextType = _uiState.value.snapshot.lastFinishedSession.opposite
                store.dismissRingingToIdle(nextType)
            }
        }
    }

    fun updateDefaultStudyMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceIn(
                TimerSettings.MIN_DURATION_MINUTES,
                TimerSettings.MAX_DURATION_MINUTES
            )
            store.updateDefaultStudyMinutes(clamped)
            val snapshot = latestSnapshot
            if (snapshot.status == TimerStatus.IDLE && snapshot.sessionType == SessionType.STUDY) {
                val totalSec = clamped * 60
                store.saveSnapshot(
                    snapshot.copy(
                        sessionTotalSeconds = totalSec,
                        remainingSeconds = totalSec
                    )
                )
            }
        }
    }

    fun updateDefaultBreakMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceIn(
                TimerSettings.MIN_DURATION_MINUTES,
                TimerSettings.MAX_DURATION_MINUTES
            )
            store.updateDefaultBreakMinutes(clamped)
            val snapshot = latestSnapshot
            if (snapshot.status == TimerStatus.IDLE && snapshot.sessionType == SessionType.BREAK) {
                val totalSec = clamped * 60
                store.saveSnapshot(
                    snapshot.copy(
                        sessionTotalSeconds = totalSec,
                        remainingSeconds = totalSec
                    )
                )
            }
        }
    }

    fun setAlarmSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setAlarmSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setVibrationEnabled(enabled) }
    }

    fun setRoundEndTimeEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setRoundEndTimeEnabled(enabled) }
    }

    fun setRoundEndTimeStepMinutes(stepMinutes: Int) {
        viewModelScope.launch { store.setRoundEndTimeStepMinutes(stepMinutes) }
    }

    fun resetDefaultsTo5015() {
        viewModelScope.launch {
            store.resetDefaults()
            val snapshot = latestSnapshot
            if (snapshot.status == TimerStatus.IDLE) {
                val sec = if (snapshot.sessionType == SessionType.STUDY) {
                    TimerSettings.DEFAULT_STUDY_MINUTES * 60
                } else {
                    TimerSettings.DEFAULT_BREAK_MINUTES * 60
                }
                store.saveSnapshot(
                    snapshot.copy(
                        sessionTotalSeconds = sec,
                        remainingSeconds = sec
                    )
                )
            }
        }
    }

    fun triggerPreviewAlarm() {
        val currentType = _uiState.value.snapshot.sessionType
        AlarmService.startAlarm(
            appContext,
            finishedSession = currentType,
            isPreview = true
        )
    }

    override fun onCleared() {
        stopTickerLoop()
        super.onCleared()
    }
}
