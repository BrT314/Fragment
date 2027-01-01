package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Attachment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Project
import com.example.data.ReminderOccurrence
import com.example.data.Task
import com.example.data.TaskAttachment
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ─── Helpers ──────────────────────────────────────────────────────────────────

/** Returns a human-readable file size string (e.g. "44.2 KB"). */
private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
        bytes < 1024 * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
        else -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
    }
}

/** Returns a date string formatted as "yyyy/MM/dd". */
private fun formatAttachmentDate(epochMillis: Long): String {
    return SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(epochMillis))
}

/** Chooses a representative icon for a given MIME type. */
@Composable
private fun AttachmentIcon(mimeType: String, modifier: Modifier = Modifier) {
    val (icon, tint) = when {
        mimeType.startsWith("image/") -> Pair(Icons.Default.Image, Color(0xFF4CAF50))
        mimeType == "application/pdf" -> Pair(Icons.Default.PictureAsPdf, Color(0xFFE53935))
        mimeType.contains("word") || mimeType.contains("document") ->
            Pair(Icons.Default.Description, Color(0xFF1565C0))
        mimeType.startsWith("text/") ->
            Pair(Icons.AutoMirrored.Filled.InsertDriveFile, CharcoalSecondary)
        else -> Pair(Icons.Default.Attachment, CharcoalSecondary)
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = modifier
    )
}

/**
 * Copies a file addressed by [uri] into the app's private `attachments/` directory and returns a
 * [TaskAttachment] describing it, or `null` on failure.
 */
private fun copyUriToPrivateStorage(
    uri: Uri,
    contentResolver: ContentResolver,
    attachmentsDir: File
): TaskAttachment? {
    return try {
        // Resolve display name and size from the content resolver.
        var displayName = "file_${System.currentTimeMillis()}"
        var fileSize = 0L
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                if (sizeIndex >= 0) fileSize = cursor.getLong(sizeIndex)
            }
        }

        val mimeType = contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(displayName.substringAfterLast('.', ""))
            ?: "application/octet-stream"

        // Give the copy a stable unique name so two files named "photo.jpg" don't collide.
        val ext = displayName.substringAfterLast('.', "")
        val safeName = if (ext.isNotEmpty()) "${UUID.randomUUID()}.$ext" else UUID.randomUUID().toString()
        val destFile = File(attachmentsDir, safeName)

        contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        }

        // If the resolver didn't give us a size, use the copied file's size.
        if (fileSize == 0L) fileSize = destFile.length()

        TaskAttachment(
            fileName = displayName,
            filePath = destFile.absolutePath,
            mimeType = mimeType,
            fileSize = fileSize
        )
    } catch (e: Exception) {
        null
    }
}

// ─── Main composable ──────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
        notes: String?,
        attachments: List<TaskAttachment>,
        projectId: Long?
    ) -> Unit,
    onDelete: (Task) -> Unit,
    projects: List<Project> = emptyList(),
    initialProjectId: Long? = null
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
    var attachments by remember(taskToEdit) {
        mutableStateOf(taskToEdit?.attachments ?: emptyList())
    }
    // Project this task is filed under; null means the main task list.
    var projectId by remember(taskToEdit, initialProjectId) {
        mutableStateOf(taskToEdit?.projectId ?: initialProjectId)
    }

    var showInfoDialog by remember { mutableStateOf(false) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showTimeChooser by remember { mutableStateOf(false) }
    var showCustomRepeatSheet by remember { mutableStateOf(false) }
    var showReminderHealthDialog by remember { mutableStateOf(false) }
    var showAddAttachmentMenu by remember { mutableStateOf(false) }
    // Rename dialog state
    var attachmentToRename by remember { mutableStateOf<TaskAttachment?>(null) }
    var renameText by remember { mutableStateOf("") }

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

    // Private directory for persisted attachment copies.
    val attachmentsDir = remember(context) {
        File(context.filesDir, "task_attachments").also { it.mkdirs() }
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

    // Launcher: pick any file from document picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val attachment = copyUriToPrivateStorage(uri, context.contentResolver, attachmentsDir)
        if (attachment != null) {
            attachments = attachments + attachment
        }
    }

    // Launcher: pick image from gallery
    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val attachment = copyUriToPrivateStorage(uri, context.contentResolver, attachmentsDir)
        if (attachment != null) {
            attachments = attachments + attachment
        }
    }

    // READ_MEDIA_IMAGES permission launcher (Android 13+)
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            imagePickerLauncher.launch(arrayOf("image/*"))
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
                    // Filing the task under a project (or back to the main list):
                    // shown for new tasks too, right next to the information icon.
                    IconButton(
                        onClick = { showProjectPicker = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("task_project_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = "Project",
                            tint = if (projectId != null) AmberAccent else CharcoalSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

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
                                notes,
                                attachments,
                                projectId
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
                            onReviewClick = { showReminderHealthDialog = true }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ==========================================
            // SECTION 3 — ATTACHMENTS
            // ==========================================

            // Section header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attachments",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalSecondary,
                    letterSpacing = 0.2.sp
                )

                // "+ Add" button
                Row(
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showAddAttachmentMenu = true }
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add attachment",
                        tint = AmberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "Add",
                        fontSize = 13.sp,
                        color = AmberAccent,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (attachments.isEmpty()) {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No attachments yet.",
                        fontSize = 13.sp,
                        color = CharcoalTertiary
                    )
                }
            } else {
                // Attachment list inside a styled surface
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = WarmBackground,
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        attachments.forEachIndexed { index, attachment ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = DividerColor,
                                    thickness = 0.8.dp
                                )
                            }
                            AttachmentRow(
                                attachment = attachment,
                                onOpen = {
                                    // Open with system default app
                                    try {
                                        val file = File(attachment.filePath)
                                        if (file.exists()) {
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, attachment.mimeType)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Open with"))
                                        }
                                    } catch (e: ActivityNotFoundException) {
                                        // No app available to open this file type — silently ignore
                                    } catch (e: Exception) {
                                        // Other errors — silently ignore
                                    }
                                },
                                onDelete = {
                                    attachments = attachments.filter { it.id != attachment.id }
                                },
                                onLongClick = {
                                    attachmentToRename = attachment
                                    renameText = attachment.fileName
                                }
                            )
                        }
                    }
                }
            }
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
    // Project picker ("folder" icon next to "i")
    // ==========================================
    if (showProjectPicker) {
        AlertDialog(
            onDismissRequest = { showProjectPicker = false },
            containerColor = CardWhite,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Project",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ProjectPickerRow(
                        label = "No project",
                        selected = projectId == null,
                        onClick = {
                            projectId = null
                            showProjectPicker = false
                        },
                        testTag = "task_project_option_none"
                    )
                    projects.forEach { project ->
                        ProjectPickerRow(
                            label = project.name,
                            selected = projectId == project.id,
                            onClick = {
                                projectId = project.id
                                showProjectPicker = false
                            },
                            testTag = "task_project_option_${project.id}"
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectPicker = false }) {
                    Text(text = "Close", color = CharcoalSecondary)
                }
            }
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

    // ==========================================
    // Add Attachment: source picker dialog
    // ==========================================
    if (showAddAttachmentMenu) {
        AlertDialog(
            onDismissRequest = { showAddAttachmentMenu = false },
            containerColor = CardWhite,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Add Attachment",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Choose image
                    TextButton(
                        onClick = {
                            showAddAttachmentMenu = false
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val perm = Manifest.permission.READ_MEDIA_IMAGES
                                if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) {
                                    imagePickerLauncher.launch(arrayOf("image/*"))
                                } else {
                                    mediaPermissionLauncher.launch(perm)
                                }
                            } else {
                                imagePickerLauncher.launch(arrayOf("image/*"))
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = CharcoalPrimary)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(20.dp), tint = AmberAccent)
                            Spacer(Modifier.width(10.dp))
                            Text("Choose Image", fontSize = 15.sp)
                        }
                    }

                    // Choose document
                    TextButton(
                        onClick = {
                            showAddAttachmentMenu = false
                            documentPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "text/plain",
                                    "text/markdown",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-powerpoint",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "*/*"
                                )
                            )
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = CharcoalPrimary)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(20.dp), tint = AmberAccent)
                            Spacer(Modifier.width(10.dp))
                            Text("Choose File", fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddAttachmentMenu = false }) {
                    Text("Cancel", color = CharcoalTertiary)
                }
            }
        )
    }

    // ==========================================
    // Rename attachment dialog (triggered by long-press)
    // ==========================================
    if (attachmentToRename != null) {
        AlertDialog(
            onDismissRequest = { attachmentToRename = null },
            containerColor = CardWhite,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Rename Attachment",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp, color = CharcoalPrimary),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = WarmBackground,
                        unfocusedContainerColor = WarmBackground,
                        focusedIndicatorColor = AmberAccent,
                        unfocusedIndicatorColor = CardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = attachmentToRename ?: return@TextButton
                        val newName = renameText.trim().ifEmpty { target.fileName }
                        attachments = attachments.map {
                            if (it.id == target.id) it.copy(fileName = newName) else it
                        }
                        attachmentToRename = null
                    }
                ) {
                    Text("Rename", color = AmberAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { attachmentToRename = null }) {
                    Text("Cancel", color = CharcoalTertiary)
                }
            }
        )
    }
}

// ─── Single attachment row ─────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AttachmentRow(
    attachment: TaskAttachment,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongClick
            )
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: file type icon
        AttachmentIcon(
            mimeType = attachment.mimeType,
            modifier = Modifier.size(28.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        // Middle: name + meta
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = attachment.fileName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = CharcoalPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${formatFileSize(attachment.fileSize)} · ${formatAttachmentDate(attachment.addedAt)}",
                fontSize = 11.sp,
                color = CharcoalTertiary
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        // Right: delete button
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove attachment",
                tint = CharcoalTertiary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// ─── Task Metadata dialog ─────────────────────────────────────────────────────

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

/** One selectable row of the task editor's project picker. */
@Composable
private fun ProjectPickerRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) AmberAccent else CharcoalPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = AmberAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
