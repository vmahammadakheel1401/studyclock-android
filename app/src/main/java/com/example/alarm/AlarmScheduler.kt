package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.AlarmTriggerKind
import com.example.data.ScheduledAlarm
import com.example.data.SessionType
import com.example.util.TimeFormatters

object AlarmScheduler {

    private const val REQUEST_CODE_ALARM = 4001
    private const val REQUEST_CODE_SCHEDULE_BASE = 6000

    private fun scheduleStartRequestCode(alarmId: Int): Int =
        REQUEST_CODE_SCHEDULE_BASE + ((alarmId.coerceAtLeast(1) * 2) % 20000)

    private fun scheduleEndRequestCode(alarmId: Int): Int =
        scheduleStartRequestCode(alarmId) + 1

    fun schedule(
        context: Context,
        triggerAtEpochMs: Long,
        sessionType: SessionType
    ) {
        val triggerIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGERED
            AlarmNotificationHelper.putPayloadExtras(
                this,
                AlarmAlertPayload(
                    triggerKind = AlarmTriggerKind.TIMER_COMPLETE,
                    sessionType = sessionType
                )
            )
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactWithFallback(context, triggerAtEpochMs, pendingIntent, REQUEST_CODE_ALARM + 1)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGERED
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleTimeRangeAlarm(context: Context, alarm: ScheduledAlarm) {
        cancelTimeRangeAlarm(context, alarm.id)
        if (!alarm.enabled || alarm.durationMinutes <= 0) return

        val nowMs = System.currentTimeMillis()
        val window = TimeFormatters.computeNextWindowTimes(alarm, nowMs)
        val rangeText = "${TimeFormatters.formatClockTime(alarm.startHour, alarm.startMinute)} – ${
            TimeFormatters.formatClockTime(alarm.endHour, alarm.endMinute)
        }"

        // If we are NOT currently inside the window, schedule the START alarm (e.g., 4:40 PM)
        if (!window.isCurrentlyActive) {
            val startPayload = AlarmAlertPayload(
                triggerKind = AlarmTriggerKind.SCHEDULE_START,
                sessionType = alarm.sessionType,
                scheduledAlarmId = alarm.id,
                label = alarm.label,
                rangeText = rangeText,
                targetEndEpochMs = window.endEpochMs
            )
            val startIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SCHEDULED_START
                AlarmNotificationHelper.putPayloadExtras(this, startPayload)
            }
            val startCode = scheduleStartRequestCode(alarm.id)
            val startPi = PendingIntent.getBroadcast(
                context,
                startCode,
                startIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactWithFallback(context, window.startEpochMs, startPi, startCode + 30000)
        } else if (alarm.repeatDaily) {
            // Inside today's window and repeating: arm tomorrow's start alarm too
            val startPayload = AlarmAlertPayload(
                triggerKind = AlarmTriggerKind.SCHEDULE_START,
                sessionType = alarm.sessionType,
                scheduledAlarmId = alarm.id,
                label = alarm.label,
                rangeText = rangeText,
                targetEndEpochMs = window.startEpochMs + alarm.durationMinutes * 60_000L
            )
            val startIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SCHEDULED_START
                AlarmNotificationHelper.putPayloadExtras(this, startPayload)
            }
            val startCode = scheduleStartRequestCode(alarm.id)
            val startPi = PendingIntent.getBroadcast(
                context,
                startCode,
                startIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactWithFallback(context, window.startEpochMs, startPi, startCode + 30000)
        }

        // Always schedule the END alarm (e.g., 5:30 PM)
        val endPayload = AlarmAlertPayload(
            triggerKind = AlarmTriggerKind.SCHEDULE_END,
            sessionType = alarm.sessionType,
            scheduledAlarmId = alarm.id,
            label = alarm.label,
            rangeText = rangeText,
            targetEndEpochMs = window.endEpochMs
        )
        val endIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SCHEDULED_END
            AlarmNotificationHelper.putPayloadExtras(this, endPayload)
        }
        val endCode = scheduleEndRequestCode(alarm.id)
        val endPi = PendingIntent.getBroadcast(
            context,
            endCode,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactWithFallback(context, window.endEpochMs, endPi, endCode + 30000)
    }

    fun cancelTimeRangeAlarm(context: Context, alarmId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val startIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SCHEDULED_START
        }
        val startPi = PendingIntent.getBroadcast(
            context,
            scheduleStartRequestCode(alarmId),
            startIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(startPi)

        val endIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_SCHEDULED_END
        }
        val endPi = PendingIntent.getBroadcast(
            context,
            scheduleEndRequestCode(alarmId),
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(endPi)
    }

    private fun scheduleExactWithFallback(
        context: Context,
        triggerAtEpochMs: Long,
        pendingIntent: PendingIntent,
        showRequestCode: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val showPendingIntent = PendingIntent.getActivity(
            context,
            showRequestCode,
            showIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtEpochMs, showPendingIntent)
                alarmManager.setAlarmClock(alarmClockInfo, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtEpochMs,
                pendingIntent
            )
        }
    }
}
