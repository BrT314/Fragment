package com.example.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while reminders are pending so an aggressive OEM
 * battery manager (MIUI, ColorOS, Funtouch, One UI, EMUI ...) cannot quietly
 * kill the app - and with it every armed alarm - the moment the user leaves
 * the app or clears it from recents.
 *
 * A foreground service is the one signal those ROMs reliably honour: while it
 * runs the app is treated as "in use", so alarms survive and the periodic
 * re-arm loop below can self-heal any alarm the OS still manages to drop.
 * It runs a single low-priority, silent notification and stops itself as soon
 * as no reminder is left to deliver.
 */
class ReminderKeeperService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!startInForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        ensureLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startInForeground(): Boolean = try {
        createChannel(this)
        val notification = buildNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        true
    } catch (t: Throwable) {
        Log.e(TAG, "Unable to promote the reminder keeper to foreground; giving up", t)
        false
    }

    private fun ensureLoop() {
        if (loop?.isActive == true) return
        loop = scope.launch {
            while (isActive) {
                try {
                    // Idempotent: re-arms every pending reminder, so even an
                    // alarm silently dropped by the OS comes back within a few
                    // minutes instead of staying lost until the next app open.
                    ReminderScheduler.rescheduleAllReminders(this@ReminderKeeperService)

                    if (!ReminderScheduler.hasPendingReminders(this@ReminderKeeperService)) {
                        Log.i(TAG, "No pending reminders left; stopping the keeper service")
                        stopSelf()
                        break
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Keeper re-arm cycle failed; will retry", t)
                }
                delay(REARM_INTERVAL_MS)
            }
        }
    }

    companion object {
        private const val TAG = "FragmentsAlarm"
        private const val CHANNEL_ID = "fragments_reminder_keeper"
        private const val NOTIFICATION_ID = 7_001

        /** How often the keeper re-arms every alarm while it runs. */
        private const val REARM_INTERVAL_MS = 15 * 60 * 1000L

        /**
         * Best effort start. On Android 12+ this throws when called from a
         * background context that has no foreground-service exemption, so the
         * caller must not depend on it succeeding from, say, an inexact alarm.
         */
        fun start(context: Context) {
            runCatching {
                val intent = Intent(context, ReminderKeeperService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { t ->
                Log.w(TAG, "Unable to start the reminder keeper service", t)
            }
        }

        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Reminders active",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Shown while reminders are scheduled, so the app can alert you even when it is closed"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        private fun buildNotification(context: Context): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Reminders active")
                .setContentText("Fragments will alert you at the scheduled times")
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setContentIntent(contentIntent)
                .build()
        }
    }
}
