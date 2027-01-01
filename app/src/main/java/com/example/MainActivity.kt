package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.Task
import com.example.data.TaskAttachment
import com.example.ui.components.FragmentsBottomNav
import com.example.ui.screens.DataScreen
import com.example.ui.screens.NoteEditorSheet
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.TaskEditorSheet
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.FragmentsTheme
import com.example.ui.viewmodel.FragmentsViewModel
import com.example.ui.viewmodel.ScreenTab
import com.example.util.ReminderDiagnostics
import com.example.util.ReminderScheduler
import com.example.util.TaskReminderReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: FragmentsViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission response handled */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // adjustResize is what makes Modifier.imePadding() receive a real keyboard
        // inset. With enableEdgeToEdge() the window is never resized by the system,
        // so without this the layout keeps extending under the keyboard and the note
        // editor has nothing to scroll the caret into view against.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        TaskReminderReceiver.createNotificationChannel(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Self-healing: re-arm every pending reminder (and the periodic watchdog) on launch. This
        // recovers alarms dropped by a reboot, an app update, a clock/timezone change, a restored
        // backup, or an OEM battery manager - the user should never have to re-open each task.
        lifecycleScope.launch(Dispatchers.IO) {
            ReminderScheduler.rescheduleAllReminders(applicationContext)
        }

        handleNotificationIntent(intent)

        enableEdgeToEdge()
        setContent {
            FragmentsTheme {
                FragmentsApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val target = intent ?: return
        val taskId = target.getLongExtra(EXTRA_OPEN_TASK_ID, 0L)
        if (taskId > 0L) {
            viewModel.openTaskById(taskId)
            // Clear it so a configuration change does not reopen the editor.
            target.removeExtra(EXTRA_OPEN_TASK_ID)
        }
    }

    companion object {
        const val EXTRA_OPEN_TASK_ID = "open_task_id"
    }
}

@Composable
fun FragmentsApp(viewModel: FragmentsViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
    val projectsPageOpen by viewModel.projectsPageOpen.collectAsStateWithLifecycle()
    val crossRefs by viewModel.noteCrossRefs.collectAsStateWithLifecycle()
    val noteEditorState by viewModel.noteEditorState.collectAsStateWithLifecycle()
    val taskEditorState by viewModel.taskEditorState.collectAsStateWithLifecycle()

    // Notes view state lives in the ViewModel (and the list state here, above
    // the tab transition) so switching tabs and coming back keeps the same
    // page, search and scroll instead of resetting to the note stream.
    val notesViewMode by viewModel.notesViewMode.collectAsStateWithLifecycle()
    val notesSelectedTagId by viewModel.notesSelectedTagId.collectAsStateWithLifecycle()
    val notesSearching by viewModel.notesSearching.collectAsStateWithLifecycle()
    val notesSearchQuery by viewModel.notesSearchQuery.collectAsStateWithLifecycle()
    val notesListState = rememberLazyListState()

    val noteTagsMap = remember(tags, crossRefs) {
        val tagMap = tags.associateBy { it.id }
        crossRefs.groupBy({ it.noteId }, { it.tagId })
            .mapValues { (_, tagIds) -> tagIds.mapNotNull { tagMap[it] } }
    }

    val context = LocalContext.current

    // Reminder diagnostics are re-read every time the screen comes back to the foreground, so a
    // setting changed in the system UI is reflected immediately.
    var reminderHealth by remember(context) { mutableStateOf(ReminderDiagnostics.snapshot(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reminderHealth = ReminderDiagnostics.snapshot(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val nextReminderAt = remember(tasks) { nextReminderTimestamp(tasks) }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
                FragmentsBottomNav(
                    currentTab = currentTab,
                    onTabSelected = { viewModel.setTab(it) },
                    onTabLongPress = { tab ->
                        when (tab) {
                            ScreenTab.NOTES -> {
                                viewModel.setTab(ScreenTab.NOTES)
                                viewModel.openCreateNote()
                            }
                            ScreenTab.DATA -> {
                                viewModel.setTab(ScreenTab.DATA)
                            }
                            ScreenTab.TASKS -> {
                                viewModel.setTab(ScreenTab.TASKS)
                                viewModel.openCreateTask()
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "tab_transition",
                modifier = Modifier.padding(innerPadding)
            ) { tab ->
                when (tab) {
                    ScreenTab.NOTES -> {
                        NotesScreen(
                            notes = notes,
                            tags = tags,
                            noteTagsMap = noteTagsMap,
                            noteEditorOpen = noteEditorState.isOpen,
                            onNoteClick = { viewModel.openEditNote(it) },
                            onTogglePin = { viewModel.toggleNotePin(it) },
                            onDeleteNote = { viewModel.deleteNote(it) },
                            onReorderNotes = { viewModel.reorderNotes(it) },
                            onReorderTags = { viewModel.reorderTags(it) },
                            onRenameTag = { tagId, name -> viewModel.renameTag(tagId, name) },
                            onActiveTagChange = { viewModel.setActiveTagFilter(it) },
                            viewMode = notesViewMode,
                            onViewModeChange = { viewModel.setNotesViewMode(it) },
                            selectedTagId = notesSelectedTagId,
                            onSelectedTagIdChange = { viewModel.setNotesSelectedTagId(it) },
                            isGlobalSearching = notesSearching,
                            onGlobalSearchingChange = { viewModel.setNotesSearching(it) },
                            globalSearchQuery = notesSearchQuery,
                            onGlobalSearchQueryChange = { viewModel.setNotesSearchQuery(it) },
                            listState = notesListState,
                            onAddNote = { tagIds -> viewModel.openCreateNote(tagIds) }
                        )
                    }
                    ScreenTab.DATA -> {
                        DataScreen(
                            notes = notes,
                            tags = tags,
                            tasks = tasks,
                            projects = projects,
                            noteTagsMap = noteTagsMap,
                            onRestoreBackup = { payload, onFinished ->
                                viewModel.restoreBackup(payload, onFinished)
                            }
                        )
                    }
                    ScreenTab.TASKS -> {
                        TasksScreen(
                            tasks = tasks,
                            onTaskClick = { viewModel.openEditTask(it) },
                            onToggleComplete = { viewModel.toggleTaskComplete(it) },
                            onReorderTasks = { viewModel.reorderTasks(it) },
                            projects = projects,
                            activeProjectId = activeProjectId,
                            projectsPageOpen = projectsPageOpen,
                            taskEditorOpen = taskEditorState.isOpen,
                            onOpenProject = { viewModel.openProject(it) },
                            onOpenProjectsPage = { viewModel.openProjectsPage() },
                            onCloseProjectsPage = { viewModel.closeProjectsPage() },
                            onBackToProjectsPage = { viewModel.backToProjectsPage() },
                            onCreateProject = { viewModel.createProject(it) },
                            onRenameProject = { projectId, name -> viewModel.renameProject(projectId, name) },
                            onDeleteProject = { project, deleteTasks -> viewModel.deleteProject(project, deleteTasks) },
                            onToggleProjectComplete = { viewModel.toggleProjectComplete(it) },
                            onReorderProjects = { viewModel.reorderProjects(it) },
                            reminderHealth = reminderHealth,
                            nextReminderAt = nextReminderAt
                        )
                    }
                }
            }
        }

        // Full-screen Note Editor
        NoteEditorSheet(
            isOpen = noteEditorState.isOpen,
            noteToEdit = noteEditorState.note,
            onDismiss = { viewModel.closeNoteEditor() },
            onSave = { title, content, isPinned ->
                viewModel.saveNote(title, content, isPinned)
            },
            onDelete = { note ->
                viewModel.deleteNote(note)
            },
            availableTags = tags,
            initialSelectedTagIds = noteEditorState.tagIds,
            onSaveWithTags = { title, content, isPinned, tagIds ->
                viewModel.saveNote(title, content, isPinned, tagIds)
            },
            onCreateTag = { name ->
                viewModel.createTagSync(name)
            },
            onDeleteTag = { tagId ->
                viewModel.deleteTag(tagId)
            },
            onAutoSave = { title, content, isPinned, tagIds ->
                viewModel.autoSaveNote(title, content, isPinned, tagIds)
            }
        )

        // Task Editor Sheet
        TaskEditorSheet(
            isOpen = taskEditorState.isOpen,
            taskToEdit = taskEditorState.task,
            onDismiss = { viewModel.closeTaskEditor() },
            onSave = { title, dueTimestamp, alarmEnabled, occurrences, notes, attachments, projectId ->
                viewModel.saveTask(title, dueTimestamp, alarmEnabled, occurrences, notes, attachments, projectId)
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
            },
            projects = projects,
            initialProjectId = taskEditorState.projectId
        )
    }
}

/**
 * Earliest future reminder among the pending tasks, mirroring exactly what
 * [ReminderScheduler.scheduleReminders] arms. Used by the reliability card.
 */
private fun nextReminderTimestamp(tasks: List<Task>, now: Long = System.currentTimeMillis()): Long? {
    var earliest: Long? = null
    for (task in tasks) {
        if (!task.reminderEnabled || task.isCompleted) continue
        val candidates = mutableListOf<Long>()
        task.dueTimestamp?.let { candidates.add(it) }
        task.occurrences.forEach { candidates.add(it.timestamp) }
        for (candidate in candidates) {
            if (candidate <= now) continue
            val current = earliest
            if (current == null || candidate < current) {
                earliest = candidate
            }
        }
    }
    return earliest
}
