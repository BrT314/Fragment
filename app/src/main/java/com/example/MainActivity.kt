package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FragmentsBottomNav
import com.example.ui.screens.NoteEditorSheet
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.TaskEditorSheet
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.FragmentsTheme
import com.example.ui.viewmodel.FragmentsViewModel
import com.example.ui.viewmodel.ScreenTab
import com.example.util.TaskReminderReceiver

class MainActivity : ComponentActivity() {
    private val viewModel: FragmentsViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission response handled */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TaskReminderReceiver.createNotificationChannel(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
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
        val taskId = intent?.getLongExtra("open_task_id", 0L) ?: 0L
        if (taskId > 0L) {
            viewModel.openTaskById(taskId)
        }
    }
}

@Composable
fun FragmentsApp(viewModel: FragmentsViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val noteEditorState by viewModel.noteEditorState.collectAsStateWithLifecycle()
    val taskEditorState by viewModel.taskEditorState.collectAsStateWithLifecycle()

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
                            onNoteClick = { viewModel.openEditNote(it) },
                            onTogglePin = { viewModel.toggleNotePin(it) },
                            onDeleteNote = { viewModel.deleteNote(it) },
                            onReorderNotes = { viewModel.reorderNotes(it) }
                        )
                    }
                    ScreenTab.TASKS -> {
                        TasksScreen(
                            tasks = tasks,
                            onTaskClick = { viewModel.openEditTask(it) },
                            onToggleComplete = { viewModel.toggleTaskComplete(it) },
                            onReorderTasks = { viewModel.reorderTasks(it) }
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
            }
        )

        // Task Editor Sheet
        TaskEditorSheet(
            isOpen = taskEditorState.isOpen,
            taskToEdit = taskEditorState.task,
            onDismiss = { viewModel.closeTaskEditor() },
            onSave = { title, dueTimestamp, alarmEnabled, occurrences, notes ->
                viewModel.saveTask(title, dueTimestamp, alarmEnabled, occurrences, notes)
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
            }
        )
    }
}
