package com.example.ui.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.alarm.AlarmAlertPayload
import com.example.alarm.AlarmNotificationHelper
import com.example.alarm.AlarmScheduler
import com.example.alarm.AlarmService
import com.example.data.AlarmTriggerKind
import com.example.data.SessionType
import com.example.data.StudyClockStore
import com.example.data.TimerSettings
import com.example.ui.theme.StudyClockTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmActivity : ComponentActivity() {

    private lateinit var store: StudyClockStore
    private var payloadState = mutableStateOf(AlarmAlertPayload())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenBehavior()

        store = StudyClockStore(applicationContext)
        payloadState.value = AlarmNotificationHelper.readPayloadExtras(intent)

        setContent {
            StudyClockTheme {
                var settings by remember { mutableStateOf(TimerSettings()) }

                LaunchedEffect(Unit) {
                    settings = store.settingsFlow.first()
                }

                BackHandler {
                    dismissAndClose()
                }

                AlarmScreen(
                    payload = payloadState.value,
                    defaultStudyMinutes = settings.defaultStudyMinutes,
                    defaultBreakMinutes = settings.defaultBreakMinutes,
                    roundEndTimeEnabled = settings.roundEndTimeEnabled,
                    roundEndTimeStepMinutes = settings.roundEndTimeStepMinutes,
                    onStartScheduledNow = {
                        startScheduledAndClose(payloadState.value)
                    },
                    onStartStudy = { minutes ->
                        startNextAndClose(SessionType.STUDY, minutes)
                    },
                    onStartBreak = { minutes ->
                        startNextAndClose(SessionType.BREAK, minutes)
                    },
                    onDismiss = {
                        dismissAndClose()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        payloadState.value = AlarmNotificationHelper.readPayloadExtras(intent)
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun startScheduledAndClose(payload: AlarmAlertPayload) {
        AlarmService.stopAlarm(applicationContext)
        lifecycleScope.launch {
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
            AlarmScheduler.schedule(applicationContext, updated.endTimeEpochMs, payload.sessionType)
            AlarmNotificationHelper.showRunningTimerNotification(
                applicationContext,
                payload.sessionType,
                updated.endTimeEpochMs
            )
            openMainActivityAndFinish()
        }
    }

    private fun startNextAndClose(nextType: SessionType, durationMinutes: Int) {
        AlarmService.stopAlarm(applicationContext)
        lifecycleScope.launch {
            val updated = store.startNewSession(nextType, durationMinutes)
            AlarmScheduler.schedule(applicationContext, updated.endTimeEpochMs, nextType)
            AlarmNotificationHelper.showRunningTimerNotification(
                applicationContext,
                nextType,
                updated.endTimeEpochMs
            )
            openMainActivityAndFinish()
        }
    }

    private fun dismissAndClose() {
        AlarmService.stopAlarm(applicationContext)
        val payload = payloadState.value
        val nextType = payload.sessionType.opposite
        lifecycleScope.launch {
            if (!payload.isPreview && payload.triggerKind != AlarmTriggerKind.SCHEDULE_START) {
                store.dismissRingingToIdle(nextType)
            }
            if (payload.isPreview) {
                finish()
            } else {
                openMainActivityAndFinish()
            }
        }
    }

    private fun openMainActivityAndFinish() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked == true) {
            // Stay locked without prompting to unlock; the countdown notification updates on the lock screen
            finish()
            return
        }
        val mainIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(mainIntent)
        finish()
    }
}
