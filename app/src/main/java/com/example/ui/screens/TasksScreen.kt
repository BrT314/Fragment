package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Attachment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import com.example.data.Task
import com.example.ui.components.ReminderHealthBanner
import com.example.ui.components.ReminderHealthDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Surface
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

@Composable
fun TasksScreen(
    tasks: List<Task>,
    onTaskClick: (Task) -> Unit,
    onToggleComplete: (Task) -> Unit,
    onReorderTasks: (List<Task>) -> Unit = {},
    reminderHealth: ReminderHealth? = null,
    nextReminderAt: Long? = null,
    modifier: Modifier = Modifier
) {
    val pendingTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }
    var localPendingTasks by remember { mutableStateOf(pendingTasks) }
    var isCompletedSectionExpanded by remember { mutableStateOf(true) }
    var showReminderHealthDialog by remember { mutableStateOf(false) }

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

    LaunchedEffect(pendingTasks) {
        if (!reorderableLazyListState.isAnyItemDragging) {
            localPendingTasks = pendingTasks
        }
    }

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
            // Header
            item(key = "tasks_header") {
                Column(modifier = Modifier.padding(bottom = 12.dp)) {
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
                            modifier = Modifier.testTag("tasks_page_title")
                        )

                        // Everything that decides whether a reminder actually arrives
                        // lives behind this bell: notifications, exact alarms, battery
                        // exemption, the ROM autostart switch and a live test.
                        IconButton(
                            onClick = { showReminderHealthDialog = true },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("tasks_reminder_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Reminder settings",
                                tint = CharcoalSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = when {
                            pendingTasks.isEmpty() && completedTasks.isEmpty() -> "All clear"
                            pendingTasks.isEmpty() -> "All tasks completed"
                            pendingTasks.size == 1 -> "1 task pending"
                            else -> "${pendingTasks.size} tasks pending"
                        },
                        fontSize = 14.sp,
                        color = CharcoalSecondary,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // Reminder reliability warning (only rendered when the caller supplies diagnostics)
            val health = reminderHealth
            if (health != null && health.needsAttention) {
                item(key = "tasks_reminder_health") {
                    ReminderHealthBanner(
                        health = health,
                        nextReminderAt = nextReminderAt,
                        onReviewClick = { showReminderHealthDialog = true }
                    )
                }
            }

            // Empty state
            if (tasks.isEmpty()) {
                item(key = "tasks_empty") {
                    EmptyTasksView()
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
                if (completedTasks.isNotEmpty()) {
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
                                text = "Completed (${completedTasks.size})",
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
                        items(completedTasks, key = { "task_done_${it.id}" }) { task ->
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

        if (showReminderHealthDialog && reminderHealth != null) {
            ReminderHealthDialog(
                health = reminderHealth,
                nextReminderAt = nextReminderAt,
                onDismiss = { showReminderHealthDialog = false }
            )
        }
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
