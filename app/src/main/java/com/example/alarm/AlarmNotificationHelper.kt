package com.example.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AlarmTriggerKind
import com.example.data.PermissionStatus
import com.example.data.SessionType
import com.example.ui.alarm.AlarmActivity
import com.example.util.TimeFormatters

data class AlarmAlertPayload(
    val triggerKind: AlarmTriggerKind = AlarmTriggerKind.TIMER_COMPLETE,
    val sessionType: SessionType = SessionType.STUDY,
    val scheduledAlarmId: Int = -1,
    val label: String = "",
    val rangeText: String = "",
    val targetEndEpochMs: Long = 0L,
    val isPreview: Boolean = false
)

object AlarmNotificationHelper {

    const val ALARM_CHANNEL_ID = "studyclock_alarm_channel_v2"
    private const val LEGACY_ALARM_CHANNEL_ID = "studyclock_alarm_channel_v1"
    const val TIMER_CHANNEL_ID = "studyclock_timer_channel_v1"

    const val ALARM_NOTIFICATION_ID = 2001
    const val TIMER_NOTIFICATION_ID = 2002

    const val EXTRA_FINISHED_SESSION = "extra_finished_session"
    const val EXTRA_IS_PREVIEW = "extra_is_preview"
    const val EXTRA_TRIGGER_KIND = "extra_trigger_kind"
    const val EXTRA_SCHEDULED_ALARM_ID = "extra_scheduled_alarm_id"
    const val EXTRA_ALARM_LABEL = "extra_alarm_label"
    const val EXTRA_ALARM_RANGE_TEXT = "extra_alarm_range_text"
    const val EXTRA_TARGET_END_EPOCH_MS = "extra_target_end_epoch_ms"

    fun putPayloadExtras(intent: Intent, payload: AlarmAlertPayload) {
        intent.putExtra(EXTRA_FINISHED_SESSION, payload.sessionType.name)
        intent.putExtra(EXTRA_IS_PREVIEW, payload.isPreview)
        intent.putExtra(EXTRA_TRIGGER_KIND, payload.triggerKind.name)
        intent.putExtra(EXTRA_SCHEDULED_ALARM_ID, payload.scheduledAlarmId)
        intent.putExtra(EXTRA_ALARM_LABEL, payload.label)
        intent.putExtra(EXTRA_ALARM_RANGE_TEXT, payload.rangeText)
        intent.putExtra(EXTRA_TARGET_END_EPOCH_MS, payload.targetEndEpochMs)
    }

    fun readPayloadExtras(intent: Intent?): AlarmAlertPayload {
        return AlarmAlertPayload(
            triggerKind = AlarmTriggerKind.fromKey(intent?.getStringExtra(EXTRA_TRIGGER_KIND)),
            sessionType = SessionType.fromKey(intent?.getStringExtra(EXTRA_FINISHED_SESSION)),
            scheduledAlarmId = intent?.getIntExtra(EXTRA_SCHEDULED_ALARM_ID, -1) ?: -1,
            label = intent?.getStringExtra(EXTRA_ALARM_LABEL) ?: "",
            rangeText = intent?.getStringExtra(EXTRA_ALARM_RANGE_TEXT) ?: "",
            targetEndEpochMs = intent?.getLongExtra(EXTRA_TARGET_END_EPOCH_MS, 0L) ?: 0L,
            isPreview = intent?.getBooleanExtra(EXTRA_IS_PREVIEW, false) ?: false
        )
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Clean up legacy channel whose silent flags could suppress heads-up banners
        manager.deleteNotificationChannel(LEGACY_ALARM_CHANNEL_ID)

        val alarmChannel = NotificationChannel(
            ALARM_CHANNEL_ID,
            context.getString(R.string.ringing_alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.ringing_alarm_channel_desc)
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L)
            enableLights(true)
            setBypassDnd(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val timerChannel = NotificationChannel(
            TIMER_CHANNEL_ID,
            context.getString(R.string.timer_ongoing_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.timer_ongoing_channel_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(timerChannel)
    }

    fun checkPermissions(context: Context): PermissionStatus {
        val canPost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        val notifManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notifManager.canUseFullScreenIntent()
        } else {
            true
        }

        return PermissionStatus(
            canPostNotifications = canPost,
            canScheduleExactAlarms = canExact,
            canUseFullScreenIntent = canFullScreen
        )
    }

    fun buildNotificationSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildExactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildNotificationSettingsIntent(context)
        }
    }

    fun buildFullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildNotificationSettingsIntent(context)
        }
    }

    fun buildAlarmNotification(
        context: Context,
        payload: AlarmAlertPayload,
        defaultStudyMinutes: Int = 50,
        defaultBreakMinutes: Int = 15,
        roundEndTimeEnabled: Boolean = false,
        roundEndTimeStepMinutes: Int = 5
    ): Notification {
        ensureChannels(context)

        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putPayloadExtras(this, payload)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            100,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_DISMISS_ALARM
            putPayloadExtras(this, payload)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fallbackLabel = if (payload.sessionType == SessionType.STUDY) {
            context.getString(R.string.schedule_label_default_study)
        } else {
            context.getString(R.string.schedule_label_default_break)
        }
        val blockName = payload.label.ifBlank { fallbackLabel }

        val title = when (payload.triggerKind) {
            AlarmTriggerKind.SCHEDULE_START ->
                context.getString(R.string.schedule_notif_start_title, blockName)
            AlarmTriggerKind.SCHEDULE_END ->
                context.getString(R.string.schedule_notif_end_title, blockName)
            AlarmTriggerKind.TIMER_COMPLETE ->
                if (payload.sessionType == SessionType.STUDY) {
                    context.getString(R.string.notif_alarm_title_study)
                } else {
                    context.getString(R.string.notif_alarm_title_break)
                }
        }

        val nowMs = System.currentTimeMillis()
        val text = when {
            payload.triggerKind != AlarmTriggerKind.TIMER_COMPLETE && payload.rangeText.isNotBlank() ->
                payload.rangeText
            payload.sessionType == SessionType.STUDY ->
                context.getString(
                    R.string.notif_alarm_text_study_done,
                    defaultBreakMinutes,
                    TimeFormatters.formatEndTime(
                        TimeFormatters.computeEffectiveEndTimeMs(
                            nowMs = nowMs,
                            durationSeconds = defaultBreakMinutes * 60,
                            roundEnabled = roundEndTimeEnabled,
                            roundStepMinutes = roundEndTimeStepMinutes
                        )
                    ),
                    defaultStudyMinutes
                )
            else ->
                context.getString(
                    R.string.notif_alarm_text_break_done,
                    defaultStudyMinutes,
                    TimeFormatters.formatEndTime(
                        TimeFormatters.computeEffectiveEndTimeMs(
                            nowMs = nowMs,
                            durationSeconds = defaultStudyMinutes * 60,
                            roundEnabled = roundEndTimeEnabled,
                            roundStepMinutes = roundEndTimeStepMinutes
                        )
                    ),
                    defaultBreakMinutes
                )
        }

        val accentColorInt = if (payload.sessionType == SessionType.STUDY) {
            0xFF2E8CFF.toInt()
        } else {
            0xFFFF7A1A.toInt()
        }

        val builder = NotificationCompat.Builder(context, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setTicker(title)
            .setColor(accentColorInt)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)

        if (payload.triggerKind == AlarmTriggerKind.SCHEDULE_START && payload.targetEndEpochMs > System.currentTimeMillis()) {
            val startScheduledIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_START_SCHEDULED_SESSION
                putPayloadExtras(this, payload)
            }
            val startScheduledPi = PendingIntent.getBroadcast(
                context,
                103,
                startScheduledIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.schedule_notif_action_start), startScheduledPi)
        } else {
            val startStudyIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_START_NEXT_STUDY
            }
            val startStudyPendingIntent = PendingIntent.getBroadcast(
                context,
                102,
                startStudyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val startBreakIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_START_NEXT_BREAK
            }
            val startBreakPendingIntent = PendingIntent.getBroadcast(
                context,
                104,
                startBreakIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (payload.sessionType == SessionType.STUDY) {
                // Study ended: offer Start Break, Start Study (another session), and Stop
                builder.addAction(0, context.getString(R.string.notif_action_start_break), startBreakPendingIntent)
                builder.addAction(0, context.getString(R.string.notif_action_start_study), startStudyPendingIntent)
            } else {
                // Break ended: offer Start Study, Start Break (extend break), and Stop
                builder.addAction(0, context.getString(R.string.notif_action_start_study), startStudyPendingIntent)
                builder.addAction(0, context.getString(R.string.notif_action_start_break), startBreakPendingIntent)
            }
        }

        builder.addAction(0, context.getString(R.string.notif_action_stop), stopPendingIntent)
        return builder.build()
    }

    fun showRunningTimerNotification(
        context: Context,
        sessionType: SessionType,
        endTimeEpochMs: Long
    ) {
        if (!checkPermissions(context).canPostNotifications) return
        ensureChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            200,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (sessionType == SessionType.STUDY) {
            context.getString(R.string.notif_timer_running_study)
        } else {
            context.getString(R.string.notif_timer_running_break)
        }
        val endsText = context.getString(
            R.string.ends_at_format,
            TimeFormatters.formatEndTime(endTimeEpochMs)
        )

        val notification = NotificationCompat.Builder(context, TIMER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(endsText)
            .setWhen(endTimeEpochMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPendingIntent)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(TIMER_NOTIFICATION_ID, notification)
    }

    fun cancelRunningTimerNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(TIMER_NOTIFICATION_ID)
    }

    fun cancelAlarmNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(ALARM_NOTIFICATION_ID)
    }
}
