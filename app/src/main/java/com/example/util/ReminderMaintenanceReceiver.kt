package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Keeps the alarm set alive.
 *
 * Receives:
 *  - BOOT_COMPLETED / QUICKBOOT_POWERON: repeating alarms do not survive a reboot, so every reminder
 *    must be re-armed by hand (this is the classic "reminders stopped working after restart" bug);
 *  - MY_PACKAGE_REPLACED: app update clears alarms;
 *  - TIME_SET / TIMEZONE_CHANGED / DATE_CHANGED: RTC alarms are wall-clock based, so a clock or
 *    timezone change shifts every pending reminder;
 *  - ACTION_MAINTENANCE: the periodic watchdog from [ReminderScheduler.scheduleMaintenance], which
 *    re-arms reminders even if the OS or an OEM battery manager silently dropped them.
 *
 * Renamed from BootCompletedReceiver because it now handles more than boot.
 */
class ReminderMaintenanceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) {
            Log.d(TAG, "Ignoring unsupported action: $action")
            return
        }

        Log.d(TAG, "Reminder maintenance triggered by: $action")
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.rescheduleAllReminders(context)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to re-arm reminders after $action", t)
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "FragmentsAlarm"

        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            ReminderScheduler.ACTION_MAINTENANCE
        )
    }
}
