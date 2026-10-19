package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import com.example.data.ReminderOccurrence
import com.example.data.Task
import com.example.ui.components.ReminderHealthDialog
import com.example.ui.components.ReminderReliabilityNotice
import com.example.ui.components.TaskCustomRepeatSheet
import com.example.ui.components.TaskReminderTimePickerSheet
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground
import com.example.util.DateUtils
import com.example.util.ReminderDiagnostics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    isOpen: Boolean,
    taskToEdit: Task?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        dueTimestamp: Long?,
        reminderEnabled: Boolean,
        occurrences: List<ReminderOccurrence>,
        notes: String?
    ) -> Unit,
    onDelete: (Task) -> Unit
) {
    if (!isOpen) return

    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(taskToEdit) { mutableStateOf(taskToEdit?.title ?: "") }
    var dueTimestamp by remember(taskToEdit) { mutableStateOf(taskToEdit?.dueTimestamp) }
    var alarmEnabled by remember(taskToEdit) { mutableStateOf(taskToEdit?.reminderEnabled ?: true) }
    var customOccurrences by remember(taskToEdit) {
        mutableStateOf(taskToEdit?.occurrences?.sortedBy { it.timestamp } ?: emptyList())
    }
    var notes by remember(taskToEdit) { mutableStateOf(taskToEdit?.notes ?: "") }

    var showInfoDialog by remember { mutableStateOf(false) }
    var showTimeChooser by remember { mutableStateOf(false) }
    var showCustomRepeatSheet by remember { mutableStateOf(false) }
    var showReminderHealthDialog by remember { mutableStateOf(false) }

    // Live reminder-diagnostics state: re-read whenever the user comes back from a system screen.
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

    // Notification permission launcher for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        reminderHealth = ReminderDiagnostics.snapshot(context)
        if (!isGranted) {
            // Permission denied: the reliability notice below keeps explaining the consequence.
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null,
        modifier = Modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 22.dp, bottom = 24.dp)
        ) {
            // Header Bar: Title, optional Info & Delete, and Save button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (taskToEdit == null) "New Task" else "Task",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (taskToEdit != null) {
                        IconButton(
                            onClick = { showInfoDialog = true },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("task_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Task information",
                                tint = CharcoalSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { onDelete(taskToEdit) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("task_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = CharcoalSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Button(
                        onClick = {
                            val hasReminders = alarmEnabled && (dueTimestamp != null || customOccurrences.isNotEmpty())
                            if (hasReminders && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                if (ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            onSave(
                                title,
                                dueTimestamp,
                                alarmEnabled,
                                customOccurrences,
                                notes
                            )
                        },
                        enabled = title.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = Color.White,
                            disabledContainerColor = AmberAccent.copy(alpha = 0.4f),
                            disabledContentColor = Color.White.copy(alpha = 0.7f)
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("task_save_button")
                    ) {
                        Text(
                            text = "Save",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ==========================================
            // SECTION 1 — TASK TITLE
            // ==========================================
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        text = "What needs to be done?",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = CharcoalTertiary
                    )
                },
                textStyle = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = CharcoalPrimary,
                    lineHeight = 26.sp
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                minLines = 1,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ==========================================
            // SECTION 2 — DUE & SCHEDULING (Single Source of Truth)
            // ==========================================
            Text(
                text = "Due",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = CharcoalSecondary,
                letterSpacing = 0.2.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmBackground,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    // 1. Due Date & Time Row
                    if (dueTimestamp == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { showTimeChooser = true }
                                )
                                .padding(vertical = 8.dp)
                                .testTag("add_deadline_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "Add deadline",
                                tint = AmberAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Add date & time",
                                fontSize = 15.sp,
                                color = AmberAccent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { showTimeChooser = true }
                                    )
                                    .testTag("due_date_display"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = "Due date",
                                    tint = AmberAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = DateUtils.formatDueDate(dueTimestamp!!),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = CharcoalPrimary
                                    )
                                    Text(
                                        text = DateUtils.formatDueTime(dueTimestamp!!),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = CharcoalSecondary
                                    )
                                }
                            }

                            TextButton(
                                onClick = { dueTimestamp = null },
                                colors = ButtonDefaults.textButtonColors(contentColor = CharcoalTertiary)
                            ) {
                                Text("Clear", fontSize = 13.sp)
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = DividerColor,
                        thickness = 0.8.dp
                    )

                    // 2. Custom Repeat Occurrences Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showCustomRepeatSheet = true }
                            )
                            .padding(vertical = 8.dp)
                            .testTag("task_repeat_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Repeat,
                                contentDescription = null,
                                tint = CharcoalSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Repeat",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CharcoalPrimary
                                )
                                val count = customOccurrences.size
                                val subtitle = when (count) {
                                    0 -> "No custom occurrences"
                                    1 -> "1 custom reminder"
                                    else -> "$count custom reminders"
                                }
                                Text(
                                    text = subtitle,
                                    fontSize = 12.sp,
                                    color = if (count > 0) AmberAccent else CharcoalTertiary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (customOccurrences.isEmpty()) "Add" else "${customOccurrences.size}",
                                fontSize = 13.sp,
                                color = AmberAccent,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = "Manage repeat occurrences",
                                tint = CharcoalTertiary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = DividerColor,
                        thickness = 0.8.dp
                    )

                    // 3. Alarm Notification Switch Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = if (alarmEnabled) AmberAccent else CharcoalSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Alarm notification",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CharcoalPrimary
                                )
                                Text(
                                    text = "Alert at scheduled date & times",
                                    fontSize = 12.sp,
                                    color = CharcoalTertiary
                                )
                            }
                        }

                        Switch(
                            checked = alarmEnabled,
                            onCheckedChange = { isChecked ->
                                alarmEnabled = isChecked
                                if (isChecked) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        if (ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                    // Exact alarms are the silent failure mode: without them Android
                                    // batches the alarm and it drifts by minutes. Surface it at once.
                                    reminderHealth = ReminderDiagnostics.snapshot(context)
                                    if (!reminderHealth.exactAlarmsAllowed) {
                                        showReminderHealthDialog = true
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CardWhite,
                                checkedTrackColor = AmberAccent,
                                uncheckedThumbColor = CardWhite,
                                uncheckedTrackColor = Color(0xFFE5E5EA),
                                uncheckedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("task_alarm_switch")
                        )
                    }

                    if (alarmEnabled) {
                        ReminderReliabilityNotice(
                            health = reminderHealth,
                            hasScheduledTime = hasFutureReminder(dueTimestamp, customOccurrences),
                            onReviewClick = { showReminderHealthDialog = true }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ==========================================
            // SECTION 3 — NOTES
            // ==========================================
            Text(
                text = "Notes",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = CharcoalSecondary,
                letterSpacing = 0.2.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = {
                    Text(
                        text = "Anything else about this task...",
                        fontSize = 14.sp,
                        color = CharcoalTertiary
                    )
                },
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = CharcoalPrimary,
                    lineHeight = 20.sp
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                minLines = 2,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_notes_input")
            )
        }
    }

    // ==========================================
    // Task Detail Information Dialog ("i" icon)
    // ==========================================
    if (showInfoDialog && taskToEdit != null) {
        TaskMetadataDialog(
            task = taskToEdit,
            onDismiss = { showInfoDialog = false }
        )
    }

    // ==========================================
    // Due Date & 24-hour Numerical Time Picker Sheet
    // ==========================================
    TaskReminderTimePickerSheet(
        isOpen = showTimeChooser,
        initialTimestamp = dueTimestamp,
        title = "Set Due Date & Time",
        onDismiss = { showTimeChooser = false },
        onConfirm = { timestamp ->
            dueTimestamp = timestamp
            showTimeChooser = false
        }
    )

    // ==========================================
    // Custom Repeat Occurrences Management Sheet
    // ==========================================
    TaskCustomRepeatSheet(
        isOpen = showCustomRepeatSheet,
        occurrences = customOccurrences,
        onDismiss = { showCustomRepeatSheet = false },
        onSave = { updatedOccurrences ->
            customOccurrences = updatedOccurrences
            showCustomRepeatSheet = false
        }
    )

    // ==========================================
    // Reminder reliability guidance (notifications / exact alarms / battery)
    // ==========================================
    if (showReminderHealthDialog) {
        ReminderHealthDialog(
            health = reminderHealth,
            nextReminderAt = estimateNextReminderAt(dueTimestamp, customOccurrences),
            onDismiss = { showReminderHealthDialog = false }
        )
    }
}

@Composable
private fun TaskMetadataDialog(
    task: Task,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Task Details",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = CharcoalPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_metadata_dialog"),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column {
                    Text(
                        text = "Created",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DateUtils.formatDetailedDateTime(task.createdAt),
                        fontSize = 14.sp,
                        color = CharcoalPrimary
                    )
                }

                Column {
                    Text(
                        text = "Due",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val dueText = when {
                        task.dueTimestamp != null -> DateUtils.formatDetailedDateTime(task.dueTimestamp)
                        !task.dueDate.isNullOrBlank() -> task.dueDate
                        else -> "Not set"
                    }
                    Text(
                        text = dueText,
                        fontSize = 14.sp,
                        color = CharcoalPrimary
                    )
                }

                Column {
                    Text(
                        text = "Completed",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (task.isCompleted && task.completedAt != null) {
                            DateUtils.formatDetailedDateTime(task.completedAt)
                        } else {
                            "Not completed"
                        },
                        fontSize = 14.sp,
                        color = CharcoalPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("task_info_close_button")
            ) {
                Text(
                    text = "Close",
                    color = AmberAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

/**
 * Best-effort "next reminder" shown in the reliability dialog: the earliest future timestamp among
 * the due date and the custom repeat occurrences currently being edited.
 */
private fun estimateNextReminderAt(
    dueTimestamp: Long?,
    occurrences: List<ReminderOccurrence>
): Long? {
    val now = System.currentTimeMillis()
    val candidates = mutableListOf<Long>()
    dueTimestamp?.let { candidates.add(it) }
    occurrences.forEach { candidates.add(it.timestamp) }
    return candidates.filter { it > now }.minOrNull()
}

/**
 * Whether saving right now would actually arm an alarm. Times in the past are skipped by
 * [com.example.util.ReminderScheduler], so a due date that has already elapsed is just as silent as
 * no due date at all - the editor must warn about both.
 */
private fun hasFutureReminder(
    dueTimestamp: Long?,
    occurrences: List<ReminderOccurrence>
): Boolean {
    val now = System.currentTimeMillis()
    if (dueTimestamp != null && dueTimestamp > now) return true
    return occurrences.any { it.timestamp > now }
}
