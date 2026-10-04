package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.data.Task

object ReminderScheduler {
    private const val TAG = "FragmentsAlarm"
    private const val PREFS_NAME = "fragments_alarms_prefs"
    private const val PREF_KEY_PREFIX = "task_alarms_"

    /**
     * Checks whether exact alarm scheduling is allowed by the system.
     */
    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            return alarmManager?.canScheduleExactAlarms() ?: true
        }
        return true
    }

    /**
     * Schedules exact alarms for a task's due date/time and all its custom repeat occurrences.
     * Each occurrence is scheduled as an independent native Android alarm event.
     */
    fun scheduleReminders(context: Context, task: Task) {
        // Cancel existing alarms for this task first to avoid orphaned alarms
        cancelReminders(context, task.id)

        if (!task.reminderEnabled || task.isCompleted) {
            Log.d(TAG, "Task ${task.id} reminders not scheduled (enabled=${task.reminderEnabled}, completed=${task.isCompleted})")
            return
        }

        val now = System.currentTimeMillis()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: run {
            Log.e(TAG, "AlarmManager system service not available")
            return
        }

        val canExact = canScheduleExactAlarms(context)
        val scheduledIds = mutableSetOf<String>()

        // 1. Due date & time alarm (independent occurrence)
        val dueTime = task.dueTimestamp
        if (dueTime != null && dueTime > now) {
            val pendingIntent = createPendingIntent(
                context = context,
                taskId = task.id,
                occurrenceId = "due",
                triggerTime = dueTime,
                title = task.title,
                notes = task.notes
            )
            setAlarm(
                alarmManager = alarmManager,
                triggerTime = dueTime,
                pendingIntent = pendingIntent,
                taskId = task.id,
                occurrenceId = "due",
                canExact = canExact
            )
            scheduledIds.add("due")
        }

        // 2. Custom repeat occurrences alarms (each occurrence is an independent alarm event)
        for (occurrence in task.occurrences) {
            if (occurrence.timestamp > now) {
                val pendingIntent = createPendingIntent(
                    context = context,
                    taskId = task.id,
                    occurrenceId = occurrence.id,
                    triggerTime = occurrence.timestamp,
                    title = task.title,
                    notes = task.notes
                )
                setAlarm(
                    alarmManager = alarmManager,
                    triggerTime = occurrence.timestamp,
                    pendingIntent = pendingIntent,
                    taskId = task.id,
                    occurrenceId = occurrence.id,
                    canExact = canExact
                )
                scheduledIds.add(occurrence.id)
            } else {
                Log.d(TAG, "Skipping past occurrence ${occurrence.id} (${occurrence.timestamp} <= $now)")
            }
        }

        // Persist scheduled keys for reliable cancellation later
        saveScheduledOccurrenceIds(context, task.id, scheduledIds)
        Log.i(TAG, "Finished scheduling ${scheduledIds.size} alarms for Task ${task.id} ('${task.title}'). Scheduled occurrences: $scheduledIds")
    }

    /**
     * Cancels all scheduled alarms for the given taskId.
     */
    fun cancelReminders(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val storedIds = getScheduledOccurrenceIds(context, taskId)
        val allIdsToCancel = storedIds + setOf("due")

        for (occId in allIdsToCancel) {
            val pendingIntent = createCancellationPendingIntent(context, taskId, occId)
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
            Log.d(TAG, "Cancelled alarm for Task $taskId, Occurrence $occId")
        }

        clearScheduledOccurrenceIds(context, taskId)
    }

    /**
     * Cancels a specific occurrence alarm for a task.
     */
    fun cancelOccurrence(context: Context, taskId: Long, occurrenceId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createCancellationPendingIntent(context, taskId, occurrenceId)
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d(TAG, "Cancelled specific occurrence alarm for Task $taskId, Occurrence $occurrenceId")

        val stored = getScheduledOccurrenceIds(context, taskId).toMutableSet()
        stored.remove(occurrenceId)
        saveScheduledOccurrenceIds(context, taskId, stored)
    }

    // Backwards-compatible methods
    fun scheduleReminder(context: Context, task: Task) = scheduleReminders(context, task)
    fun cancelReminder(context: Context, taskId: Long) = cancelReminders(context, taskId)

    private fun setAlarm(
        alarmManager: AlarmManager,
        triggerTime: Long,
        pendingIntent: PendingIntent,
        taskId: Long,
        occurrenceId: String,
        canExact: Boolean
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    Log.d(TAG, "Scheduled EXACT_ALLOW_WHILE_IDLE: Task $taskId, Occ $occurrenceId at $triggerTime (${DateUtils.formatDetailedDateTime(triggerTime)})")
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    Log.w(TAG, "Scheduled INEXACT_ALLOW_WHILE_IDLE fallback (exact permission denied): Task $taskId, Occ $occurrenceId at $triggerTime")
                }
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                Log.d(TAG, "Scheduled pre-M exact alarm: Task $taskId, Occ $occurrenceId at $triggerTime")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException scheduling exact alarm for Task $taskId, Occ $occurrenceId; attempting inexact fallback", e)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            } catch (e2: Exception) {
                Log.e(TAG, "Fatal failure scheduling fallback alarm for Task $taskId, Occ $occurrenceId", e2)
            }
        }
    }

    private fun createPendingIntent(
        context: Context,
        taskId: Long,
        occurrenceId: String,
        triggerTime: Long,
        title: String,
        notes: String?
    ): PendingIntent {
        val requestCode = getRequestCode(taskId, occurrenceId)
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMINDER
            data = Uri.parse("fragments://task/$taskId/occurrence/$occurrenceId")
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(TaskReminderReceiver.EXTRA_OCCURRENCE_ID, occurrenceId)
            putExtra(TaskReminderReceiver.EXTRA_TRIGGER_TIME, triggerTime)
            putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, title)
            putExtra(TaskReminderReceiver.EXTRA_TASK_NOTES, notes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createCancellationPendingIntent(
        context: Context,
        taskId: Long,
        occurrenceId: String
    ): PendingIntent {
        val requestCode = getRequestCode(taskId, occurrenceId)
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMINDER
            data = Uri.parse("fragments://task/$taskId/occurrence/$occurrenceId")
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun getRequestCode(taskId: Long, occurrenceId: String): Int {
        return (taskId.hashCode() * 31 + occurrenceId.hashCode()) and 0x7FFFFFFF
    }

    private fun saveScheduledOccurrenceIds(context: Context, taskId: Long, ids: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet("$PREF_KEY_PREFIX$taskId", ids).apply()
    }

    private fun getScheduledOccurrenceIds(context: Context, taskId: Long): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet("$PREF_KEY_PREFIX$taskId", emptySet()) ?: emptySet()
    }

    private fun clearScheduledOccurrenceIds(context: Context, taskId: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("$PREF_KEY_PREFIX$taskId").apply()
    }
}
