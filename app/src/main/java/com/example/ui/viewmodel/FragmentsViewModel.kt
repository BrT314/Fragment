package com.example.ui.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.BackupPayload
import com.example.data.FragmentsRepository
import com.example.data.Note
import com.example.data.NoteTagCrossRef
import com.example.data.Project
import com.example.data.ProjectRenameResult
import com.example.data.ReminderOccurrence
import com.example.data.Tag
import com.example.data.Task
import com.example.data.TaskAttachment
import com.example.util.DateUtils
import com.example.util.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

enum class ScreenTab {
    NOTES,
    DATA,
    TASKS
}

data class NoteEditorState(
    val isOpen: Boolean = false,
    val note: Note? = null,
    val tagIds: List<Long> = emptyList()
)

data class TaskEditorState(
    val isOpen: Boolean = false,
    val task: Task? = null,
    /** Set when the editor was opened from inside a project view. */
    val projectId: Long? = null
)

class FragmentsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: FragmentsRepository

    val notes: StateFlow<List<Note>>
    val tasks: StateFlow<List<Task>>
    val tags: StateFlow<List<Tag>>
    val noteCrossRefs: StateFlow<List<NoteTagCrossRef>>
    val projects: StateFlow<List<Project>>

    private val _currentTab = MutableStateFlow(ScreenTab.NOTES)
    val currentTab: StateFlow<ScreenTab> = _currentTab.asStateFlow()

    /**
     * Tag folder the notes list is currently showing (null when it shows every
     * note). A note created from inside a folder is filed under that tag.
     */
    private val _activeTagFilter = MutableStateFlow<Long?>(null)

    fun setActiveTagFilter(tagId: Long?) {
        _activeTagFilter.value = tagId
    }

    /**
     * Notes tab view state, hoisted here because the tab's composables are
     * disposed whenever another tab is showing - only the ViewModel (and state
     * owned above the tab transition) survives the switch. These restore the
     * same page when the Notes tab returns: all notes, the folder list, one
     * tag folder (incl. Untagged) or an active global search.
     */
    private val _notesViewMode = MutableStateFlow("all") // "all" | "tags"
    val notesViewMode: StateFlow<String> = _notesViewMode.asStateFlow()

    private val _notesSelectedTagId = MutableStateFlow<Long?>(null) // null = folder list, -1L = untagged, else tag id
    val notesSelectedTagId: StateFlow<Long?> = _notesSelectedTagId.asStateFlow()

    private val _notesSearching = MutableStateFlow(false)
    val notesSearching: StateFlow<Boolean> = _notesSearching.asStateFlow()

    private val _notesSearchQuery = MutableStateFlow("")
    val notesSearchQuery: StateFlow<String> = _notesSearchQuery.asStateFlow()

    fun setNotesViewMode(mode: String) {
        _notesViewMode.value = mode
    }

    fun setNotesSelectedTagId(tagId: Long?) {
        _notesSelectedTagId.value = tagId
    }

    fun setNotesSearching(searching: Boolean) {
        _notesSearching.value = searching
    }

    fun setNotesSearchQuery(query: String) {
        _notesSearchQuery.value = query
    }

    /**
     * Project the Tasks list is currently showing (null for the main list).
     * A task created from inside a project view belongs to that project, and
     * its completed tasks stay inside the project instead of the main list.
     */
    private val _activeProjectId = MutableStateFlow<Long?>(null)
    val activeProjectId: StateFlow<Long?> = _activeProjectId.asStateFlow()

    /**
     * Whether the Tasks tab shows the project browser (the folder list reached
     * by long-pressing the bell). False means the ordinary task list.
     */
    private val _projectsPageOpen = MutableStateFlow(false)
    val projectsPageOpen: StateFlow<Boolean> = _projectsPageOpen.asStateFlow()

    fun openProject(projectId: Long?) {
        _activeProjectId.value = projectId
        _projectsPageOpen.value = false
    }

    /** Opens the project browser from the task list. */
    fun openProjectsPage() {
        _activeProjectId.value = null
        _projectsPageOpen.value = true
    }

    /** Leaves the project browser back to the task list (back gesture or folder icon). */
    fun closeProjectsPage() {
        _activeProjectId.value = null
        _projectsPageOpen.value = false
    }

    /** Back inside a project walks up to the project browser, not the task list. */
    fun backToProjectsPage() {
        _activeProjectId.value = null
        _projectsPageOpen.value = true
    }

    private val _noteEditorState = MutableStateFlow(NoteEditorState())
    val noteEditorState: StateFlow<NoteEditorState> = _noteEditorState.asStateFlow()

    private val _taskEditorState = MutableStateFlow(TaskEditorState())
    val taskEditorState: StateFlow<TaskEditorState> = _taskEditorState.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = FragmentsRepository(db.noteDao(), db.taskDao(), db.tagDao(), db.projectDao())

        notes = repository.allNotes.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        tasks = repository.allTasks.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        tags = repository.allTags.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        noteCrossRefs = repository.allCrossRefs.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        projects = repository.allProjects.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        seedInitialDataIfEmpty()
    }

    private fun seedInitialDataIfEmpty() {
        viewModelScope.launch {
            val existingNotes = repository.allNotes.first()
            val existingTasks = repository.allTasks.first()

            if (existingNotes.isEmpty() && existingTasks.isEmpty()) {
                val now = System.currentTimeMillis()
                // Seed introductory note and tasks reflecting product philosophy
                repository.insertNote(
                    Note(
                        title = "What is Fragments",
                        content = "A quiet personal space for small fragments of thoughts, everyday ideas, and simple unfinished things.",
                        updatedAt = now,
                        isPinned = true,
                        orderIndex = 0
                    )
                )
                repository.insertNote(
                    Note(
                        title = "Quiet Workspace",
                        content = "A digital notebook that lets you capture thoughts quickly without productivity noise.",
                        updatedAt = now - 3600000L,
                        isPinned = false,
                        orderIndex = 1
                    )
                )

                repository.insertTask(
                    Task(
                        title = "Capture first quick thought",
                        isCompleted = false,
                        dueDate = "Today",
                        createdAt = now - 1800000L,
                        orderIndex = 0
                    )
                )
                repository.insertTask(
                    Task(
                        title = "Organize weekend reading",
                        isCompleted = false,
                        dueDate = null,
                        createdAt = now - 3600000L,
                        orderIndex = 1
                    )
                )
                repository.insertTask(
                    Task(
                        title = "Create personal workspace",
                        isCompleted = true,
                        dueDate = "Yesterday",
                        createdAt = now - 86400000L,
                        completedAt = now - 7200000L,
                        orderIndex = 2
                    )
                )
            }
        }
    }

    fun setTab(tab: ScreenTab) {
        _currentTab.value = tab
    }

    fun onFabClicked() {
        when (_currentTab.value) {
            ScreenTab.NOTES -> openCreateNote()
            ScreenTab.DATA -> Unit
            ScreenTab.TASKS -> openCreateTask(_activeProjectId.value)
        }
    }

    /**
     * Applies a backup file imported from the Data tab and re-arms the restored
     * reminders, because their alarms may have been cleared before the wipe.
     */
    fun restoreBackup(payload: BackupPayload, onFinished: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val restored = runCatching { repository.restoreBackup(payload) }.isSuccess
            if (restored) {
                runCatching { ReminderScheduler.rescheduleAllReminders(getApplication<Application>()) }
            }
            onFinished(restored)
        }
    }

    // Notes Actions
    fun openCreateNote(initialTagIds: List<Long>? = null) {
        // Created from inside a tag folder? Start with that tag already attached,
        // so the note lands in the folder the user was looking at.
        val tagIds = initialTagIds
            ?: _activeTagFilter.value?.let { listOf(it) }
            ?: emptyList()
        _noteEditorState.value = NoteEditorState(
            isOpen = true,
            note = null,
            tagIds = tagIds
        )
    }

    fun openEditNote(note: Note) {
        viewModelScope.launch {
            val noteTags = repository.getTagsForNoteList(note.id)
            _noteEditorState.value = NoteEditorState(
                isOpen = true,
                note = note,
                tagIds = noteTags.map { it.id }
            )
        }
    }

    fun closeNoteEditor() {
        _noteEditorState.value = NoteEditorState(isOpen = false, note = null, tagIds = emptyList())
    }

    fun createTagSync(name: String): Tag {
        return runBlocking {
            repository.getOrCreateTag(name)
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            if (_noteEditorState.value.tagIds.contains(tagId)) {
                _noteEditorState.value = _noteEditorState.value.copy(
                    tagIds = _noteEditorState.value.tagIds - tagId
                )
            }
        }
    }

    /**
     * Renames a tag in place; notes reference it by id, so every chip and folder
     * label refreshes from the tags flow without touching the notes themselves.
     */
    fun renameTag(tagId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameTag(tagId, newName)
        }
    }

    fun saveNote(
        title: String,
        content: String,
        isPinned: Boolean,
        tagIds: List<Long> = emptyList()
    ) {
        viewModelScope.launch {
            val currentNote = _noteEditorState.value.note
            val trimmedTitle = title.trim()
            val trimmedContent = content.trim()

            if (trimmedTitle.isEmpty() && trimmedContent.isEmpty()) {
                closeNoteEditor()
                return@launch
            }

            val finalTitle = trimmedTitle

            if (currentNote == null) {
                val allNotes = repository.getAllNotesList()
                val pinned = allNotes.filter { it.isPinned }
                val unpinned = allNotes.filter { !it.isPinned }

                val noteId = repository.insertNoteWithTags(
                    Note(
                        title = finalTitle,
                        content = trimmedContent,
                        updatedAt = System.currentTimeMillis(),
                        isPinned = isPinned,
                        orderIndex = 0
                    ),
                    tagIds
                )

                val updatedOthers = if (isPinned) {
                    pinned.mapIndexed { index, n -> n.copy(orderIndex = index + 1) }
                } else {
                    unpinned.mapIndexed { index, n -> n.copy(orderIndex = index + 1) }
                }
                if (updatedOthers.isNotEmpty()) {
                    repository.updateNotes(updatedOthers)
                }
            } else {
                if (currentNote.isPinned != isPinned) {
                    val allNotes = repository.getAllNotesList().filter { it.id != currentNote.id }
                    val currentPinned = allNotes.filter { it.isPinned }
                    val currentUnpinned = allNotes.filter { !it.isPinned }

                    val updatedCurrent = currentNote.copy(
                        title = finalTitle,
                        content = trimmedContent,
                        updatedAt = System.currentTimeMillis(),
                        isPinned = isPinned,
                        orderIndex = 0
                    )

                    val (newPinned, newUnpinned) = if (isPinned) {
                        (listOf(updatedCurrent) + currentPinned) to currentUnpinned
                    } else {
                        currentPinned to (listOf(updatedCurrent) + currentUnpinned)
                    }

                    val allToUpdate = newPinned.mapIndexed { idx, n -> n.copy(orderIndex = idx) } +
                            newUnpinned.mapIndexed { idx, n -> n.copy(orderIndex = idx) }
                    repository.updateNotes(allToUpdate)
                    repository.setNoteTags(currentNote.id, tagIds)
                } else {
                    repository.updateNoteWithTags(
                        currentNote.copy(
                            title = finalTitle,
                            content = trimmedContent,
                            updatedAt = System.currentTimeMillis(),
                            isPinned = isPinned
                        ),
                        tagIds
                    )
                }
            }
            closeNoteEditor()
        }
    }

    fun autoSaveNote(
        title: String,
        content: String,
        isPinned: Boolean,
        tagIds: List<Long> = emptyList()
    ) {
        viewModelScope.launch {
            val trimmedTitle = title.trim()
            val trimmedContent = content.trim()

            if (trimmedTitle.isEmpty() && trimmedContent.isEmpty()) {
                return@launch
            }

            val finalTitle = trimmedTitle
            val currentNote = _noteEditorState.value.note
            val now = System.currentTimeMillis()

            if (currentNote == null) {
                val allNotes = repository.getAllNotesList()
                val pinned = allNotes.filter { it.isPinned }
                val unpinned = allNotes.filter { !it.isPinned }

                val noteId = repository.insertNoteWithTags(
                    Note(
                        title = finalTitle,
                        content = trimmedContent,
                        updatedAt = now,
                        isPinned = isPinned,
                        orderIndex = 0
                    ),
                    tagIds
                )

                val updatedOthers = if (isPinned) {
                    pinned.mapIndexed { index, n -> n.copy(orderIndex = index + 1) }
                } else {
                    unpinned.mapIndexed { index, n -> n.copy(orderIndex = index + 1) }
                }
                if (updatedOthers.isNotEmpty()) {
                    repository.updateNotes(updatedOthers)
                }

                val savedNote = Note(
                    id = noteId,
                    title = finalTitle,
                    content = trimmedContent,
                    updatedAt = now,
                    isPinned = isPinned,
                    orderIndex = 0
                )
                _noteEditorState.value = _noteEditorState.value.copy(
                    note = savedNote,
                    tagIds = tagIds
                )
            } else {
                val currentTags = repository.getTagsForNoteList(currentNote.id).map { it.id }
                val tagsUnchanged = currentTags.sorted() == tagIds.sorted()
                if (currentNote.title == finalTitle &&
                    currentNote.content == trimmedContent &&
                    currentNote.isPinned == isPinned &&
                    tagsUnchanged
                ) {
                    return@launch
                }

                if (currentNote.isPinned != isPinned) {
                    val allNotes = repository.getAllNotesList().filter { it.id != currentNote.id }
                    val currentPinned = allNotes.filter { it.isPinned }
                    val currentUnpinned = allNotes.filter { !it.isPinned }

                    val updatedCurrent = currentNote.copy(
                        title = finalTitle,
                        content = trimmedContent,
                        updatedAt = now,
                        isPinned = isPinned,
                        orderIndex = 0
                    )

                    val (newPinned, newUnpinned) = if (isPinned) {
                        (listOf(updatedCurrent) + currentPinned) to currentUnpinned
                    } else {
                        currentPinned to (listOf(updatedCurrent) + currentUnpinned)
                    }

                    val allToUpdate = newPinned.mapIndexed { idx, n -> n.copy(orderIndex = idx) } +
                            newUnpinned.mapIndexed { idx, n -> n.copy(orderIndex = idx) }
                    repository.updateNotes(allToUpdate)
                    repository.setNoteTags(currentNote.id, tagIds)
                    _noteEditorState.value = _noteEditorState.value.copy(
                        note = updatedCurrent,
                        tagIds = tagIds
                    )
                } else {
                    val updatedCurrent = currentNote.copy(
                        title = finalTitle,
                        content = trimmedContent,
                        updatedAt = now,
                        isPinned = isPinned
                    )
                    repository.updateNoteWithTags(updatedCurrent, tagIds)
                    _noteEditorState.value = _noteEditorState.value.copy(
                        note = updatedCurrent,
                        tagIds = tagIds
                    )
                }
            }
        }
    }

    // Backwards-compatibility overload
    fun saveNote(title: String, content: String, isPinned: Boolean) {
        saveNote(title, content, isPinned, _noteEditorState.value.tagIds)
    }

    fun reorderNotes(orderedNotes: List<Note>) {
        viewModelScope.launch {
            repository.updateNotesOrder(orderedNotes)
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            repository.deleteNote(note)
            if (_noteEditorState.value.note?.id == note.id) {
                closeNoteEditor()
            }
        }
    }

    fun toggleNotePin(note: Note) {
        viewModelScope.launch {
            repository.toggleNotePin(note)
        }
    }

    // Tasks Actions
    fun openCreateTask(projectId: Long? = _activeProjectId.value) {
        _taskEditorState.value = TaskEditorState(isOpen = true, task = null, projectId = projectId)
    }

    fun openEditTask(task: Task) {
        _taskEditorState.value = TaskEditorState(isOpen = true, task = task)
    }

    fun openTaskById(taskId: Long) {
        viewModelScope.launch {
            val task = repository.allTasks.first().find { it.id == taskId }
            if (task != null) {
                _currentTab.value = ScreenTab.TASKS
                _taskEditorState.value = TaskEditorState(isOpen = true, task = task)
            }
        }
    }

    fun closeTaskEditor() {
        _taskEditorState.value = TaskEditorState(isOpen = false, task = null, projectId = null)
    }

    fun saveTask(
        title: String,
        dueTimestamp: Long? = null,
        reminderEnabled: Boolean = true,
        occurrences: List<ReminderOccurrence> = emptyList(),
        notes: String? = null,
        attachments: List<TaskAttachment> = emptyList(),
        projectId: Long? = null
    ) {
        viewModelScope.launch {
            val currentTask = _taskEditorState.value.task
            val trimmedTitle = title.trim()

            if (trimmedTitle.isEmpty()) {
                closeTaskEditor()
                return@launch
            }

            val cleanedNotes = notes?.trim()?.ifEmpty { null }
            val context = getApplication<Application>().applicationContext
            val formattedDue = dueTimestamp?.let { DateUtils.formatDetailedDateTime(it) }
            val sortedOccurrences = occurrences.sortedBy { it.timestamp }

            if (currentTask == null) {
                val targetProjectId = projectId
                val currentTasks = repository.allTasks.first()
                // Only shift siblings inside the same bucket (main list or the
                // same project), so project tasks keep their own order.
                val pending = currentTasks.filter { !it.isCompleted && it.projectId == targetProjectId }
                val newTask = Task(
                    title = trimmedTitle,
                    dueDate = formattedDue,
                    dueTimestamp = dueTimestamp,
                    reminderEnabled = reminderEnabled,
                    reminderTimestamp = dueTimestamp,
                    occurrences = sortedOccurrences,
                    notes = cleanedNotes,
                    isCompleted = false,
                    createdAt = System.currentTimeMillis(),
                    orderIndex = 0,
                    attachments = attachments,
                    projectId = targetProjectId
                )
                val newId = repository.insertTask(newTask)
                val taskWithId = newTask.copy(id = newId)

                if (reminderEnabled) {
                    ReminderScheduler.scheduleReminders(context, taskWithId)
                }

                val updatedOthers = pending.mapIndexed { index, t ->
                    t.copy(orderIndex = index + 1)
                }
                if (updatedOthers.isNotEmpty()) {
                    repository.updateTasks(updatedOthers)
                }
            } else {
                val updatedTask = currentTask.copy(
                    title = trimmedTitle,
                    dueDate = formattedDue,
                    dueTimestamp = dueTimestamp,
                    reminderEnabled = reminderEnabled,
                    reminderTimestamp = dueTimestamp,
                    occurrences = sortedOccurrences,
                    notes = cleanedNotes,
                    attachments = attachments,
                    projectId = projectId
                )
                repository.updateTask(updatedTask)

                if (reminderEnabled && !updatedTask.isCompleted) {
                    ReminderScheduler.scheduleReminders(context, updatedTask)
                } else {
                    ReminderScheduler.cancelReminders(
                        context,
                        updatedTask.id,
                        currentTask.occurrences.map { it.id }
                    )
                }
            }
            if (reminderEnabled && !ReminderScheduler.canScheduleExactAlarms(context)) {
                // Never let a reminder be armed inexactly without saying so: on several
                // ROMs an inexact alarm of a background-restricted app never fires.
                Toast.makeText(
                    context,
                    "Exact alarms are blocked - this reminder may not fire. Allow \"Alarms & reminders\" for Fragment.",
                    Toast.LENGTH_LONG
                ).show()
            }
            closeTaskEditor()
        }
    }

    // Backwards-compatibility overload
    fun saveTask(
        title: String,
        dueTimestamp: Long?,
        reminderEnabled: Boolean,
        reminderTimestamp: Long?,
        notes: String?
    ) {
        saveTask(
            title = title,
            dueTimestamp = dueTimestamp,
            reminderEnabled = reminderEnabled,
            occurrences = emptyList(),
            notes = notes,
            attachments = emptyList()
        )
    }

    fun saveTask(title: String, dueDate: String?) {
        saveTask(
            title = title,
            dueTimestamp = null,
            reminderEnabled = false,
            occurrences = emptyList(),
            notes = null,
            attachments = emptyList()
        )
    }

    fun reorderTasks(orderedTasks: List<Task>) {
        viewModelScope.launch {
            repository.updateTasksOrder(orderedTasks)
        }
    }

    fun reorderTags(orderedTags: List<Tag>) {
        viewModelScope.launch {
            repository.updateTagsOrder(orderedTags)
        }
    }

    fun reorderProjects(orderedProjects: List<Project>) {
        viewModelScope.launch {
            repository.updateProjectsOrder(orderedProjects)
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminders(
                getApplication<Application>().applicationContext,
                task.id,
                task.occurrences.map { it.id }
            )
            repository.deleteTask(task)
            if (_taskEditorState.value.task?.id == task.id) {
                closeTaskEditor()
            }
        }
    }

    fun toggleTaskComplete(task: Task) {
        viewModelScope.launch {
            val context = getApplication<Application>().applicationContext
            if (!task.isCompleted) {
                ReminderScheduler.cancelReminders(context, task.id, task.occurrences.map { it.id })
            } else if (task.reminderEnabled) {
                ReminderScheduler.scheduleReminders(context, task.copy(isCompleted = false))
            }
            repository.toggleTaskComplete(task)
        }
    }

    // Projects Actions
    fun createProject(name: String) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@launch
            repository.getOrCreateProject(trimmed)
        }
    }

    fun renameProject(projectId: Long, newName: String) {
        viewModelScope.launch {
            val result = repository.renameProject(projectId, newName)
            if (result == ProjectRenameResult.Duplicate) {
                Toast.makeText(
                    getApplication<Application>().applicationContext,
                    "A project with this name already exists",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /**
     * Deletes a project. With [deleteTasks] its tasks go with it; otherwise
     * they are detached back to the main Tasks list. Leaving the project view
     * if the deleted one was open, so the UI never shows a dangling project:
     * the user lands on the project browser, one level up.
     */
    fun deleteProject(project: Project, deleteTasks: Boolean) {
        viewModelScope.launch {
            repository.deleteProject(project, deleteTasks)
            if (_activeProjectId.value == project.id) {
                _activeProjectId.value = null
                _projectsPageOpen.value = true
            }
        }
    }

    /** Marks a whole project complete (or reopens it); tasks stay untouched. */
    fun toggleProjectComplete(project: Project) {
        viewModelScope.launch {
            repository.setProjectCompleted(project, !project.isCompleted)
        }
    }
}
