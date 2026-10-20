package com.example.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.MainActivity
import com.example.data.AppDatabase
import com.example.data.Task

/**
 * Central place that arms and disarms the native Android alarms behind every task reminder.
 *
 * Reliability notes (these are the fixes for "reminders arrive a few minutes late, or never"):
 *
 *  1. Reminders are armed as *user visible alarm clock* alarms (AlarmManager#setAlarmClock) whenever
 *     exact alarms are permitted. Those are delivered exactly, are exempt from Doze / App Standby
 *     batching, and are the only alarm flavour aggressive OEM ROMs (MIUI, EMUI, ColorOS, Funtouch,
 *     One UI) reliably honour. If that API is rejected the scheduler degrades gracefully:
 *     setExactAndAllowWhileIdle -> setAndAllowWhileIdle (inexact, may drift) -> set().
 *     Set [USE_ALARM_CLOCK_API] to false to always use plain exact alarms instead.
 *
 *  2. Every task keeps a persisted registry of the occurrence ids that currently hold a live alarm.
 *     Cancellation walks that registry, so a reminder can never be orphaned and fire after the task
 *     was edited, completed or deleted.
 *
 *  3. [scheduleMaintenance] arms a low cost watchdog that re-arms every pending reminder every few
 *     hours. Combined with [rescheduleAllReminders] on boot / app update / clock change / app launch
 *     this makes the alarm set self healing: even if the OS or an OEM task killer drops alarms, they
 *     come back without the user having to remember to re-open each task.
 */
object ReminderScheduler {
    private const val TAG = "FragmentsAlarm"
    private const val PREFS_NAME = "fragments_alarms_prefs"
    private const val PREF_KEY_PREFIX = "task_alarms_"

    /** Occurrence id used for the task's own due date & time alarm. */
    const val OCCURRENCE_DUE = "due"

    /** Occurrence ids for snoozed reminders look like "snooze_<epochMillis>". */
    const val OCCURRENCE_SNOOZE_PREFIX = "snooze_"

    /** How long a snoozed reminder waits before firing again. */
    const val SNOOZE_DURATION_MS = 10 * 60 * 1000L

    /**
     * A reminder saved slightly after the minute it was set for (the picker has a
     * one-minute resolution) still fires instead of being dropped silently.
     */
    private const val IMMEDIATE_GRACE_MS = 2 * 60 * 1000L

    /** Broadcast action used by the maintenance watchdog. */
    const val ACTION_MAINTENANCE = "com.example.action.REMINDER_MAINTENANCE"

    private const val MAINTENANCE_REQUEST_CODE = 1_905_301
    private const val MAINTENANCE_INTERVAL_MS = 6 * 60 * 60 * 1000L

    /**
     * true  -> arm reminders as system "alarm clock" alarms (most reliable, shows the alarm icon in
     *          the status bar / lock screen "next alarm" line).
     * false -> arm reminders with setExactAndAllowWhileIdle instead (invisible, slightly less
     *          resilient on some OEM ROMs).
     */
    const val USE_ALARM_CLOCK_API = true

    fun isSnoozeOccurrence(occurrenceId: String): Boolean =
        occurrenceId.startsWith(OCCURRENCE_SNOOZE_PREFIX)

    /**
     * Whether the OS currently lets this app schedule exact alarms.
     * On Android 13+ this is false unless USE_EXACT_ALARM is held (granted at install) or the user
     * granted SCHEDULE_EXACT_ALARM from the "Alarms & reminders" special access screen.
     */
    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                alarmManager?.canScheduleExactAlarms() ?: true
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to query canScheduleExactAlarms()", t)
                false
            }
        }
        return true
    }

    /**
     * Cancels every alarm previously registered for [task] and re-arms the task's due date & time
     * plus each of its custom repeat occurrences as independent native alarms.
     */
    fun scheduleReminders(context: Context, task: Task) {
        // Snapshot the registry before it is wiped, so a reminder that has just been
        // delivered is not replayed by this re-arm pass.
        val previouslyArmed = getRegisteredOccurrenceIds(context, task.id)

        // Cancel first so an edited / cleared occurrence can never leave an orphan alarm behind.
        cancelReminders(context, task.id)

        if (!task.reminderEnabled || task.isCompleted) {
            Log.d(
                TAG,
                "Task ${task.id} reminders not scheduled (enabled=${task.reminderEnabled}, completed=${task.isCompleted})"
            )
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        if (alarmManager == null) {
            Log.e(TAG, "AlarmManager system service not available; cannot arm Task ${task.id}")
            return
        }

        val canExact = canScheduleExactAlarms(context)
        val now = System.currentTimeMillis()
        val registered = mutableSetOf<String>()

        fun arm(occurrenceId: String, triggerTime: Long) {
            val current = System.currentTimeMillis()
            val effectiveTime = when {
                triggerTime > current -> triggerTime
                // The picker works in whole minutes, so a reminder saved a moment
                // after the chosen minute would otherwise be dropped in silence.
                // Fire it a couple of seconds from now - but only the first time,
                // never on a later re-arm of an alarm that already went off.
                occurrenceId !in previouslyArmed && current - triggerTime <= IMMEDIATE_GRACE_MS ->
                    current + 2_000L
                else -> {
                    Log.d(
                        TAG,
                        "Skipping past occurrence '$occurrenceId' of Task ${task.id} " +
                            "($triggerTime <= $current)"
                    )
                    return
                }
            }

            val pendingIntent = createReminderPendingIntent(
                context = context,
                taskId = task.id,
                occurrenceId = occurrenceId,
                triggerTime = effectiveTime,
                title = task.title,
                notes = task.notes
            )
            setAlarm(
                context = context,
                alarmManager = alarmManager,
                taskId = task.id,
                occurrenceId = occurrenceId,
                triggerTime = effectiveTime,
                pendingIntent = pendingIntent,
                canExact = canExact
            )
            registered.add(occurrenceId)
        }

        // 1. Due date & time alarm.
        task.dueTimestamp?.let { arm(OCCURRENCE_DUE, it) }

        // 2. Custom repeat occurrences, each one an independent alarm event.
        task.occurrences
            .sortedBy { it.timestamp }
            .forEach { arm(it.id, it.timestamp) }

        saveRegisteredOccurrenceIds(context, task.id, registered)
        Log.i(
            TAG,
            "Armed ${registered.size} alarm(s) for Task ${task.id} ('${task.title}'), " +
                "exact=$canExact, occurrences=$registered, now=${DateUtils.formatDetailedDateTime(now)}"
        )
    }

    /**
     * Cancels all alarms for [taskId].
     *
     * @param extraOccurrenceIds occurrence ids that should be cancelled in addition to the persisted
     *        registry. Callers that still hold the task should pass its occurrence ids so alarms are
     *        cleaned up even if the registry was lost (app data restore, ROM cleanup, ...).
     */
    fun cancelReminders(
        context: Context,
        taskId: Long,
        extraOccurrenceIds: Collection<String> = emptyList()
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: run {
            clearRegisteredOccurrenceIds(context, taskId)
            return
        }
        val idsToCancel = getRegisteredOccurrenceIds(context, taskId) +
            extraOccurrenceIds +
            OCCURRENCE_DUE

        for (occurrenceId in idsToCancel) {
            cancelPendingIntent(context, alarmManager, taskId, occurrenceId)
        }

        clearRegisteredOccurrenceIds(context, taskId)
        Log.d(TAG, "Disarmed ${idsToCancel.size} alarm(s) for Task $taskId: $idsToCancel")
    }

    /** Cancels a single occurrence alarm and drops it from the task's registry. */
    fun cancelOccurrence(context: Context, taskId: Long, occurrenceId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelPendingIntent(context, alarmManager, taskId, occurrenceId)

        val stored = getRegisteredOccurrenceIds(context, taskId).toMutableSet()
        stored.remove(occurrenceId)
        saveRegisteredOccurrenceIds(context, taskId, stored)
        Log.d(TAG, "Disarmed occurrence '$occurrenceId' for Task $taskId")
    }

    /**
     * Arms an ad-hoc alarm [delayMs] from now for a snoozed reminder. Snooze alarms are registered in
     * the task registry so they are cancelled together with the task.
     *
     * Title and notes are carried through so snoozing never needs a database round trip.
     */
    fun scheduleSnooze(
        context: Context,
        taskId: Long,
        title: String,
        notes: String?,
        delayMs: Long = SNOOZE_DURATION_MS
    ): Long? {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val triggerTime = System.currentTimeMillis() + delayMs
        val occurrenceId = "$OCCURRENCE_SNOOZE_PREFIX$triggerTime"

        val pendingIntent = createReminderPendingIntent(
            context = context,
            taskId = taskId,
            occurrenceId = occurrenceId,
            triggerTime = triggerTime,
            title = title,
            notes = notes
        )

        setAlarm(
            context = context,
            alarmManager = alarmManager,
            taskId = taskId,
            occurrenceId = occurrenceId,
            triggerTime = triggerTime,
            pendingIntent = pendingIntent,
            canExact = canScheduleExactAlarms(context)
        )

        addRegisteredOccurrenceId(context, taskId, occurrenceId)

        Log.i(TAG, "Snoozed Task $taskId until ${DateUtils.formatDetailedDateTime(triggerTime)}")
        return triggerTime
    }

    // Backwards-compatible method names kept so existing call sites and tests keep working.
    fun scheduleReminder(context: Context, task: Task) = scheduleReminders(context, task)
    fun cancelReminder(context: Context, taskId: Long) = cancelReminders(context, taskId)

    /**
     * Re-arms every reminder stored in the database. Safe to call repeatedly - it is the self-healing
     * path used on boot, on app update, after a clock/timezone change, on app launch and from the
     * periodic watchdog.
     */
    suspend fun rescheduleAllReminders(context: Context) {
        try {
            val db = AppDatabase.getDatabase(context)
            val pendingTasks = db.taskDao().getPendingTasksWithReminders()
            Log.i(TAG, "Re-arming reminders for ${pendingTasks.size} pending task(s)")
            for (task in pendingTasks) {
                scheduleReminders(context, task)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to re-arm reminders", t)
        }
        scheduleMaintenance(context)
    }

    /** Whether at least one unfinished task still has reminders switched on. */
    suspend fun hasPendingReminders(context: Context): Boolean = runCatching {
        AppDatabase.getDatabase(context).taskDao().getPendingTasksWithReminders().isNotEmpty()
    }.getOrDefault(false)

    /**
     * Fires a real reminder 10 seconds from now through the exact same path as a
     * task alarm: AlarmManager -> TaskReminderReceiver -> notification. Lets the
     * user (and the reliability dialog) prove end-to-end delivery on a device
     * whose battery manager may be blocking notifications.
     */
    fun scheduleTestReminder(context: Context, delayMs: Long = 10_000L): Long? {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val triggerTime = System.currentTimeMillis() + delayMs
        val occurrenceId = "test_$triggerTime"

        val pendingIntent = createReminderPendingIntent(
            context = context,
            taskId = 0L,
            occurrenceId = occurrenceId,
            triggerTime = triggerTime,
            title = "Fragments test reminder",
            notes = "If you can see this, reminders are delivered on this device."
        )

        setAlarm(
            context = context,
            alarmManager = alarmManager,
            taskId = 0L,
            occurrenceId = occurrenceId,
            triggerTime = triggerTime,
            pendingIntent = pendingIntent,
            canExact = canScheduleExactAlarms(context)
        )

        Log.i(TAG, "Test reminder armed for ${DateUtils.formatDetailedDateTime(triggerTime)}")
        return triggerTime
    }

    /**
     * Arms a cheap repeating watchdog (inexact on purpose - it needs no special permission) that
     * re-arms all reminders a few times a day. This is what recovers alarms silently dropped by the
     * OS or by OEM battery managers while the app was never opened.
     */
    fun scheduleMaintenance(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = System.currentTimeMillis() + MAINTENANCE_INTERVAL_MS
        try {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC,
                triggerAt,
                MAINTENANCE_INTERVAL_MS,
                createMaintenancePendingIntent(context)
            )
            Log.d(TAG, "Watchdog armed, next maintenance ~${DateUtils.formatDetailedDateTime(triggerAt)}")
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to arm the reminder watchdog", t)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------------------------------

    private fun setAlarm(
        context: Context,
        alarmManager: AlarmManager,
        taskId: Long,
        occurrenceId: String,
        triggerTime: Long,
        pendingIntent: PendingIntent,
        canExact: Boolean
    ) {
        val label = "Task $taskId/'$occurrenceId'"
        val whenText = DateUtils.formatDetailedDateTime(triggerTime)

        if (canExact && USE_ALARM_CLOCK_API) {
            try {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(
                        triggerTime,
                        createShowIntent(context, taskId, occurrenceId)
                    ),
                    pendingIntent
                )
                Log.i(TAG, "ARMED as user-visible alarm clock: $label at $whenText")
                return
            } catch (t: Throwable) {
                // SecurityException when exact alarms were revoked, or an OEM quirk.
                Log.w(TAG, "setAlarmClock rejected for $label, falling back to exact alarm", t)
            }
        }

        try {
            when {
                canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    Log.i(TAG, "ARMED exact (allow-while-idle): $label at $whenText")
                }
                canExact -> {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    Log.i(TAG, "ARMED exact: $label at $whenText")
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    Log.w(
                        TAG,
                        "ARMED INEXACT fallback (exact alarms not permitted - the reminder may arrive " +
                            "a few minutes late): $label at $whenText"
                    )
                }
                else -> {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    Log.w(TAG, "ARMED inexact legacy fallback: $label at $whenText")
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to arm exact alarm for $label, trying the inexact fallback", t)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            } catch (inner: Throwable) {
                Log.e(TAG, "Fatal failure arming any alarm for $label", inner)
            }
        }
    }

    private fun cancelPendingIntent(
        context: Context,
        alarmManager: AlarmManager,
        taskId: Long,
        occurrenceId: String
    ) {
        val requestCode = getRequestCode(taskId, occurrenceId)
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMINDER
            data = reminderUri(taskId, occurrenceId)
        }
        try {
            // filterEquals() ignores extras, so this resolves to the same PendingIntent that was used
            // when the alarm was armed, regardless of the payload it carries.
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to cancel alarm for Task $taskId/'$occurrenceId'", t)
        }
    }

    private fun createReminderPendingIntent(
        context: Context,
        taskId: Long,
        occurrenceId: String,
        triggerTime: Long,
        title: String,
        notes: String?
    ): PendingIntent {
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_REMINDER
            data = reminderUri(taskId, occurrenceId)
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(TaskReminderReceiver.EXTRA_OCCURRENCE_ID, occurrenceId)
            putExtra(TaskReminderReceiver.EXTRA_TRIGGER_TIME, triggerTime)
            putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, title)
            putExtra(TaskReminderReceiver.EXTRA_TASK_NOTES, notes)
        }
        return PendingIntent.getBroadcast(
            context,
            getRequestCode(taskId, occurrenceId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Intent the system opens when the user taps the alarm icon for a user-visible alarm. */
    private fun createShowIntent(context: Context, taskId: Long, occurrenceId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TASK_ID, taskId)
        }
        return PendingIntent.getActivity(
            context,
            getRequestCode(taskId, occurrenceId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createMaintenancePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderMaintenanceReceiver::class.java).apply {
            action = ACTION_MAINTENANCE
        }
        return PendingIntent.getBroadcast(
            context,
            MAINTENANCE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun reminderUri(taskId: Long, occurrenceId: String): Uri =
        Uri.parse("fragments://task/$taskId/occurrence/$occurrenceId")

    private fun getRequestCode(taskId: Long, occurrenceId: String): Int =
        (taskId.hashCode() * 31 + occurrenceId.hashCode()) and 0x7FFFFFFF

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Replaces the registry of armed occurrence ids for a task. Callers pass the complete set of ids
     * that currently hold a live alarm.
     */
    private fun saveRegisteredOccurrenceIds(context: Context, taskId: Long, ids: Set<String>) {
        // Copy: SharedPreferences must never be handed the live set instance it returned earlier.
        prefs(context).edit().putStringSet("$PREF_KEY_PREFIX$taskId", HashSet(ids)).apply()
    }

    /** Adds a single armed occurrence id (used for ad-hoc snooze alarms) without dropping the rest. */
    private fun addRegisteredOccurrenceId(context: Context, taskId: Long, occurrenceId: String) {
        val merged = getRegisteredOccurrenceIds(context, taskId).toMutableSet()
        merged.add(occurrenceId)
        saveRegisteredOccurrenceIds(context, taskId, merged)
    }

    private fun getRegisteredOccurrenceIds(context: Context, taskId: Long): Set<String> {
        val stored = prefs(context).getStringSet("$PREF_KEY_PREFIX$taskId", emptySet()) ?: emptySet()
        return HashSet(stored)
    }

    private fun clearRegisteredOccurrenceIds(context: Context, taskId: Long) {
        prefs(context).edit().remove("$PREF_KEY_PREFIX$taskId").apply()
    }
}
