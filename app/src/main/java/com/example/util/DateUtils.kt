package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    // SimpleDateFormat is NOT thread-safe. These formatters are reached both from the UI thread
    // (task list / editor) and from the background thread that fires reminders, so every formatter
    // must be thread-confined. Sharing a single instance produced corrupted output and occasional
    // ArrayIndexOutOfBoundsException crashes inside the reminder receiver - which silently swallowed
    // notifications. One formatter per thread fixes that.
    private val timeFormat = threadLocalFormatter("HH:mm")
    private val monthDayFormat = threadLocalFormatter("MMM d")
    private val fullDateFormat = threadLocalFormatter("yyyy/M/d")
    private val detailedFormat = threadLocalFormatter("MMMM d, yyyy · HH:mm")
    private val fullDateOnlyFormat = threadLocalFormatter("MMMM d, yyyy")
    private val monthDayTimeFormat = threadLocalFormatter("MMM d · HH:mm")
    private val monthDayYearTimeFormat = threadLocalFormatter("MMM d, yyyy · HH:mm")

    private fun threadLocalFormatter(pattern: String): ThreadLocal<SimpleDateFormat> =
        object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat(pattern, Locale.ENGLISH)
        }

    fun formatNoteDate(timestamp: Long): String {
        val now = Calendar.getInstance()
        val noteDate = Calendar.getInstance().apply { timeInMillis = timestamp }

        val isToday = now.get(Calendar.YEAR) == noteDate.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == noteDate.get(Calendar.DAY_OF_YEAR)

        val isYesterday = now.get(Calendar.YEAR) == noteDate.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - noteDate.get(Calendar.DAY_OF_YEAR) == 1

        return when {
            isToday -> "Today, ${timeFormat.get().format(Date(timestamp))}"
            isYesterday -> "Yesterday, ${timeFormat.get().format(Date(timestamp))}"
            now.get(Calendar.YEAR) == noteDate.get(Calendar.YEAR) -> monthDayFormat.get().format(Date(timestamp))
            else -> fullDateFormat.get().format(Date(timestamp))
        }
    }

    fun formatDetailedDateTime(timestamp: Long): String {
        return detailedFormat.get().format(Date(timestamp))
    }

    fun formatDueDate(timestamp: Long): String {
        return fullDateOnlyFormat.get().format(Date(timestamp))
    }

    fun formatDueTime(timestamp: Long): String {
        return timeFormat.get().format(Date(timestamp))
    }

    fun formatCardDue(dueTimestamp: Long?, legacyDueDate: String?): String? {
        if (dueTimestamp == null) return legacyDueDate?.ifBlank { null }
        val now = Calendar.getInstance()
        val due = Calendar.getInstance().apply { timeInMillis = dueTimestamp }
        val isToday = now.get(Calendar.YEAR) == due.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == due.get(Calendar.DAY_OF_YEAR)
        val isTomorrow = now.get(Calendar.YEAR) == due.get(Calendar.YEAR) &&
                due.get(Calendar.DAY_OF_YEAR) - now.get(Calendar.DAY_OF_YEAR) == 1

        val timeStr = timeFormat.get().format(Date(dueTimestamp))
        return when {
            isToday -> "Today, $timeStr"
            isTomorrow -> "Tomorrow, $timeStr"
            now.get(Calendar.YEAR) == due.get(Calendar.YEAR) ->
                monthDayTimeFormat.get().format(Date(dueTimestamp))
            else ->
                monthDayYearTimeFormat.get().format(Date(dueTimestamp))
        }
    }

    /**
     * Human readable "in 2 h 15 min" style description of the distance to a future timestamp.
     * Used by the reminder health card so the user can see that an alarm is genuinely armed.
     */
    fun formatRelativeToNow(timestamp: Long, now: Long = System.currentTimeMillis()): String {
        val delta = timestamp - now
        if (delta <= 0) return "now"
        val totalMinutes = delta / 60_000L
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> if (hours > 0) "in $days d $hours h" else "in $days d"
            hours > 0 -> if (minutes > 0) "in $hours h $minutes min" else "in $hours h"
            minutes > 0 -> "in $minutes min"
            else -> "in less than a minute"
        }
    }
}
