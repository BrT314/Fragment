package com.example.data

import kotlinx.coroutines.flow.Flow

class FragmentsRepository(
    private val noteDao: NoteDao,
    private val taskDao: TaskDao,
    private val tagDao: TagDao
) {
    val allNotes: Flow<List<Note>> = noteDao.getAllNotes()
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    val allTags: Flow<List<Tag>> = tagDao.getAllTags()
    val allCrossRefs: Flow<List<NoteTagCrossRef>> = tagDao.getAllCrossRefs()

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

    // Tag Operations
    suspend fun getAllTagsList(): List<Tag> = tagDao.getAllTagsList()

    suspend fun getTagsForNoteList(noteId: Long): List<Tag> = tagDao.getTagsForNoteList(noteId)

    suspend fun getOrCreateTag(name: String): Tag {
        val trimmed = name.trim()
        val existing = tagDao.getTagByNameIgnoreCase(trimmed)
        if (existing != null) {
            return existing
        }
        // New folders go to the bottom of the list instead of jumping to the top.
        val nextOrder = (tagDao.getAllTagsList().maxOfOrNull { it.orderIndex } ?: -1) + 1
        val newTag = Tag(name = trimmed, createdAt = System.currentTimeMillis(), orderIndex = nextOrder)
        val generatedId = tagDao.insertTag(newTag)
        return if (generatedId > 0) {
            newTag.copy(id = generatedId)
        } else {
            // Already exists due to race or unique constraint
            tagDao.getTagByNameIgnoreCase(trimmed) ?: newTag
        }
    }

    /** Persists the order of the tag folders after a drag in the notes list. */
    suspend fun updateTagsOrder(orderedTags: List<Tag>) {
        tagDao.updateTags(orderedTags.mapIndexed { index, tag -> tag.copy(orderIndex = index) })
    }

    /**
     * Renames a tag in place. Notes reference tags by id through the cross-ref
     * table, so the new name shows up on every card chip, in every note and in
     * the tag folders as soon as the tags flow emits - no note rewrite needed.
     *
     * Blank or identical names are ignored, and an existing name (ignoring case)
     * is rejected so one note can never carry the same tag twice.
     */
    suspend fun renameTag(tagId: Long, newName: String): TagRenameResult {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return TagRenameResult.Unchanged
        val allTags = tagDao.getAllTagsList()
        val current = allTags.firstOrNull { it.id == tagId } ?: return TagRenameResult.Missing
        if (current.name == trimmed) return TagRenameResult.Unchanged
        if (allTags.any { it.id != tagId && it.name.equals(trimmed, ignoreCase = true) }) {
            return TagRenameResult.Duplicate
        }
        tagDao.updateTags(listOf(current.copy(name = trimmed)))
        return TagRenameResult.Renamed
    }

    suspend fun setNoteTags(noteId: Long, tagIds: List<Long>) {
        tagDao.deleteCrossRefsForNote(noteId)
        val refs = tagIds.distinct().map { NoteTagCrossRef(noteId = noteId, tagId = it) }
        if (refs.isNotEmpty()) {
            tagDao.insertCrossRefs(refs)
        }
    }

    suspend fun deleteTag(tagId: Long) {
        // Detach the tag from every note first. Passing the tag id to the
        // note-scoped query used to delete unrelated note links instead.
        tagDao.deleteCrossRefsForTag(tagId)
        tagDao.deleteTagById(tagId)
    }

    suspend fun insertNoteWithTags(note: Note, tagIds: List<Long>): Long {
        val noteId = noteDao.insertNote(note)
        setNoteTags(noteId, tagIds)
        return noteId
    }

    suspend fun updateNoteWithTags(note: Note, tagIds: List<Long>) {
        noteDao.updateNote(note)
        setNoteTags(note.id, tagIds)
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

    /**
     * Applies a parsed backup file.
     *
     * Archives replace the notebook and, when the file carries task data, the
     * task list as well. A lone document (a single .md or .txt) is appended as
     * one note instead, so choosing a single file never wipes the notebook.
     */
    suspend fun restoreBackup(payload: BackupPayload) {
        if (!payload.replaceAll) {
            val single = payload.notes.firstOrNull() ?: return
            val noteId = noteDao.insertNote(single.note.copy(id = 0))
            if (noteId > 0L) {
                val ids = single.tagNames.map { getOrCreateTag(it).id }.filter { it > 0L }
                setNoteTags(noteId, ids)
            }
            return
        }

        tagDao.deleteAllCrossRefs()
        noteDao.deleteAllNotes()
        tagDao.deleteAllTags()
        if (payload.tasks != null) {
            taskDao.deleteAllTasks()
        }

        // Tags keep their original ids so note/tag links stay intact.
        val tagIdsByName = mutableMapOf<String, Long>()
        payload.tags.forEach { tag ->
            val inserted = tagDao.insertTag(tag)
            val id = if (inserted > 0L) inserted else tagDao.getTagByNameIgnoreCase(tag.name)?.id ?: 0L
            if (id > 0L) tagIdsByName[tag.name.lowercase()] = id
        }

        payload.notes.forEach { restored ->
            val noteId = noteDao.insertNote(restored.note)
            if (noteId <= 0L) return@forEach

            val ids = restored.tagNames.mapNotNull { name ->
                val key = name.lowercase()
                val known = tagIdsByName[key]
                if (known != null) {
                    known
                } else {
                    val created = getOrCreateTag(name)
                    if (created.id > 0L) tagIdsByName[key] = created.id
                    created.id
                }
            }.filter { it > 0L }

            setNoteTags(noteId, ids)
        }

        payload.tasks?.forEach { task -> taskDao.insertTask(task) }
    }
}

/** Outcome of [FragmentsRepository.renameTag]. */
enum class TagRenameResult { Renamed, Unchanged, Duplicate, Missing }
