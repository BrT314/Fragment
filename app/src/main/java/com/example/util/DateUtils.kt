package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.ENGLISH)
    private val monthDayFormat = SimpleDateFormat("MMM d", Locale.ENGLISH)
    private val fullDateFormat = SimpleDateFormat("yyyy/M/d", Locale.ENGLISH)

    fun formatNoteDate(timestamp: Long): String {
        val now = Calendar.getInstance()
        val noteDate = Calendar.getInstance().apply { timeInMillis = timestamp }

        val isToday = now.get(Calendar.YEAR) == noteDate.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == noteDate.get(Calendar.DAY_OF_YEAR)

        val isYesterday = now.get(Calendar.YEAR) == noteDate.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - noteDate.get(Calendar.DAY_OF_YEAR) == 1

        return when {
            isToday -> "Today, ${timeFormat.format(Date(timestamp))}"
            isYesterday -> "Yesterday, ${timeFormat.format(Date(timestamp))}"
            now.get(Calendar.YEAR) == noteDate.get(Calendar.YEAR) -> monthDayFormat.format(Date(timestamp))
            else -> fullDateFormat.format(Date(timestamp))
        }
    }

    fun formatDetailedDateTime(timestamp: Long): String {
        return SimpleDateFormat("MMMM d, yyyy · HH:mm", Locale.ENGLISH).format(Date(timestamp))
    }

    fun formatDueDate(timestamp: Long): String {
        return SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH).format(Date(timestamp))
    }

    fun formatDueTime(timestamp: Long): String {
        return SimpleDateFormat("HH:mm", Locale.ENGLISH).format(Date(timestamp))
    }

    fun formatCardDue(dueTimestamp: Long?, legacyDueDate: String?): String? {
        if (dueTimestamp == null) return legacyDueDate?.ifBlank { null }
        val now = Calendar.getInstance()
        val due = Calendar.getInstance().apply { timeInMillis = dueTimestamp }
        val isToday = now.get(Calendar.YEAR) == due.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == due.get(Calendar.DAY_OF_YEAR)
        val isTomorrow = now.get(Calendar.YEAR) == due.get(Calendar.YEAR) &&
                due.get(Calendar.DAY_OF_YEAR) - now.get(Calendar.DAY_OF_YEAR) == 1

        val timeStr = timeFormat.format(Date(dueTimestamp))
        return when {
            isToday -> "Today, $timeStr"
            isTomorrow -> "Tomorrow, $timeStr"
            now.get(Calendar.YEAR) == due.get(Calendar.YEAR) ->
                SimpleDateFormat("MMM d · HH:mm", Locale.ENGLISH).format(Date(dueTimestamp))
            else ->
                SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.ENGLISH).format(Date(dueTimestamp))
        }
    }
}
