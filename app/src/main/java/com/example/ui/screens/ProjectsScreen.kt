package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Project
import com.example.data.Task
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.CompletedBg
import com.example.ui.theme.CompletedMuted
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground

/**
 * The project browser reached by long-pressing the bell on the Tasks page.
 * Projects are listed like folders: ongoing first, finished ones collapsed
 * under a "Completed n" toggle. Tapping a folder opens that project's tasks.
 */
@Composable
fun ProjectsPage(
    projects: List<Project>,
    tasks: List<Task>,
    onBackToTasks: () -> Unit,
    onOpenProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ongoingProjects = remember(projects) { projects.filter { !it.isCompleted } }
    val completedProjects = remember(projects) { projects.filter { it.isCompleted } }
    val pendingByProject = remember(tasks) {
        tasks.filter { !it.isCompleted }.groupBy { it.projectId }
    }
    val doneByProject = remember(tasks) {
        tasks.filter { it.isCompleted }.groupBy { it.projectId }
    }
    var completedExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 28.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "projects_header") {
                Column(modifier = Modifier.padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Projects",
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            color = CharcoalPrimary,
                            letterSpacing = (-0.6).sp,
                            modifier = Modifier.testTag("projects_page_title")
                        )

                        // Same spot the bell occupies on the Tasks page: here it is
                        // the project icon, and tapping it returns to the task list.
                        IconButton(
                            onClick = onBackToTasks,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("projects_page_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = "Back to tasks",
                                tint = CharcoalSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = when {
                            projects.isEmpty() -> "No projects yet"
                            projects.size == 1 -> "1 project"
                            else -> "${projects.size} projects"
                        },
                        fontSize = 14.sp,
                        color = CharcoalSecondary,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            if (projects.isEmpty()) {
                item(key = "projects_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 60.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "No projects yet",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = CharcoalSecondary
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Long-press the Tasks title to create one",
                            fontSize = 13.sp,
                            color = CharcoalTertiary
                        )
                    }
                }
            } else {
                items(ongoingProjects, key = { it.id }) { project ->
                    ProjectFolderRow(
                        project = project,
                        pendingCount = pendingByProject[project.id]?.size ?: 0,
                        doneCount = doneByProject[project.id]?.size ?: 0,
                        onClick = { onOpenProject(project.id) }
                    )
                }

                if (completedProjects.isNotEmpty()) {
                    item(key = "projects_completed_toggle") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (completedExpanded) CompletedBg else CardWhite,
                            border = BorderStroke(1.dp, DividerColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { completedExpanded = !completedExpanded }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Completed ${completedProjects.size}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CompletedMuted
                                )
                                Icon(
                                    imageVector = if (completedExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (completedExpanded) "Collapse completed projects" else "Expand completed projects",
                                    tint = CompletedMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (completedExpanded) {
                        items(completedProjects, key = { it.id }) { project ->
                            ProjectFolderRow(
                                project = project,
                                pendingCount = pendingByProject[project.id]?.size ?: 0,
                                doneCount = doneByProject[project.id]?.size ?: 0,
                                onClick = { onOpenProject(project.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectFolderRow(
    project: Project,
    pendingCount: Int,
    doneCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val completed = project.isCompleted
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (completed) CompletedBg else CardWhite,
        border = BorderStroke(1.dp, if (completed) DividerColor else CardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("project_folder_${project.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = if (completed) CompletedMuted else AmberAccent,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (completed) CompletedMuted else CharcoalPrimary,
                    textDecoration = if (completed) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "$pendingCount pending · $doneCount done",
                    fontSize = 12.sp,
                    color = CharcoalTertiary
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = CharcoalTertiary,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}
