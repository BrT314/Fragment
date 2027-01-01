package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Attachment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.Task
import com.example.ui.components.ProjectManageSheet
import com.example.ui.components.ReminderHealthBanner
import com.example.ui.components.ReminderHealthDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberAccentDark
import com.example.ui.theme.AmberAccentLight
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.CompletedBg
import com.example.ui.theme.CompletedMuted
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground
import com.example.util.ReminderHealth
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Which Tasks page is showing: the task list, the project browser, or one project. */
private sealed interface TasksView {
    data object Main : TasksView
    data object Projects : TasksView
    data class Project(val id: Long) : TasksView
}

private fun TasksView.depth(): Int = when (this) {
    TasksView.Main -> 0
    TasksView.Projects -> 1
    is TasksView.Project -> 2
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TasksScreen(
    tasks: List<Task>,
    onTaskClick: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onReorderTasks: (List<Task>) -> Unit = {},
    projects: List<Project> = emptyList(),
    activeProjectId: Long? = null,
    projectsPageOpen: Boolean = false,
    taskEditorOpen: Boolean = false,
    onOpenProject: (Long?) -> Unit = {},
    onOpenProjectsPage: () -> Unit = {},
    onCloseProjectsPage: () -> Unit = {},
    onBackToProjectsPage: () -> Unit = {},
    onCreateProject: (String) -> Unit = {},
    onRenameProject: (Long, String) -> Unit = { _, _ -> },
    onDeleteProject: (Project, Boolean) -> Unit = { _, _ -> },
    onToggleProjectComplete: (Project) -> Unit = {},
    onReorderProjects: (List<Project>) -> Unit = {},
    reminderHealth: ReminderHealth? = null,
    nextReminderAt: Long? = null,
    modifier: Modifier = Modifier
) {
    val activeProject = remember(projects, activeProjectId) {
        projects.firstOrNull { it.id == activeProjectId }
    }
    val tasksView = when {
        activeProject != null -> TasksView.Project(activeProject.id)
        projectsPageOpen -> TasksView.Projects
        else -> TasksView.Main
    }

    // Back inside a project returns to the project browser, not out of the app;
    // back on the browser returns to the task list. Dialogs and sheets above
    // this screen keep their own back handling.
    BackHandler(enabled = tasksView != TasksView.Main && !taskEditorOpen) {
        if (tasksView is TasksView.Project) onBackToProjectsPage() else onCloseProjectsPage()
    }

    var showProjectSheet by remember { mutableStateOf(false) }
    var showReminderHealthDialog by remember { mutableStateOf(false) }
    var showRenameProjectDialog by remember { mutableStateOf(false) }
    var renameProjectText by remember { mutableStateOf("") }
    var showDeleteProjectStep1 by remember { mutableStateOf(false) }
    var showDeleteProjectStep2 by remember { mutableStateOf(false) }
    var showCompleteProjectDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
    ) {
        AnimatedContent(
            targetState = tasksView,
            transitionSpec = {
                val forward = targetState.depth() > initialState.depth()
                val enter = if (forward) {
                    slideInHorizontally(animationSpec = tween(220)) { it / 4 } + fadeIn(animationSpec = tween(220))
                } else {
                    slideInHorizontally(animationSpec = tween(220)) { -it / 4 } + fadeIn(animationSpec = tween(220))
                }
                val exit = if (forward) {
                    slideOutHorizontally(animationSpec = tween(160)) { -it / 4 } + fadeOut(animationSpec = tween(160))
                } else {
                    slideOutHorizontally(animationSpec = tween(160)) { it / 4 } + fadeOut(animationSpec = tween(160))
                }
                (enter togetherWith exit).using(SizeTransform(clip = false))
            },
            label = "tasks_view_transition",
            modifier = Modifier.fillMaxSize()
        ) { target ->
            if (target is TasksView.Projects) {
                ProjectsPage(
                    projects = projects,
                    tasks = tasks,
                    onBackToTasks = onCloseProjectsPage,
                    onOpenProject = { projectId -> onOpenProject(projectId) },
                    onReorderProjects = onReorderProjects,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Keep the last known project for the outgoing view so deleting the
                // open project still animates it out instead of flashing the main list.
                val projectHolder = remember { Array<Project?>(1) { null } }
                val liveProject = (target as? TasksView.Project)?.let { projectView ->
                    projects.firstOrNull { it.id == projectView.id }
                }
                if (liveProject != null) {
                    projectHolder[0] = liveProject
                }
                val project = if (target is TasksView.Project) projectHolder[0] else null

                // Tasks of the current scope: the active project's tasks, or (on the
                // main list) every task that belongs to no project. Project tasks never
                // leak into the main pending/completed sections.
                val scopeTasks = remember(tasks, project?.id) {
                    if (project != null) {
                        tasks.filter { it.projectId == project.id }
                    } else {
                        tasks.filter { it.projectId == null }
                    }
                }
                val scopePending = remember(scopeTasks) { scopeTasks.filter { !it.isCompleted } }
                val scopeCompleted = remember(scopeTasks) { scopeTasks.filter { it.isCompleted } }
                val projectPendingCount = remember(tasks) { tasks.count { !it.isCompleted && it.projectId != null } }

                var localPendingTasks by remember { mutableStateOf(scopePending) }
                var isCompletedSectionExpanded by remember { mutableStateOf(true) }
                var showProjectMenu by remember { mutableStateOf(false) }
                val haptic = LocalHapticFeedback.current

                val lazyListState = rememberLazyListState()

                val reorderableLazyListState = rememberReorderableLazyListState(lazyListState) { from, to ->
                    val fromIndex = localPendingTasks.indexOfFirst { it.id == from.key }
                    val toIndex = if (to.key == "tasks_header") 0 else localPendingTasks.indexOfFirst { it.id == to.key }
                    if (fromIndex != -1 && toIndex != -1 && fromIndex != toIndex) {
                        localPendingTasks = localPendingTasks.toMutableList().apply {
                            add(toIndex, removeAt(fromIndex))
                        }
                    }
                }

                LaunchedEffect(scopePending) {
                    if (!reorderableLazyListState.isAnyItemDragging) {
                        localPendingTasks = scopePending
                    }
                }

                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(top = 28.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    item(key = "tasks_header") {
                        Column(modifier = Modifier.padding(bottom = 12.dp)) {
                            if (project == null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Tasks",
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CharcoalPrimary,
                                        letterSpacing = (-0.6).sp,
                                        modifier = Modifier
                                            .combinedClickable(
                                                onClick = {},
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    showProjectSheet = true
                                                }
                                            )
                                            .testTag("tasks_page_title")
                                    )

                                    // Tap: reminder health. Long-press: the project browser,
                                    // where this same corner shows the project icon instead.
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .combinedClickable(
                                                onClick = { showReminderHealthDialog = true },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onOpenProjectsPage()
                                                }
                                            )
                                            .testTag("tasks_reminder_settings_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Notifications,
                                            contentDescription = "Reminder settings",
                                            tint = CharcoalSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { onBackToProjectsPage() },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("project_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back to projects",
                                                tint = CharcoalPrimary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }

                                        Text(
                                            text = project.name,
                                            fontSize = 30.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (project.isCompleted) CompletedMuted else CharcoalPrimary,
                                            letterSpacing = (-0.5).sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textDecoration = if (project.isCompleted) TextDecoration.LineThrough else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("project_title")
                                        )
                                    }

                                    IconButton(
                                        onClick = { showProjectMenu = true },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("project_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Project options",
                                            tint = CharcoalSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showProjectMenu,
                                        onDismissRequest = { showProjectMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (project.isCompleted) "Reopen project" else "Mark project complete",
                                                    fontSize = 14.sp
                                                )
                                            },
                                            onClick = {
                                                showProjectMenu = false
                                                if (!project.isCompleted && scopePending.isNotEmpty()) {
                                                    showCompleteProjectDialog = true
                                                } else {
                                                    onToggleProjectComplete(project)
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(text = "Rename project", fontSize = 14.sp) },
                                            onClick = {
                                                showProjectMenu = false
                                                renameProjectText = project.name
                                                showRenameProjectDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(text = "Delete project", fontSize = 14.sp) },
                                            onClick = {
                                                showProjectMenu = false
                                                showDeleteProjectStep1 = true
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (project != null) {
                                    val total = scopeTasks.size
                                    if (total == 0) "No tasks yet" else "${scopeCompleted.size}/$total completed"
                                } else {
                                    when {
                                        scopePending.isNotEmpty() ->
                                            if (scopePending.size == 1) "1 task pending" else "${scopePending.size} tasks pending"
                                        projectPendingCount > 0 ->
                                            if (projectPendingCount == 1) "1 task pending in projects" else "$projectPendingCount tasks pending in projects"
                                        scopeCompleted.isEmpty() -> "All clear"
                                        else -> "All tasks completed"
                                    }
                                },
                                fontSize = 14.sp,
                                color = CharcoalSecondary,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }

                    // Reminder reliability warning (only rendered when the caller supplies diagnostics)
                    val health = reminderHealth
                    if (project == null && health != null && health.needsAttention) {
                        item(key = "tasks_reminder_health") {
                            ReminderHealthBanner(
                                health = health,
                                nextReminderAt = nextReminderAt,
                                onReviewClick = { showReminderHealthDialog = true }
                            )
                        }
                    }

                    // Empty state
                    if (scopeTasks.isEmpty()) {
                        item(key = "tasks_empty") {
                            if (project != null) {
                                EmptyProjectView()
                            } else {
                                EmptyTasksView()
                            }
                        }
                    } else {
                        // Pending Tasks (Reorderable)
                        items(localPendingTasks, key = { it.id }) { task ->
                            ReorderableItem(
                                state = reorderableLazyListState,
                                key = task.id
                            ) { isDragging ->
                                val haptic = LocalHapticFeedback.current
                                val interactionSource = remember { MutableInteractionSource() }

                                val elevation by animateDpAsState(
                                    targetValue = if (isDragging) 8.dp else 0.dp,
                                    animationSpec = tween(120),
                                    label = "task_elevation"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.025f else 1f,
                                    animationSpec = tween(120),
                                    label = "task_scale"
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            shadowElevation = elevation.toPx()
                                            shape = RoundedCornerShape(16.dp)
                                            clip = false
                                        }
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CardWhite)
                                        .border(
                                            width = if (isDragging) 1.5.dp else 1.dp,
                                            color = if (isDragging) AmberAccent.copy(alpha = 0.75f) else CardBorder,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .longPressDraggableHandle(
                                            interactionSource = interactionSource,
                                            onDragStarted = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragStopped = {
                                                onReorderTasks(localPendingTasks)
                                            }
                                        )
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                            onClick = { onTaskClick(task) }
                                        )
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("task_card_${task.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Checkbox button
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clickable(onClick = { onToggleComplete(task) })
                                                .testTag("task_checkbox_${task.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .border(1.5.dp, CharcoalTertiary, CircleShape)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Text(
                                                    text = task.title,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = CharcoalPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )

                                                TaskReminderBadge(task = task, isCompleted = false)
                                            }

                                            val formattedDue = com.example.util.DateUtils.formatCardDue(task.dueTimestamp, task.dueDate)
                                            if (!formattedDue.isNullOrBlank() || task.attachments.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (!formattedDue.isNullOrBlank()) {
                                                        Text(
                                                            text = formattedDue,
                                                            fontSize = 12.sp,
                                                            color = AmberAccent,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                    TaskAttachmentBadge(task = task, isCompleted = false)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Completed section
                        if (scopeCompleted.isNotEmpty()) {
                            item(key = "tasks_completed_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 16.dp, bottom = 4.dp)
                                        .clickable { isCompletedSectionExpanded = !isCompletedSectionExpanded },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Completed (${scopeCompleted.size})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CharcoalSecondary,
                                        letterSpacing = 0.2.sp
                                    )

                                    Icon(
                                        imageVector = if (isCompletedSectionExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = if (isCompletedSectionExpanded) "Collapse completed" else "Expand completed",
                                        tint = CharcoalSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (isCompletedSectionExpanded) {
                                items(scopeCompleted, key = { "task_done_${it.id}" }) { task ->
                                    CompletedTaskCard(
                                        task = task,
                                        onClick = { onTaskClick(task) },
                                        onToggleComplete = { onToggleComplete(task) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showReminderHealthDialog && reminderHealth != null) {
            ReminderHealthDialog(
                health = reminderHealth,
                nextReminderAt = nextReminderAt,
                onDismiss = { showReminderHealthDialog = false }
            )
        }

        // Project management sheet, opened by long-pressing the Tasks title.
        ProjectManageSheet(
            isOpen = showProjectSheet,
            projects = projects,
            tasks = tasks,
            onDismiss = { showProjectSheet = false },
            onCreateProject = onCreateProject,
            onRenameProject = onRenameProject,
            onDeleteProject = onDeleteProject,
            onToggleProjectComplete = onToggleProjectComplete,
            onOpenProject = { projectId ->
                showProjectSheet = false
                onOpenProject(projectId)
            }
        )

        // Project-view dialogs (rename / mark complete / delete).
        activeProject?.let { project ->
            val pendingInProject = tasks.count { !it.isCompleted && it.projectId == project.id }
            if (showRenameProjectDialog) {
                AlertDialog(
                    onDismissRequest = { showRenameProjectDialog = false },
                    title = { Text(text = "Rename project", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
                    text = {
                        OutlinedTextField(
                            value = renameProjectText,
                            onValueChange = { renameProjectText = it },
                            placeholder = { Text(text = "Project name", fontSize = 14.sp, color = CharcoalTertiary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("project_rename_input")
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = renameProjectText.isNotBlank(),
                            onClick = {
                                onRenameProject(project.id, renameProjectText)
                                showRenameProjectDialog = false
                            }
                        ) {
                            Text(text = "Rename", color = AmberAccent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRenameProjectDialog = false }) {
                            Text(text = "Cancel", color = CharcoalSecondary)
                        }
                    }
                )
            }

            if (showCompleteProjectDialog) {
                AlertDialog(
                    onDismissRequest = { showCompleteProjectDialog = false },
                    title = { Text(text = "Mark \"${project.name}\" complete?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
                    text = {
                        Text(
                            text = "$pendingInProject task(s) in this project are still pending. They will stay unfinished.",
                            fontSize = 14.sp
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            onToggleProjectComplete(project)
                            showCompleteProjectDialog = false
                        }) {
                            Text(text = "Mark complete", color = AmberAccent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCompleteProjectDialog = false }) {
                            Text(text = "Cancel", color = CharcoalSecondary)
                        }
                    }
                )
            }

            if (showDeleteProjectStep1) {
                AlertDialog(
                    onDismissRequest = { showDeleteProjectStep1 = false },
                    title = { Text(text = "Delete project?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
                    text = {
                        Text(
                            text = "This removes \"${project.name}\" from the Tasks page.",
                            fontSize = 14.sp
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showDeleteProjectStep1 = false
                            showDeleteProjectStep2 = true
                        }) {
                            Text(text = "Continue", color = AmberAccent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteProjectStep1 = false }) {
                            Text(text = "Cancel", color = CharcoalSecondary)
                        }
                    }
                )
            }

            if (showDeleteProjectStep2) {
                val taskCount = tasks.count { it.projectId == project.id }
                AlertDialog(
                    onDismissRequest = { showDeleteProjectStep2 = false },
                    title = { Text(text = "Delete \"${project.name}\"?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
                    text = {
                        Text(
                            text = if (taskCount == 0) {
                                "This project has no tasks."
                            } else {
                                "$taskCount task(s) belong to this project. What should happen to them?"
                            },
                            fontSize = 14.sp
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            onDeleteProject(project, true)
                            showDeleteProjectStep2 = false
                        }) {
                            Text(text = "Delete tasks", color = AmberAccent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            onDeleteProject(project, false)
                            showDeleteProjectStep2 = false
                        }) {
                            Text(text = "Keep tasks", color = CharcoalSecondary)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyProjectView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "No tasks in this project yet",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = CharcoalSecondary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Tasks you create here stay inside this project",
            fontSize = 13.sp,
            color = CharcoalTertiary
        )
    }
}

@Composable
private fun CompletedTaskCard(
    task: Task,
    onClick: () -> Unit,
    onToggleComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CompletedBg)
            .border(1.dp, DividerColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("completed_task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Restorable checkbox
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onToggleComplete)
                .testTag("completed_checkbox_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AmberAccent)
                        .border(1.5.dp, AmberAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completed checkmark",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = task.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = CompletedMuted,
                        textDecoration = TextDecoration.LineThrough,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    TaskReminderBadge(task = task, isCompleted = true)
                }

                val formattedDue = com.example.util.DateUtils.formatCardDue(task.dueTimestamp, task.dueDate)
                if (!formattedDue.isNullOrBlank() || task.attachments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!formattedDue.isNullOrBlank()) {
                            Text(
                                text = formattedDue,
                                fontSize = 11.sp,
                                color = CharcoalTertiary,
                                fontWeight = FontWeight.Normal
                            )
                        }
                        TaskAttachmentBadge(task = task, isCompleted = true)
                    }
                }
            }
        }
    }
}

@Composable
fun TaskReminderBadge(
    task: Task,
    isCompleted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val occurrencesCount = task.occurrences.size
    val hasRepeat = occurrencesCount > 0
    val hasSingleAlarm = task.reminderEnabled && task.dueTimestamp != null && !hasRepeat

    if (!hasRepeat && !hasSingleAlarm) return

    val bgColor = if (isCompleted) CompletedBg else AmberAccentLight
    val contentColor = if (isCompleted) CompletedMuted else AmberAccentDark
    val borderColor = if (isCompleted) DividerColor else AmberAccent.copy(alpha = 0.35f)

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(0.8.dp, borderColor),
        modifier = modifier.padding(start = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (hasRepeat) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = "Repeats",
                    tint = contentColor,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "×$occurrencesCount",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = "Reminder armed",
                    tint = contentColor,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "1",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun TaskAttachmentBadge(
    task: Task,
    isCompleted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val count = task.attachments.size
    if (count == 0) return

    // No chip: just the glyph and the count in the due date's own colour, so
    // the line reads "Oct 12 · 📎 2" instead of carrying a second pill.
    val contentColor = if (isCompleted) CharcoalTertiary else AmberAccent
    val textSize = if (isCompleted) 11.sp else 12.sp

    Row(
        modifier = modifier.testTag("task_attachment_badge_${task.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Attachment,
            contentDescription = "$count ${if (count == 1) "attachment" else "attachments"}",
            tint = contentColor,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = count.toString(),
            fontSize = textSize,
            fontWeight = FontWeight.Medium,
            color = contentColor
        )
    }
}

@Composable
private fun EmptyTasksView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "No tasks yet",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = CharcoalPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Long-press Tasks below to capture something to do.",
            fontSize = 14.sp,
            color = CharcoalSecondary
        )
    }
}
