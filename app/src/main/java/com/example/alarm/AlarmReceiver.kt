package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.AlarmTriggerKind
import com.example.data.SessionType
import com.example.data.StudyClockStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_ALARM_TRIGGERED -> {
                val payload = AlarmNotificationHelper.readPayloadExtras(intent)
                AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
                AlarmService.startAlarm(appContext, payload.copy(isPreview = false))
            }

            ACTION_SCHEDULED_START -> {
                val payload = AlarmNotificationHelper.readPayloadExtras(intent)
                    .copy(triggerKind = AlarmTriggerKind.SCHEDULE_START, isPreview = false)
                AlarmService.startAlarm(appContext, payload)
            }

            ACTION_SCHEDULED_END -> {
                val payload = AlarmNotificationHelper.readPayloadExtras(intent)
                    .copy(triggerKind = AlarmTriggerKind.SCHEDULE_END, isPreview = false)
                val pendingResult = goAsync()
                AlarmNotificationHelper.cancelRunningTimerNotification(appContext)
                AlarmService.startAlarm(appContext, payload)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val store = StudyClockStore(appContext)
                        val alarm = store.getScheduledAlarmById(payload.scheduledAlarmId)
                        if (alarm != null) {
                            if (alarm.repeatDaily && alarm.enabled) {
                                AlarmScheduler.scheduleTimeRangeAlarm(appContext, alarm)
                            } else {
                                store.setScheduledAlarmEnabled(alarm.id, false)
                                AlarmScheduler.cancelTimeRangeAlarm(appContext, alarm.id)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_START_SCHEDULED_SESSION -> {
                val payload = AlarmNotificationHelper.readPayloadExtras(intent)
                val pendingResult = goAsync()
                AlarmService.stopAlarm(appContext)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val store = StudyClockStore(appContext)
                        val endMs = payload.targetEndEpochMs
                        val updated = if (endMs > System.currentTimeMillis() + 5_000L) {
                            store.startSessionUntilEpochMs(payload.sessionType, endMs)
                        } else {
                            val settings = store.getSettings()
                            val min = if (payload.sessionType == SessionType.STUDY) {
                                settings.defaultStudyMinutes
                            } else {
                                settings.defaultBreakMinutes
                            }
                            store.startNewSession(payload.sessionType, min)
                        }
                        AlarmScheduler.schedule(appContext, updated.endTimeEpochMs, payload.sessionType)
                        AlarmNotificationHelper.showRunningTimerNotification(
                            appContext,
                            payload.sessionType,
                            updated.endTimeEpochMs
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_DISMISS_ALARM -> {
                val payload = AlarmNotificationHelper.readPayloadExtras(intent)
                val pendingResult = goAsync()
                AlarmService.stopAlarm(appContext)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (!payload.isPreview && payload.triggerKind != AlarmTriggerKind.SCHEDULE_START) {
                            val store = StudyClockStore(appContext)
                            val snapshot = store.getSnapshot()
                            store.dismissRingingToIdle(snapshot.lastFinishedSession.opposite)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_START_NEXT_STUDY,
            ACTION_START_NEXT_BREAK -> {
                val nextType = if (intent.action == ACTION_START_NEXT_STUDY) {
                    SessionType.STUDY
                } else {
                    SessionType.BREAK
                }
                val pendingResult = goAsync()
                AlarmService.stopAlarm(appContext)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val store = StudyClockStore(appContext)
                        val settings = store.getSettings()
                        val minutes = if (nextType == SessionType.STUDY) {
                            settings.defaultStudyMinutes
                        } else {
                            settings.defaultBreakMinutes
                        }
                        val updated = store.startNewSession(nextType, minutes)
                        AlarmScheduler.schedule(appContext, updated.endTimeEpochMs, nextType)
                        AlarmNotificationHelper.showRunningTimerNotification(
                            appContext,
                            nextType,
                            updated.endTimeEpochMs
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_ALARM_TRIGGERED = "com.example.studyclock.ACTION_ALARM_TRIGGERED"
        const val ACTION_SCHEDULED_START = "com.example.studyclock.ACTION_SCHEDULED_START"
        const val ACTION_SCHEDULED_END = "com.example.studyclock.ACTION_SCHEDULED_END"
        const val ACTION_START_SCHEDULED_SESSION = "com.example.studyclock.ACTION_START_SCHEDULED_SESSION"
        const val ACTION_DISMISS_ALARM = "com.example.studyclock.ACTION_DISMISS_ALARM"
        const val ACTION_START_NEXT_STUDY = "com.example.studyclock.ACTION_START_NEXT_STUDY"
        const val ACTION_START_NEXT_BREAK = "com.example.studyclock.ACTION_START_NEXT_BREAK"
    }
}
