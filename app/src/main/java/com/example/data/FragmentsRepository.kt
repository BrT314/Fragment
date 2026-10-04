package com.example.data

import kotlinx.coroutines.flow.Flow

class FragmentsRepository(
    private val noteDao: NoteDao,
    private val taskDao: TaskDao
) {
    val allNotes: Flow<List<Note>> = noteDao.getAllNotes()
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()

    suspend fun getAllNotesList(): List<Note> = noteDao.getAllNotesList()

    suspend fun insertNote(note: Note): Long = noteDao.insertNote(note)
    suspend fun updateNote(note: Note) = noteDao.updateNote(note)
    suspend fun updateNotes(notes: List<Note>) = noteDao.updateNotes(notes)
    suspend fun updateNotesOrder(orderedNotes: List<Note>) {
        val pinned = orderedNotes.filter { it.isPinned }
        val unpinned = orderedNotes.filter { !it.isPinned }
        val updated = pinned.mapIndexed { index, note ->
            note.copy(orderIndex = index)
        } + unpinned.mapIndexed { index, note ->
            note.copy(orderIndex = index)
        }
        noteDao.updateNotes(updated)
    }
    suspend fun deleteNote(note: Note) = noteDao.deleteNote(note)
    suspend fun toggleNotePin(note: Note) {
        val all = noteDao.getAllNotesList()
        val currentPinned = all.filter { it.isPinned && it.id != note.id }
        val currentUnpinned = all.filter { !it.isPinned && it.id != note.id }

        val (newPinned, newUnpinned) = if (!note.isPinned) {
            val target = note.copy(isPinned = true)
            (listOf(target) + currentPinned) to currentUnpinned
        } else {
            val target = note.copy(isPinned = false)
            currentPinned to (listOf(target) + currentUnpinned)
        }

        val updatedNotes = newPinned.mapIndexed { index, n -> n.copy(orderIndex = index) } +
                newUnpinned.mapIndexed { index, n -> n.copy(orderIndex = index) }
        noteDao.updateNotes(updatedNotes)
    }

    suspend fun insertTask(task: Task): Long = taskDao.insertTask(task)
    suspend fun updateTask(task: Task) = taskDao.updateTask(task)
    suspend fun updateTasks(tasks: List<Task>) = taskDao.updateTasks(tasks)
    suspend fun updateTasksOrder(orderedTasks: List<Task>) {
        val updated = orderedTasks.mapIndexed { index, task ->
            task.copy(orderIndex = index)
        }
        taskDao.updateTasks(updated)
    }
    suspend fun deleteTask(task: Task) = taskDao.deleteTask(task)
    suspend fun toggleTaskComplete(task: Task) {
        val now = System.currentTimeMillis()
        val updated = if (task.isCompleted) {
            task.copy(isCompleted = false, completedAt = null)
        } else {
            task.copy(isCompleted = true, completedAt = now)
        }
        taskDao.updateTask(updated)
    }
}
