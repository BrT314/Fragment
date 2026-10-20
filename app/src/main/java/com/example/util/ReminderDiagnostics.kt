package com.example.util

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat

/**
 * Everything the UI needs to tell the user *why* a reminder might not arrive on time, plus the
 * one-tap shortcuts into the relevant system screens.
 */
data class ReminderHealth(
    val notificationsEnabled: Boolean,
    val channelBlocked: Boolean,
    val exactAlarmsAllowed: Boolean,
    val batteryOptimizationSupported: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val tracksSystemAlarms: Boolean,
    val systemAlarmArmedAt: Long?
) {
    /** Issues that make reminders late or silent outright. */
    val hasBlockingIssue: Boolean
        get() = !notificationsEnabled || channelBlocked || !exactAlarmsAllowed

    val batteryRestricted: Boolean
        get() = batteryOptimizationSupported && !batteryOptimizationIgnored

    val needsAttention: Boolean
        get() = hasBlockingIssue || batteryRestricted

    companion object {
        /** Optimistic default used while the real state is being measured. */
        val UNKNOWN = ReminderHealth(
            notificationsEnabled = true,
            channelBlocked = false,
            exactAlarmsAllowed = true,
            batteryOptimizationSupported = false,
            batteryOptimizationIgnored = true,
            tracksSystemAlarms = ReminderScheduler.USE_ALARM_CLOCK_API,
            systemAlarmArmedAt = null
        )
    }
}

object ReminderDiagnostics {
    private const val TAG = "FragmentsAlarm"

    fun snapshot(context: Context): ReminderHealth {
        val notificationsEnabled = try {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read notification availability", t)
            true
        }

        // A muted "Task Reminders" channel silences every reminder while the app-level switch still
        // looks enabled - a very common cause of "it never notifies me" that used to fail silently.
        val channelBlocked = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = notificationManager?.getNotificationChannel(TaskReminderReceiver.CHANNEL_ID)
                channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE
            } else {
                false
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read the reminder channel state", t)
            false
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryOptimizationIgnored = try {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read battery optimisation state", t)
            true
        }

        val tracksSystemAlarms = ReminderScheduler.USE_ALARM_CLOCK_API
        val systemAlarmArmedAt = if (tracksSystemAlarms) nextSystemAlarmClock(context) else null

        return ReminderHealth(
            notificationsEnabled = notificationsEnabled,
            channelBlocked = channelBlocked,
            exactAlarmsAllowed = ReminderScheduler.canScheduleExactAlarms(context),
            batteryOptimizationSupported = powerManager != null,
            batteryOptimizationIgnored = batteryOptimizationIgnored,
            tracksSystemAlarms = tracksSystemAlarms,
            systemAlarmArmedAt = systemAlarmArmedAt
        )
    }

    /** The next user-visible alarm the OS actually holds for this app, straight from AlarmManager. */
    fun nextSystemAlarmClock(context: Context): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return null
        return try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.nextAlarmClock?.triggerTime
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to read the next system alarm", t)
            null
        }
    }

    /** "Alarms & reminders" special access screen (Android 12+). */
    fun openExactAlarmSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafely(context, intent)) return true
        }
        return openAppDetails(context)
    }

    fun openNotificationSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafely(context, intent)) return true
        return openAppDetails(context)
    }

    /**
     * Asks the system to exempt Fragments from battery optimisation. Falls back to the battery
     * optimisation list when the direct request is not available on the device.
     */
    fun requestBatteryOptimizationExemption(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafely(context, intent)) return true
        }
        return openBatteryOptimizationSettings(context)
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafely(context, intent)) return true
        }
        return openAppDetails(context)
    }

    fun openAppDetails(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafely(context, intent)
    }

    /**
     * Opens the manufacturer's "autostart / protected apps" screen.
     *
     * This is the only thing that survives a swipe out of the recents list on
     * MIUI, HyperOS, EMUI, ColorOS, Funtouch and similar ROMs: without the
     * exemption the system treats the swipe as a force stop, which cancels every
     * pending alarm and stops the app's receivers from being restarted. No amount
     * of in-app code can bring those alarms back afterwards.
     *
     * There is no public API for this screen, so the known components are tried
     * in order and the app details page is the last resort.
     */
    fun openAutostartSettings(context: Context): Boolean {
        // Some ROMs answer to an action instead of an explicit component.
        val actions = listOf(
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT),
            Intent("miui.intent.action.OP_AUTO_START")
        )
        for (intent in actions) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (context.packageManager.resolveActivity(intent, 0) != null && startSafely(context, intent)) {
                return true
            }
        }

        val components = listOf(
            // Xiaomi / Redmi / POCO (MIUI, HyperOS)
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            // Huawei / Honor
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            // OPPO / realme / OnePlus (ColorOS, realme UI, OxygenOS)
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startupapp.StartupAppListActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
            // ColorOS 12+ keeps the per-app switch inside "app battery management"
            ComponentName("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
            ComponentName("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerConsumptionActivity"),
            // vivo / iQOO
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            // Meizu
            ComponentName("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"),
            // Letv / Asus / Samsung
            ComponentName("com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"),
            ComponentName("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
            ComponentName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")
        )

        for (component in components) {
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (context.packageManager.resolveActivity(intent, 0) != null && startSafely(context, intent)) {
                return true
            }
        }

        return openAppDetails(context)
    }

    private fun startSafely(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No activity available for ${intent.action}")
            false
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to open settings for ${intent.action}", t)
            false
        }
    }
}
