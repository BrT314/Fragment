package com.example.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Turns an armed alarm into an actual notification, and handles the notification's own actions
 * (Snooze / Mark done).
 *
 * Robustness rules applied here - a reminder must never be lost silently:
 *  - the notification is built from the alarm payload and is only *suppressed* when the database
 *    proves it is obsolete (task deleted / completed / reminder turned off / occurrence removed);
 *  - if the database cannot be read for any reason the reminder is shown anyway ("fail open");
 *  - nothing in this class is allowed to throw out of [onReceive] or out of its coroutine, because an
 *    escaping exception kills the broadcast and the user simply never sees the reminder.
 */
class TaskReminderReceiver : BroadcastReceiver() {
    companion object {
        const val TAG = "FragmentsAlarm"
        const val CHANNEL_ID = "fragments_task_reminders_channel"
        const val LEGACY_CHANNEL_ID = "fragments_task_reminders"
        const val LEGACY_V2_CHANNEL_ID = "fragments_task_reminders_v2"
        const val CHANNEL_NAME = "Task Reminders"
        const val ACTION_REMINDER = "com.example.action.TASK_REMINDER"
        const val ACTION_SNOOZE = "com.example.action.TASK_REMINDER_SNOOZE"
        const val ACTION_MARK_DONE = "com.example.action.TASK_REMINDER_DONE"

        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_OCCURRENCE_ID = "occurrence_id"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_TASK_NOTES = "task_notes"
        const val EXTRA_TRIGGER_TIME = "trigger_time"

        val VIBRATION_PATTERN = longArrayOf(0, 350, 250, 350)

        fun createNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

                // Clean up stale channels from previous versions to ensure fresh, clean channel settings
                try {
                    val legacy = manager.getNotificationChannel(LEGACY_CHANNEL_ID)
                    if (legacy != null) {
                        manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
                        Log.d(TAG, "Deleted legacy notification channel: $LEGACY_CHANNEL_ID")
                    }
                    val legacyV2 = manager.getNotificationChannel(LEGACY_V2_CHANNEL_ID)
                    if (legacyV2 != null) {
                        manager.deleteNotificationChannel(LEGACY_V2_CHANNEL_ID)
                        Log.d(TAG, "Deleted legacy v2 notification channel: $LEGACY_V2_CHANNEL_ID")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Exception while cleaning legacy channels", t)
                }

                // Check if the current channel already exists. If so, preserve user-customized settings.
                val existingChannel = manager.getNotificationChannel(CHANNEL_ID)
                if (existingChannel == null) {
                    val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()

                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Notifications for Fragments task deadlines and reminders"
                        enableLights(true)
                        lightColor = 0xFFF59E0B.toInt()
                        enableVibration(true)
                        vibrationPattern = VIBRATION_PATTERN
                        setShowBadge(true)
                        setSound(soundUri, audioAttributes)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    }
                    manager.createNotificationChannel(channel)
                    Log.i(TAG, "Created stable notification channel [$CHANNEL_ID] with IMPORTANCE_HIGH, default notification sound and vibration")
                }
            }
        }

        /** Stable notification id for a task + occurrence pair. */
        fun notificationId(taskId: Long, occurrenceId: String): Int =
            (taskId.hashCode() * 31 + occurrenceId.hashCode()) and 0x7FFFFFFF
    }

    override fun onReceive(context: Context, intent: Intent) {
        try {
            when (intent.action) {
                ACTION_SNOOZE -> handleSnooze(context, intent)
                ACTION_MARK_DONE -> handleMarkDone(context, intent)
                else -> handleReminder(context, intent)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Unhandled failure in TaskReminderReceiver for action ${intent.action}", t)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Reminder delivery
    // ---------------------------------------------------------------------------------------------

    private fun handleReminder(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val occurrenceId = intent.getStringExtra(EXTRA_OCCURRENCE_ID) ?: ReminderScheduler.OCCURRENCE_DUE
        val fallbackTitle = intent.getStringExtra(EXTRA_TASK_TITLE).orEmpty()
        val fallbackNotes = intent.getStringExtra(EXTRA_TASK_NOTES)
        val triggerTime = intent.getLongExtra(EXTRA_TRIGGER_TIME, System.currentTimeMillis())

        Log.i(
            TAG,
            "Alarm fired for Task $taskId/'$occurrenceId' at ${DateUtils.formatDetailedDateTime(System.currentTimeMillis())} " +
                "(scheduled for ${DateUtils.formatDetailedDateTime(triggerTime)}, " +
                "delay=${System.currentTimeMillis() - triggerTime} ms)"
        )

        createNotificationChannel(context)

        if (!notificationsAllowed(context)) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val lookup: Result<Task?>? = if (taskId == 0L) null else runCatching {
                    AppDatabase.getDatabase(context).taskDao().getTaskById(taskId)
                }

                if (lookup?.isFailure == true) {
                    // The database is unreachable. Showing a reminder for a stale task is far better
                    // than losing the reminder entirely, so fall back to the alarm payload.
                    Log.w(TAG, "Database lookup failed for Task $taskId; posting reminder from the alarm payload")
                    postNotification(context, taskId, fallbackTitle, fallbackNotes, occurrenceId, triggerTime)
                    return@launch
                }

                val task = lookup?.getOrNull()
                when {
                    taskId == 0L -> {
                        // Direct/test broadcasts without a task id.
                        postNotification(context, taskId, fallbackTitle, fallbackNotes, occurrenceId, triggerTime)
                    }
                    task == null -> Log.d(TAG, "Task $taskId no longer exists in the database. Skipping notification.")
                    task.isCompleted -> Log.d(TAG, "Task $taskId is already completed. Skipping notification.")
                    !task.reminderEnabled -> Log.d(TAG, "Task $taskId has reminders disabled. Skipping notification.")
                    isRemovedOccurrence(task, occurrenceId) ->
                        Log.d(TAG, "Occurrence '$occurrenceId' of Task $taskId was removed. Skipping notification.")
                    else -> postNotification(context, taskId, task.title, task.notes, occurrenceId, triggerTime)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Reminder pipeline failed for Task $taskId/'$occurrenceId'; posting from the alarm payload", t)
                runCatching { postNotification(context, taskId, fallbackTitle, fallbackNotes, occurrenceId, triggerTime) }
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    /** true when the alarm belongs to a custom occurrence the user has since deleted. */
    private fun isRemovedOccurrence(task: Task, occurrenceId: String): Boolean {
        if (occurrenceId == ReminderScheduler.OCCURRENCE_DUE) return false
        if (ReminderScheduler.isSnoozeOccurrence(occurrenceId)) return false
        return task.occurrences.none { it.id == occurrenceId }
    }

    private fun notificationsAllowed(context: Context): Boolean {
        return try {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                Log.w(TAG, "Notifications are disabled at the app system level. Skipping display.")
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = manager?.getNotificationChannel(CHANNEL_ID)
                if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
                    Log.w(TAG, "Notification channel $CHANNEL_ID is muted/blocked by the user. Skipping display.")
                    return false
                }
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to verify notification availability; attempting delivery anyway", t)
            true
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Notification actions
    // ---------------------------------------------------------------------------------------------

    private fun handleSnooze(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val occurrenceId = intent.getStringExtra(EXTRA_OCCURRENCE_ID) ?: ReminderScheduler.OCCURRENCE_DUE
        val title = intent.getStringExtra(EXTRA_TASK_TITLE).orEmpty()
        val notes = intent.getStringExtra(EXTRA_TASK_NOTES)

        cancelNotification(context, taskId, occurrenceId)

        if (taskId == 0L) return
        try {
            ReminderScheduler.scheduleSnooze(
                context = context,
                taskId = taskId,
                title = title.ifBlank { "Task Reminder" },
                notes = notes
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to snooze Task $taskId", t)
        }
    }

    private fun handleMarkDone(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val occurrenceId = intent.getStringExtra(EXTRA_OCCURRENCE_ID) ?: ReminderScheduler.OCCURRENCE_DUE
        cancelNotification(context, taskId, occurrenceId)

        if (taskId == 0L) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDatabase.getDatabase(context).taskDao()
                val task = dao.getTaskById(taskId)
                if (task != null) {
                    ReminderScheduler.cancelReminders(context, taskId, task.occurrences.map { it.id })
                    dao.updateTask(task.copy(isCompleted = true, completedAt = System.currentTimeMillis()))
                    Log.i(TAG, "Task $taskId marked as done from its reminder notification")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to mark Task $taskId as done", t)
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    private fun cancelNotification(context: Context, taskId: Long, occurrenceId: String) {
        try {
            NotificationManagerCompat.from(context).cancel(notificationId(taskId, occurrenceId))
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to dismiss notification for Task $taskId/'$occurrenceId'", t)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Notification construction
    // ---------------------------------------------------------------------------------------------

    private fun postNotification(
        context: Context,
        taskId: Long,
        title: String,
        notes: String?,
        occurrenceId: String,
        triggerTime: Long
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (manager == null) {
            Log.e(TAG, "NotificationManager unavailable; cannot display the reminder for Task $taskId")
            return
        }
        try {
            manager.notify(
                notificationId(taskId, occurrenceId),
                buildNotification(context, taskId, title, notes, occurrenceId, triggerTime)
            )
            Log.i(
                TAG,
                "Posted notification [ID: ${notificationId(taskId, occurrenceId)}] on channel [$CHANNEL_ID] " +
                    "for Task $taskId ('$title'), occurrence '$occurrenceId'"
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to post the reminder notification for Task $taskId", t)
        }
    }

    private fun buildNotification(
        context: Context,
        taskId: Long,
        rawTitle: String,
        notes: String?,
        occurrenceId: String,
        triggerTime: Long
    ): Notification {
        val title = rawTitle.ifBlank { "Task Reminder" }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TASK_ID, taskId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId(taskId, occurrenceId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeLabel = DateUtils.formatDueTime(triggerTime)
        val typeLabel = when {
            occurrenceId == ReminderScheduler.OCCURRENCE_DUE -> "Task due"
            ReminderScheduler.isSnoozeOccurrence(occurrenceId) -> "Snoozed reminder"
            else -> "Reminder"
        }
        val headerLine = "$typeLabel · $timeLabel"
        val fullContent = if (!notes.isNullOrBlank()) "$headerLine\n$notes" else headerLine

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(headerLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullContent))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(triggerTime)
            .setSound(soundUri)
            .setVibrate(VIBRATION_PATTERN)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setContentIntent(contentIntent)

        // Actions let the user resolve the reminder straight from the notification.
        val actionExtras = {
            Intent(context, TaskReminderReceiver::class.java).apply {
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_OCCURRENCE_ID, occurrenceId)
                putExtra(EXTRA_TASK_TITLE, title)
                putExtra(EXTRA_TASK_NOTES, notes)
            }
        }

        try {
            val snoozeIntent = actionExtras().apply {
                action = ACTION_SNOOZE
                data = Uri.parse("fragments://task/$taskId/occurrence/$occurrenceId/action/snooze")
            }
            val doneIntent = actionExtras().apply {
                action = ACTION_MARK_DONE
                data = Uri.parse("fragments://task/$taskId/occurrence/$occurrenceId/action/done")
            }
            builder.addAction(
                0,
                "Snooze 10 min",
                PendingIntent.getBroadcast(
                    context,
                    notificationId(taskId, occurrenceId) + 1,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            builder.addAction(
                0,
                "Mark done",
                PendingIntent.getBroadcast(
                    context,
                    notificationId(taskId, occurrenceId) + 2,
                    doneIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to attach notification actions; showing a plain reminder", t)
        }

        // For pre-Oreo, apply sound and vibration directly to the builder.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder.setSound(soundUri)
                .setVibrate(VIBRATION_PATTERN)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        return builder.build()
    }
}
