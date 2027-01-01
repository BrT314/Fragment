package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The project browser reached by long-pressing the bell on the Tasks page.
 * Projects are listed like folders: ongoing first, finished ones collapsed
 * under a "Completed n" toggle. Tapping a folder opens that project's tasks.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectsPage(
    projects: List<Project>,
    tasks: List<Task>,
    onBackToTasks: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onReorderProjects: (List<Project>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ongoingProjects = remember(projects) { projects.filter { !it.isCompleted } }
    val completedProjects = remember(projects) { projects.filter { it.isCompleted } }

    // Working copies so a drag moves rows immediately, before the database
    // round-trip returns the reordered list.
    var localOngoing by remember { mutableStateOf(ongoingProjects) }
    var localCompleted by remember { mutableStateOf(completedProjects) }

    val lazyListState = rememberLazyListState()
    val reorderableLazyListState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromOngoing = localOngoing.indexOfFirst { it.id == from.key }
        val toOngoing = localOngoing.indexOfFirst { it.id == to.key }
        if (fromOngoing != -1 && toOngoing != -1) {
            if (fromOngoing != toOngoing) {
                localOngoing = localOngoing.toMutableList().apply {
                    add(toOngoing, removeAt(fromOngoing))
                }
            }
        } else {
            val fromCompleted = localCompleted.indexOfFirst { it.id == from.key }
            val toCompleted = localCompleted.indexOfFirst { it.id == to.key }
            if (fromCompleted != -1 && toCompleted != -1 && fromCompleted != toCompleted) {
                localCompleted = localCompleted.toMutableList().apply {
                    add(toCompleted, removeAt(fromCompleted))
                }
            }
        }
    }

    LaunchedEffect(ongoingProjects) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localOngoing = ongoingProjects
        }
    }
    LaunchedEffect(completedProjects) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localCompleted = completedProjects
        }
    }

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
            state = lazyListState,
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
                items(localOngoing, key = { it.id }) { project ->
                    ReorderableItem(
                        state = reorderableLazyListState,
                        key = project.id
                    ) { isDragging ->
                        val haptic = LocalHapticFeedback.current
                        val interactionSource = remember { MutableInteractionSource() }
                        val elevation by animateDpAsState(
                            targetValue = if (isDragging) 8.dp else 0.dp,
                            animationSpec = tween(120),
                            label = "project_elevation"
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isDragging) 1.02f else 1f,
                            animationSpec = tween(120),
                            label = "project_scale"
                        )
                        ProjectFolderRow(
                            project = project,
                            pendingCount = pendingByProject[project.id]?.size ?: 0,
                            doneCount = doneByProject[project.id]?.size ?: 0,
                            onClick = { onOpenProject(project.id) },
                            interactionSource = interactionSource,
                            dragHandleModifier = Modifier.longPressDraggableHandle(
                                interactionSource = interactionSource,
                                onDragStarted = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragStopped = {
                                    onReorderProjects(localOngoing + localCompleted)
                                }
                            ),
                            isDragging = isDragging,
                            modifier = Modifier.graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                shadowElevation = elevation.toPx()
                                shape = RoundedCornerShape(16.dp)
                                clip = false
                            }
                        )
                    }
                }

                if (localCompleted.isNotEmpty()) {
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
                                    text = "Completed ${localCompleted.size}",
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
                        items(localCompleted, key = { it.id }) { project ->
                            ReorderableItem(
                                state = reorderableLazyListState,
                                key = project.id
                            ) { isDragging ->
                                val haptic = LocalHapticFeedback.current
                                val interactionSource = remember { MutableInteractionSource() }
                                val elevation by animateDpAsState(
                                    targetValue = if (isDragging) 8.dp else 0.dp,
                                    animationSpec = tween(120),
                                    label = "project_elevation"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.02f else 1f,
                                    animationSpec = tween(120),
                                    label = "project_scale"
                                )
                                ProjectFolderRow(
                                    project = project,
                                    pendingCount = pendingByProject[project.id]?.size ?: 0,
                                    doneCount = doneByProject[project.id]?.size ?: 0,
                                    onClick = { onOpenProject(project.id) },
                                    interactionSource = interactionSource,
                                    dragHandleModifier = Modifier.longPressDraggableHandle(
                                        interactionSource = interactionSource,
                                        onDragStarted = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDragStopped = {
                                            onReorderProjects(localOngoing + localCompleted)
                                        }
                                    ),
                                    isDragging = isDragging,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        shadowElevation = elevation.toPx()
                                        shape = RoundedCornerShape(16.dp)
                                        clip = false
                                    }
                                )
                            }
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
    interactionSource: MutableInteractionSource,
    dragHandleModifier: Modifier,
    isDragging: Boolean,
    modifier: Modifier = Modifier
) {
    val completed = project.isCompleted
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (completed) CompletedBg else CardWhite,
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = when {
                isDragging -> AmberAccent.copy(alpha = 0.75f)
                completed -> DividerColor
                else -> CardBorder
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("project_folder_${project.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .then(dragHandleModifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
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
