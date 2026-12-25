package com.example.alarm

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.AlarmTriggerKind
import com.example.data.SessionType
import com.example.data.StudyClockStore
import com.example.ui.alarm.AlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null

    private val autoStopRunnable = Runnable {
        stopAlarmAndSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }

            ACTION_START_ALARM, null -> {
                val payload = AlarmNotificationHelper.readPayloadExtras(intent)
                startRinging(payload)
            }
        }
        return START_NOT_STICKY
    }

    private fun startRinging(payload: AlarmAlertPayload) {
        acquireWakeLock()

        val notification = AlarmNotificationHelper.buildAlarmNotification(
            context = this,
            payload = payload
        )
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AlarmNotificationHelper.ALARM_NOTIFICATION_ID,
            notification,
            serviceType
        )

        _ringingPayloadFlow.value = payload
        _ringingSessionFlow.value = payload.sessionType
        _isPreviewFlow.value = payload.isPreview
        _isRingingFlow.value = true

        // Mirror native phone alarm behavior:
        // - Screen OFF or locked: wake screen & open full-screen AlarmActivity over lock screen.
        // - Screen ON & unlocked: let high-priority Heads-Up banner drop down at the top of the screen
        //   without hijacking whatever app the user is working in (MainActivity still shows AlarmScreen
        //   immediately when StudyClock itself is open).
        if (payload.isPreview || isDeviceLockedOrScreenOff()) {
            wakeScreenBriefly()
            launchAlarmActivity(payload)
        }

        serviceScope.launch {
            val store = StudyClockStore(applicationContext)
            if (!payload.isPreview && payload.triggerKind != AlarmTriggerKind.SCHEDULE_START) {
                store.markSessionRinging(payload.sessionType, countCompletion = true)
            }
            val settings = store.getSettings()
            val refreshedNotification = AlarmNotificationHelper.buildAlarmNotification(
                context = this@AlarmService,
                payload = payload,
                defaultStudyMinutes = settings.defaultStudyMinutes,
                defaultBreakMinutes = settings.defaultBreakMinutes,
                roundEndTimeEnabled = settings.roundEndTimeEnabled,
                roundEndTimeStepMinutes = settings.roundEndTimeStepMinutes
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.notify(AlarmNotificationHelper.ALARM_NOTIFICATION_ID, refreshedNotification)

            mainHandler.post {
                stopFeedback()
                if (settings.alarmSoundEnabled) {
                    startAlarmSound()
                }
                if (settings.vibrationEnabled) {
                    startVibration()
                }
            }
        }

        mainHandler.removeCallbacks(autoStopRunnable)
        mainHandler.postDelayed(autoStopRunnable, AUTO_STOP_MILLIS)
    }

    private fun launchAlarmActivity(payload: AlarmAlertPayload) {
        try {
            val activityIntent = Intent(this, AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                AlarmNotificationHelper.putPayloadExtras(this, payload)
            }
            startActivity(activityIntent)
        } catch (_: Exception) {
            // Full-screen intent notification remains active as backup on restricted devices
        }
    }

    private fun startAlarmSound() {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmService, alarmUri)
                isLooping = true
                prepare()
                start()
            }
        } catch (_: Exception) {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    private fun startVibration() {
        val pattern = longArrayOf(0, 650, 450, 650, 800)
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator?.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                @Suppress("DEPRECATION")
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator?.vibrate(effect, audioAttrs)
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
            // Gracefully ignore if device has no vibrator hardware
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "StudyClock::AlarmWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(AUTO_STOP_MILLIS + 10_000L)
        }
    }

    private fun stopFeedback() {
        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (_: Exception) {
            // Ignore cleanup errors
        } finally {
            mediaPlayer = null
        }

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
            // Ignore cleanup errors
        } finally {
            vibrator = null
        }
    }

    private fun stopAlarmAndSelf() {
        mainHandler.removeCallbacks(autoStopRunnable)
        stopFeedback()
        _isRingingFlow.value = false
        _isPreviewFlow.value = false
        AlarmNotificationHelper.cancelAlarmNotification(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        releaseWakeLock()
        stopSelf()
    }

    private fun isDeviceLockedOrScreenOff(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return !pm.isInteractive || km.isKeyguardLocked
    }

    @Suppress("DEPRECATION")
    private fun wakeScreenBriefly() {
        try {
            if (screenWakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            screenWakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "StudyClock::AlarmScreenWake"
            ).apply {
                setReferenceCounted(false)
                acquire(10_000L)
            }
        } catch (_: Exception) {
            // Gracefully fall back to setTurnScreenOn() in AlarmActivity
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: Exception) {
            // Ignore release errors
        } finally {
            wakeLock = null
        }

        try {
            screenWakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: Exception) {
            // Ignore release errors
        } finally {
            screenWakeLock = null
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(autoStopRunnable)
        stopFeedback()
        _isRingingFlow.value = false
        _isPreviewFlow.value = false
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALARM = "com.example.studyclock.ACTION_START_ALARM"
        const val ACTION_STOP_ALARM = "com.example.studyclock.ACTION_STOP_ALARM"
        private const val AUTO_STOP_MILLIS = 10 * 60 * 1000L

        private val _isRingingFlow = MutableStateFlow(false)
        val isRingingFlow: StateFlow<Boolean> = _isRingingFlow.asStateFlow()

        private val _ringingSessionFlow = MutableStateFlow(SessionType.STUDY)
        val ringingSessionFlow: StateFlow<SessionType> = _ringingSessionFlow.asStateFlow()

        private val _ringingPayloadFlow = MutableStateFlow(AlarmAlertPayload())
        val ringingPayloadFlow: StateFlow<AlarmAlertPayload> = _ringingPayloadFlow.asStateFlow()

        private val _isPreviewFlow = MutableStateFlow(false)
        val isPreviewFlow: StateFlow<Boolean> = _isPreviewFlow.asStateFlow()

        fun startAlarm(
            context: Context,
            finishedSession: SessionType,
            isPreview: Boolean = false
        ) {
            startAlarm(
                context = context,
                payload = AlarmAlertPayload(
                    triggerKind = AlarmTriggerKind.TIMER_COMPLETE,
                    sessionType = finishedSession,
                    isPreview = isPreview
                )
            )
        }

        fun startAlarm(
            context: Context,
            payload: AlarmAlertPayload
        ) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_START_ALARM
                AlarmNotificationHelper.putPayloadExtras(this, payload)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopAlarm(context: Context) {
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            context.startService(intent)
        }
    }
}
