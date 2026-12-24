package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.StudyClockStore
import com.example.data.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-arms scheduled time-range alarms and any active countdown timer after device reboot,
 * clock change, or timezone change.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmNotificationHelper.ensureChannels(appContext)
                val store = StudyClockStore(appContext)

                // Restore all enabled scheduled time-range blocks
                val alarms = store.getScheduledAlarms()
                for (alarm in alarms) {
                    if (alarm.enabled) {
                        AlarmScheduler.scheduleTimeRangeAlarm(appContext, alarm)
                    }
                }

                // Restore active countdown timer if still in the future
                val snapshot = store.getSnapshot()
                if (snapshot.status == TimerStatus.RUNNING &&
                    snapshot.endTimeEpochMs > System.currentTimeMillis()
                ) {
                    AlarmScheduler.schedule(appContext, snapshot.endTimeEpochMs, snapshot.sessionType)
                    AlarmNotificationHelper.showRunningTimerNotification(
                        appContext,
                        snapshot.sessionType,
                        snapshot.endTimeEpochMs
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
