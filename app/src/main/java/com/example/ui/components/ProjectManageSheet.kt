package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.Task
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.CompletedBg
import com.example.ui.theme.CompletedMuted
import com.example.ui.theme.WarmBackground

/**
 * Manage-sheet for task projects, opened by long-pressing the Tasks title.
 * Create, rename, delete, mark complete or reopen projects, and tap a project
 * to enter its view. All copy stays in English like the rest of the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectManageSheet(
    isOpen: Boolean,
    projects: List<Project>,
    tasks: List<Task>,
    onDismiss: () -> Unit,
    onCreateProject: (String) -> Unit,
    onRenameProject: (Long, String) -> Unit,
    onDeleteProject: (Project, Boolean) -> Unit,
    onToggleProjectComplete: (Project) -> Unit,
    onOpenProject: (Long) -> Unit
) {
    if (!isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var newName by remember { mutableStateOf("") }
    var projectToRename by remember { mutableStateOf<Project?>(null) }
    var renameText by remember { mutableStateOf("") }
    var projectToDelete by remember { mutableStateOf<Project?>(null) }
    var confirmDeleteTasks by remember { mutableStateOf(false) }
    var projectToComplete by remember { mutableStateOf<Project?>(null) }

    val pendingByProject = remember(tasks) {
        tasks.filter { !it.isCompleted }.groupBy { it.projectId }
    }
    val completedByProject = remember(tasks) {
        tasks.filter { it.isCompleted }.groupBy { it.projectId }
    }
    val ongoing = projects.filter { !it.isCompleted }
    val completed = projects.filter { it.isCompleted }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 22.dp, bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Projects",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary,
                    modifier = Modifier.testTag("project_sheet_title")
                )

                TextButton(onClick = onDismiss) {
                    Text(text = "Done", fontSize = 14.sp, color = AmberAccent)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(text = "New project name", fontSize = 14.sp, color = CharcoalTertiary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("project_name_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        val name = newName.trim()
                        if (name.isNotEmpty()) {
                            onCreateProject(name)
                            newName = ""
                        }
                    },
                    enabled = newName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("project_add_button")
                ) {
                    Text(text = "Add", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (ongoing.isEmpty() && completed.isEmpty()) {
                Text(
                    text = "No projects yet. Create one to group related tasks, like a thesis or a job hunt.",
                    fontSize = 13.sp,
                    color = CharcoalTertiary,
                    lineHeight = 19.sp
                )
            }

            if (ongoing.isNotEmpty()) {
                Text(
                    text = "ONGOING",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalTertiary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                ongoing.forEach { project ->
                    ProjectManageRow(
                        project = project,
                        pendingCount = pendingByProject[project.id]?.size ?: 0,
                        completedCount = completedByProject[project.id]?.size ?: 0,
                        onClick = { onOpenProject(project.id) },
                        onRename = {
                            renameText = project.name
                            projectToRename = project
                        },
                        onToggleComplete = { projectToComplete = project },
                        onReopen = null,
                        onDelete = { projectToDelete = project }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (completed.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "COMPLETED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalTertiary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                completed.forEach { project ->
                    ProjectManageRow(
                        project = project,
                        pendingCount = pendingByProject[project.id]?.size ?: 0,
                        completedCount = completedByProject[project.id]?.size ?: 0,
                        onClick = { onOpenProject(project.id) },
                        onRename = {
                            renameText = project.name
                            projectToRename = project
                        },
                        onToggleComplete = null,
                        onReopen = { onToggleProjectComplete(project) },
                        onDelete = { projectToDelete = project }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    // Delete flow: confirm intent first, then choose what happens to the tasks.
    projectToDelete?.let { project ->
        if (!confirmDeleteTasks) {
            AlertDialog(
                onDismissRequest = { projectToDelete = null },
                title = { Text(text = "Delete project?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
                text = { Text(text = "This removes \"${project.name}\" from the Tasks page.", fontSize = 14.sp) },
                confirmButton = {
                    TextButton(onClick = { confirmDeleteTasks = true }) {
                        Text(text = "Continue", color = AmberAccent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { projectToDelete = null }) {
                        Text(text = "Cancel", color = CharcoalSecondary)
                    }
                }
            )
        } else {
            val taskCount = tasks.count { it.projectId == project.id }
            AlertDialog(
                onDismissRequest = {
                    projectToDelete = null
                    confirmDeleteTasks = false
                },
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
                        projectToDelete = null
                        confirmDeleteTasks = false
                    }) {
                        Text(text = "Delete tasks", color = AmberAccent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        onDeleteProject(project, false)
                        projectToDelete = null
                        confirmDeleteTasks = false
                    }) {
                        Text(text = "Keep tasks", color = CharcoalSecondary)
                    }
                }
            )
        }
    }

    projectToRename?.let { project ->
        AlertDialog(
            onDismissRequest = { projectToRename = null },
            title = { Text(text = "Rename project", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    placeholder = { Text(text = "Project name", fontSize = 14.sp, color = CharcoalTertiary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        onRenameProject(project.id, renameText)
                        projectToRename = null
                    }
                ) {
                    Text(text = "Rename", color = AmberAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToRename = null }) {
                    Text(text = "Cancel", color = CharcoalSecondary)
                }
            }
        )
    }

    projectToComplete?.let { project ->
        val pendingCount = tasks.count { it.projectId == project.id && !it.isCompleted }
        AlertDialog(
            onDismissRequest = { projectToComplete = null },
            title = { Text(text = "Mark \"${project.name}\" complete?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (pendingCount == 0) {
                        "All tasks in this project are done."
                    } else {
                        "$pendingCount task(s) in this project are still pending. They will stay unfinished."
                    },
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onToggleProjectComplete(project)
                    projectToComplete = null
                }) {
                    Text(text = "Mark complete", color = AmberAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToComplete = null }) {
                    Text(text = "Cancel", color = CharcoalSecondary)
                }
            }
        )
    }
}

@Composable
private fun ProjectManageRow(
    project: Project,
    pendingCount: Int,
    completedCount: Int,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onToggleComplete: (() -> Unit)?,
    onReopen: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val isCompleted = project.isCompleted

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCompleted) CompletedBg else WarmBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("project_row_${project.id}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = project.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCompleted) CompletedMuted else CharcoalPrimary,
                textDecoration = if (isCompleted) TextDecoration.LineThrough else null
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$pendingCount pending · $completedCount done",
                fontSize = 12.sp,
                color = CharcoalTertiary
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRename, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Rename project",
                    tint = CharcoalSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }

            when {
                onToggleComplete != null -> IconButton(onClick = onToggleComplete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Mark project complete",
                        tint = CharcoalSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                onReopen != null -> IconButton(onClick = onReopen, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Reopen project",
                        tint = CharcoalSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete project",
                    tint = CharcoalSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}
