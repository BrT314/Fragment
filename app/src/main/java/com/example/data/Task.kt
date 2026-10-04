package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.util.UUID

data class ReminderOccurrence(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long
)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val isCompleted: Boolean = false,
    val dueDate: String? = null,
    val dueTimestamp: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderTimestamp: Long? = null,
    val occurrences: List<ReminderOccurrence> = emptyList(),
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val orderIndex: Int = 0
)
