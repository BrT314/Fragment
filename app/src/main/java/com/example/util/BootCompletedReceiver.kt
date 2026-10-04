package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d("FragmentsAlarm", "BootCompletedReceiver triggered with action: $action")
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val pendingTasks = db.taskDao().getPendingTasksWithReminders()
                    Log.d("FragmentsAlarm", "Rescheduling alarms for ${pendingTasks.size} pending tasks after $action")
                    for (task in pendingTasks) {
                        ReminderScheduler.scheduleReminders(context, task)
                    }
                } catch (e: Exception) {
                    Log.e("FragmentsAlarm", "Failed to reschedule alarms on $action", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
