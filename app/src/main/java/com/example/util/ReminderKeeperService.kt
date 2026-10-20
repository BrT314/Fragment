package com.example.util

// The foreground "reminder keeper" service that used to live here has been
// removed: its persistent "Reminders active" notification competed with the
// reminders themselves without making them more reliable. Re-arming now relies
// on AlarmManager.setAlarmClock() alarms, the boot/time-change receivers, the
// app launch path and the periodic watchdog in ReminderScheduler.
