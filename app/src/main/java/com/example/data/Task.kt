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

/**
 * Represents a file attachment associated with a Task.
 *
 * @param id        Unique stable identifier for this attachment.
 * @param fileName  Display name of the file (can be renamed by the user).
 * @param filePath  Absolute path to the file inside the app's private sandbox directory.
 * @param mimeType  MIME type of the file (e.g. "image/png", "application/pdf").
 * @param fileSize  Size in bytes.
 * @param addedAt   Epoch-millis timestamp of when the attachment was added.
 */
data class TaskAttachment(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val filePath: String,
    val mimeType: String,
    val fileSize: Long,
    val addedAt: Long = System.currentTimeMillis()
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
    val orderIndex: Int = 0,
    val attachments: List<TaskAttachment> = emptyList(),
    /**
     * Project this task belongs to, or null when it lives on the main Tasks
     * list. Maintained at the application level (no foreign key), so a
     * project can be deleted with its tasks or while detaching them.
     */
    val projectId: Long? = null
)
