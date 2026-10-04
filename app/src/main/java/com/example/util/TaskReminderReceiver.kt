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
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskReminderReceiver : BroadcastReceiver() {
    companion object {
        const val TAG = "FragmentsAlarm"
        const val CHANNEL_ID = "fragments_task_reminders_channel"
        const val LEGACY_CHANNEL_ID = "fragments_task_reminders"
        const val LEGACY_V2_CHANNEL_ID = "fragments_task_reminders_v2"
        const val CHANNEL_NAME = "Task Reminders"
        const val ACTION_REMINDER = "com.example.action.TASK_REMINDER"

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
                } catch (e: Exception) {
                    Log.w(TAG, "Exception while cleaning legacy channels", e)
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
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val occurrenceId = intent.getStringExtra(EXTRA_OCCURRENCE_ID) ?: "due"
        val fallbackTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Task Reminder"
        val fallbackNotes = intent.getStringExtra(EXTRA_TASK_NOTES)
        val triggerTime = intent.getLongExtra(EXTRA_TRIGGER_TIME, System.currentTimeMillis())

        Log.i(TAG, "BroadcastReceiver onReceive: Alarm fired for Task $taskId, Occurrence $occurrenceId at ${System.currentTimeMillis()} (scheduled: $triggerTime)")

        createNotificationChannel(context)

        // Verify if notifications are enabled at the system level
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Log.w(TAG, "Notifications are disabled at the app system level. Skipping display for Task $taskId.")
            return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = manager.getNotificationChannel(CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) {
                Log.w(TAG, "Notification channel $CHANNEL_ID is muted/blocked by user in system settings. Skipping display.")
                return
            }
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Verify task state in database to prevent ghost notifications for completed, deleted, or unselected occurrences
                val db = AppDatabase.getDatabase(context)
                val task = db.taskDao().getTaskById(taskId)

                if (task != null) {
                    if (task.isCompleted) {
                        Log.d(TAG, "Task $taskId is already completed. Skipping notification.")
                        return@launch
                    }
                    if (!task.reminderEnabled) {
                        Log.d(TAG, "Task $taskId has reminders disabled. Skipping notification.")
                        return@launch
                    }
                    // If this was a custom repeat occurrence, abort if it was removed by user
                    if (occurrenceId != "due" && task.occurrences.none { it.id == occurrenceId }) {
                        Log.d(TAG, "Occurrence $occurrenceId for Task $taskId was deleted. Skipping notification.")
                        return@launch
                    }
                    postNotification(context, manager, task.id, task.title, task.notes, occurrenceId, triggerTime)
                } else if (taskId == 0L) {
                    // Fallback for direct test broadcasts
                    postNotification(context, manager, taskId, fallbackTitle, fallbackNotes, occurrenceId, triggerTime)
                } else {
                    Log.d(TAG, "Task $taskId no longer exists in database. Skipping notification.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error looking up task in database during alarm trigger. Falling back to intent payload.", e)
                postNotification(context, manager, taskId, fallbackTitle, fallbackNotes, occurrenceId, triggerTime)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postNotification(
        context: Context,
        manager: NotificationManager,
        taskId: Long,
        title: String,
        notes: String?,
        occurrenceId: String,
        triggerTime: Long
    ) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_task_id", taskId)
        }
        val notificationId = ((taskId.hashCode() * 31 + occurrenceId.hashCode()) and 0x7FFFFFFF)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeLabel = DateUtils.formatDueTime(triggerTime)
        val typeLabel = if (occurrenceId == "due") "Task Due" else "Reminder"
        val headerLine = "$typeLabel · $timeLabel"
        val fullContent = if (!notes.isNullOrBlank()) "$headerLine\n$notes" else headerLine

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title.ifBlank { "Task Reminder" })
            .setContentText(headerLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullContent))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        // For pre-Oreo, apply sound and vibration directly to the builder
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            builder.setSound(soundUri)
                .setVibrate(VIBRATION_PATTERN)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
        }

        manager.notify(notificationId, builder.build())
        Log.i(TAG, "Successfully posted notification [ID: $notificationId] on channel [$CHANNEL_ID] for Task $taskId ('$title'), Occurrence: $occurrenceId")
    }
}
