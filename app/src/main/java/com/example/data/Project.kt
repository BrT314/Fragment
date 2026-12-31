package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A user-created project that groups related tasks (a thesis, a job hunt, a
 * course project). Tasks reference a project through [Task.projectId]; the
 * link is maintained at the application level, so deleting a project can
 * either delete its tasks or detach them back to the main list.
 *
 * Completed tasks inside a project are only shown inside that project's view -
 * they never surface in the main Tasks list or its Completed section.
 */
@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val orderIndex: Int = 0
)
