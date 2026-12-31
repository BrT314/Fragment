package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.BackupArchive
import com.example.data.BackupPayload
import com.example.data.Note
import com.example.data.Project
import com.example.data.Tag
import com.example.data.Task
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
import com.example.ui.theme.CocoaBrown
import com.example.ui.theme.DividerColor
import com.example.ui.theme.WarmBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@Composable
fun DataScreen(
    notes: List<Note>,
    tags: List<Tag>,
    tasks: List<Task>,
    onRestoreBackup: (BackupPayload, (Boolean) -> Unit) -> Unit,
    projects: List<Project> = emptyList(),
    noteTagsMap: Map<Long, List<Tag>> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var exportFormat by remember { mutableStateOf("txt") } // "md" or "txt"
    var isExporting by remember { mutableStateOf(false) }
    var exportSuccessMessage by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }

    // Export is confirmed in a dialog first, where the file name can be edited.
    val defaultZipName = remember {
        "Fragment_" + SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
    }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportFileName by remember { mutableStateOf(defaultZipName) }

    var importPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var importFailed by remember { mutableStateOf(false) }
    var isParsing by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isParsing = true
            importStatus = null
            val displayName = context.displayNameFor(uri)
            val payload = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BackupArchive.parse(stream.readBytes(), displayName)
                    }
                }.getOrNull()
            }
            isParsing = false
            if (payload == null) {
                importPayload = null
                importFailed = true
                val message = "Could not read that file. Choose a Fragment backup (.zip, .md or .txt)."
                importStatus = message
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } else {
                importPayload = payload
                importFailed = false
                importStatus = null
            }
        }
    }

    val runRestore: () -> Unit = {
        val payload = importPayload
        if (payload != null) {
            isRestoring = true
            importStatus = null
            onRestoreBackup(payload) { restored ->
                isRestoring = false
                importFailed = !restored
                val message = if (restored) {
                    buildString {
                        append("Restored ${payload.noteCount} notes")
                        if (payload.tagCount > 0) append(", ${payload.tagCount} tags")
                        if (payload.hasTasks) append(", ${payload.taskCount} tasks")
                    }
                } else {
                    "Restore failed - your data was not changed."
                }
                importStatus = message
                if (restored) importPayload = null
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val performExport: () -> Unit = {
        coroutineScope.launch {
            isExporting = true
            exportSuccessMessage = null
            val outcome = exportArchive(
                context = context,
                notes = notes,
                tags = tags,
                tasks = tasks,
                projects = projects,
                noteTagsMap = noteTagsMap,
                format = exportFormat,
                zipName = sanitizeZipName(exportFileName, defaultZipName)
            )
            isExporting = false
            exportFailed = outcome == null
            if (outcome != null) {
                exportSuccessMessage = "Saved to ${outcome.location}"
                Toast.makeText(
                    context,
                    "Saved to ${outcome.location}",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                exportSuccessMessage = "Export failed - could not write to Downloads"
                Toast.makeText(
                    context,
                    "Export failed - could not write to Downloads",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val untaggedNotesCount = remember(notes, noteTagsMap) {
        notes.count { note -> noteTagsMap[note.id].isNullOrEmpty() }
    }
    val canExport = !isExporting && notes.isNotEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
            .statusBarsPadding()
            .testTag("data_screen"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 110.dp)
    ) {
        // Title + subtitle
        item {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "Data",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalPrimary,
                    letterSpacing = (-0.8).sp,
                    modifier = Modifier.testTag("data_page_title")
                )
                Spacer(modifier = Modifier.width(10.dp))
                TrendGlyph(
                    color = CharcoalTertiary.copy(alpha = 0.5f),
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .size(width = 22.dp, height = 17.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "View and manage your data",
                fontSize = 14.sp,
                color = CharcoalSecondary
            )
        }

        // Counters, separated by hairline columns
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                StatColumn(
                    label = "Notes",
                    value = notes.size.toString(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = AmberAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                StatDivider()
                StatColumn(
                    label = "Tags",
                    value = tags.size.toString(),
                    modifier = Modifier.weight(1f)
                ) {
                    TagGlyph(
                        color = AmberAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                StatDivider()
                StatColumn(
                    label = "Untagged",
                    value = untaggedNotesCount.toString(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = AmberAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Export section
        item {
            Column(modifier = Modifier.padding(top = 36.dp)) {
                SectionHeading(
                    icon = Icons.Outlined.Upload,
                    title = "Export Notes Archive",
                    subtitle = "Export your notes, tags and tasks"
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FormatDropdown(
                        format = exportFormat,
                        onSelect = { exportFormat = it },
                        modifier = Modifier.weight(1f)
                    )
                    ExportArchiveButton(
                        enabled = canExport,
                        isExporting = isExporting,
                        onClick = { showExportDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (exportSuccessMessage != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    StatusBanner(
                        message = exportSuccessMessage!!,
                        isError = exportFailed,
                        showIcon = true
                    )
                }
            }
        }

        // Restore section
        item {
            Spacer(modifier = Modifier.height(36.dp))
            SectionHeading(
                icon = Icons.Outlined.Download,
                title = "Restore from Backup",
                subtitle = "Bring back your archive"
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dashedRoundedBorder(
                        color = CharcoalTertiary.copy(alpha = 0.5f),
                        cornerRadius = 18.dp
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(enabled = !isParsing && !isRestoring) {
                        filePicker.launch(arrayOf("*/*"))
                    }
                    .heightIn(min = 190.dp)
                    .padding(horizontal = 24.dp)
                    .testTag("choose_backup_file"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = null,
                    tint = CharcoalSecondary,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isParsing) "Reading file..." else "Tap to select a file or drop it here",
                    fontSize = 14.sp,
                    color = CharcoalSecondary
                )
            }

            val pending = importPayload
            if (pending != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = pending.sourceName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = describeBackup(pending),
                    fontSize = 13.sp,
                    color = CharcoalSecondary,
                    lineHeight = 19.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(if (isRestoring) CocoaBrown.copy(alpha = 0.4f) else CocoaBrown)
                        .clickable(enabled = !isRestoring) { showRestoreDialog = true }
                        .testTag("restore_data_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRestoring) "Restoring..." else "Restore Data",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }

            if (importStatus != null) {
                Spacer(modifier = Modifier.height(14.dp))
                StatusBanner(
                    message = importStatus!!,
                    isError = importFailed,
                    showIcon = false
                )
            }
        }
    }

    if (showExportDialog) {
        ExportBackupDialog(
            format = exportFormat,
            fileName = exportFileName,
            onFileNameChange = { exportFileName = it },
            onDismiss = { showExportDialog = false },
            onConfirm = {
                showExportDialog = false
                performExport()
            }
        )
    }

    if (showRestoreDialog) {
        val pending = importPayload
        if (pending != null) {
            AlertDialog(
                onDismissRequest = { showRestoreDialog = false },
                title = { Text(text = "Restore this backup?") },
                text = { Text(text = describeBackup(pending), fontSize = 13.sp) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showRestoreDialog = false
                            runRestore()
                        }
                    ) {
                        Text(text = "Restore")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRestoreDialog = false }) {
                        Text(text = "Cancel")
                    }
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------------------------

@Composable
private fun StatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = CharcoalPrimary,
            letterSpacing = (-0.4).sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            color = CharcoalSecondary
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .padding(top = 6.dp)
            .width(1.dp)
            .height(72.dp)
            .background(Color(0xFFE6E0D6))
    )
}

/** Three ascending bars next to the page title. */
@Composable
private fun TrendGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.2f
        val gap = size.width * 0.2f
        val fractions = floatArrayOf(0.42f, 0.68f, 1f)
        fractions.forEachIndexed { index, fraction ->
            val left = index * (barWidth + gap)
            val barHeight = size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Tag outline rotated like the reference art: squared top-right corner, pointed
 * bottom-left tip and a solid dot inside. Drawn as vectors so it stays crisp.
 */
@Composable
private fun TagGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val unit = size.minDimension / 24f
        rotate(degrees = -45f) {
            val outline = Path().apply {
                moveTo(3.6f * unit, 12f * unit)
                lineTo(8.3f * unit, 5.7f * unit)
                quadraticBezierTo(8.9f * unit, 4.8f * unit, 10f * unit, 4.8f * unit)
                lineTo(18.4f * unit, 4.8f * unit)
                quadraticBezierTo(20.4f * unit, 4.8f * unit, 20.4f * unit, 6.8f * unit)
                lineTo(20.4f * unit, 17.2f * unit)
                quadraticBezierTo(20.4f * unit, 19.2f * unit, 18.4f * unit, 19.2f * unit)
                lineTo(10f * unit, 19.2f * unit)
                quadraticBezierTo(8.9f * unit, 19.2f * unit, 8.3f * unit, 18.3f * unit)
                close()
            }
            drawPath(
                path = outline,
                color = color,
                style = Stroke(
                    width = 1.9f * unit,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            drawCircle(
                color = color,
                radius = 1.75f * unit,
                center = Offset(16.3f * unit, 8.4f * unit)
            )
        }
    }
}

@Composable
private fun SectionHeading(icon: ImageVector, title: String, subtitle: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberAccent,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalPrimary
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = CharcoalSecondary,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun FormatDropdown(
    format: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val label = if (format == "md") "Markdown (.md)" else "Plain Text (.txt)"

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFFFBF7F0))
                .border(1.dp, Color(0xFFEEE7DC), RoundedCornerShape(26.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp)
                .testTag("export_format_dropdown"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = CharcoalPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                color = CharcoalPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Choose export format",
                tint = CharcoalSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf("txt" to "Plain Text (.txt)", "md" to "Markdown (.md)").forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text = text, fontSize = 14.sp, color = CharcoalPrimary) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ExportArchiveButton(
    enabled: Boolean,
    isExporting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) Color(0xFFF7E3C6) else Color(0xFFF3EDE3))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("export_zip_button"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Download,
            contentDescription = null,
            tint = if (enabled) CharcoalPrimary else CharcoalTertiary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isExporting) "Generating..." else "Export ZIP",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) CharcoalPrimary else CharcoalTertiary
        )
    }
}

@Composable
private fun StatusBanner(message: String, isError: Boolean, showIcon: Boolean) {
    val bannerBg = if (isError) Color(0xFFFCEDEC) else Color(0xFFEEF8F1)
    val bannerBorder = if (isError) Color(0xFFF0CFCB) else Color(0xFFC5E8D2)
    val bannerInk = if (isError) Color(0xFF8C2F26) else Color(0xFF1F6E43)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bannerBg)
            .border(1.dp, bannerBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIcon && !isError) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = bannerInk,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = message, fontSize = 12.sp, color = bannerInk)
    }
}

/**
 * Confirmation sheet for the archive export: says what goes into the file, lets
 * the name be edited and points at where it lands, mirroring the system share
 * sheet people already expect from other backup tools.
 */
@Composable
private fun ExportBackupDialog(
    format: String,
    fileName: String,
    onFileNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val formatLabel = if (format == "md") "Markdown (.md)" else "plain text (.txt)"

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = AmberAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Export backup",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("export_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = CharcoalSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Saves your notes, tags and tasks as one ZIP archive, with every note written as a $formatLabel document.",
                    fontSize = 13.sp,
                    color = CharcoalSecondary,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "FILE NAME",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CharcoalTertiary,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = onFileNameChange,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = TextStyle(fontSize = 14.sp, color = CharcoalPrimary),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFFBF9F5),
                            unfocusedContainerColor = Color(0xFFFBF9F5),
                            focusedIndicatorColor = AmberAccent,
                            unfocusedIndicatorColor = Color(0xFFEDE8E1)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_file_name")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = ".zip",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = CharcoalSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberAccent.copy(alpha = 0.12f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(
                            text = "WHERE IT IS SAVED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberAccent,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Straight to your device's Downloads folder, so any file manager can find it. " +
                                "Import it again from Restore From Backup whenever you need it.",
                            fontSize = 12.sp,
                            color = CharcoalSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("export_dialog_cancel")
                    ) {
                        Text(text = "Cancel", fontSize = 14.sp, color = CharcoalSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("export_dialog_confirm")
                    ) {
                        Text(text = "Export", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Dashed rounded outline used by the drop zone. */
private fun Modifier.dashedRoundedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp = 1.dp,
    dashLength: Dp = 7.dp,
    gapLength: Dp = 6.dp
): Modifier = this.drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
        style = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(dashLength.toPx(), gapLength.toPx()),
                0f
            )
        )
    )
}

// ---------------------------------------------------------------------------------------------
// Backup helpers
// ---------------------------------------------------------------------------------------------

private fun describeBackup(payload: BackupPayload): String {
    val parts = mutableListOf<String>()
    parts += "${payload.noteCount} notes"
    if (payload.tagCount > 0) parts += "${payload.tagCount} tags"
    if (payload.hasTasks) parts += "${payload.taskCount} tasks"

    val note = when {
        !payload.replaceAll -> "This file adds a single note to your notebook."
        payload.hasTasks -> "Restoring replaces all current notes, tags and tasks."
        else -> "Restoring replaces all current notes and tags. Tasks are kept."
    }
    return parts.joinToString("  ·  ") + ". " + note
}

private fun Context.displayNameFor(uri: android.net.Uri): String {
    val name = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }.getOrNull()
    return name?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: "backup"
}

private data class ExportOutcome(val fileName: String, val location: String)

private val ILLEGAL_PATH_CHARS = Regex("[\\\\/:*?\"<>|\\r\\n\\t]")

private fun buildNoteDocument(note: Note, tags: List<Tag>): String {
    val title = note.title.ifBlank { "无标题" }
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.updatedAt))
    val tagStr = if (tags.isNotEmpty()) {
        tags.joinToString(" ") { "#${it.name.removePrefix("#").trim()}" }
    } else {
        "#untagged"
    }
    val separator = "-".repeat(40)
    return "[标题] $title\n[时间] $time\n[标签] $tagStr\n$separator\n${note.content}"
}

private fun sanitizeFolderName(raw: String): String {
    val cleaned = raw
        .removePrefix("#")
        .replace(ILLEGAL_PATH_CHARS, "_")
        .trim()
        .trimEnd('.', ' ')
    return cleaned.ifBlank { "Untagged" }
}

private fun sanitizeFileName(title: String, content: String, fallbackId: Long): String {
    val raw = when {
        title.isNotBlank() -> title.trim()
        content.isNotBlank() -> content.trim().take(15).trim()
        else -> "Fragment_$fallbackId"
    }

    val cleaned = raw
        .replace(ILLEGAL_PATH_CHARS, "_")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd('.', ' ')
        .take(60)
        .trim()

    return cleaned.ifBlank { "Fragment_$fallbackId" }
}

/** Turns whatever the user typed in the export dialog into a safe `.zip` name. */
private fun sanitizeZipName(raw: String, fallback: String): String {
    val base = raw.trim().removeSuffix(".zip").removeSuffix(".ZIP").trim()
    val cleaned = base
        .replace(ILLEGAL_PATH_CHARS, "_")
        .trim()
        .trimEnd('.', ' ')
    return (cleaned.ifBlank { fallback }) + ".zip"
}

/**
 * Builds the archive in the cache directory, then copies it into the public
 * Downloads folder so it is visible in any file manager.
 */
private suspend fun exportArchive(
    context: Context,
    notes: List<Note>,
    tags: List<Tag>,
    tasks: List<Task>,
    projects: List<Project>,
    noteTagsMap: Map<Long, List<Tag>>,
    format: String,
    zipName: String
): ExportOutcome? = withContext(Dispatchers.IO) {
    try {
        val ext = if (format == "md") ".md" else ".txt"

        val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zipFile = File(cacheDir, zipName)
        val usedNames = mutableMapOf<String, Int>()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            notes.forEach { note ->
                val noteTags = noteTagsMap[note.id].orEmpty().filter { it.name.isNotBlank() }
                val folders = if (noteTags.isEmpty()) {
                    listOf("Untagged")
                } else {
                    noteTags.map { sanitizeFolderName(it.name) }.distinct()
                }

                val baseName = sanitizeFileName(note.title, note.content, note.id)
                val payload = buildNoteDocument(note, noteTags).toByteArray(Charsets.UTF_8)

                folders.forEach { folder ->
                    val key = "$folder/$baseName".lowercase(Locale.US)
                    val seen = (usedNames[key] ?: 0) + 1
                    usedNames[key] = seen
                    val uniqueName = if (seen == 1) baseName else "$baseName ($seen)"

                    // One level only: the tag folder sits at the archive root, so
                    // opening the zip shows the notes grouped by tag straight away.
                    zos.putNextEntry(ZipEntry("$folder/$uniqueName$ext"))
                    zos.write(payload)
                    zos.closeEntry()
                }
            }

            // The manifest is what makes a restore lossless: it carries ids,
            // pinned state, ordering and the task list, none of which survive in
            // the per-note documents alone.
            val manifest = BackupArchive.buildManifest(notes, noteTagsMap, tags, tasks, projects)
            zos.putNextEntry(ZipEntry(BackupArchive.MANIFEST_FILE))
            zos.write(manifest.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val location = publishZip(context, zipFile, zipName) ?: return@withContext null
        ExportOutcome(zipName, location)
    } catch (t: Throwable) {
        null
    }
}

private fun publishZip(context: Context, source: File, zipName: String): String? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, zipName)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { input -> input.copyTo(out) }
        } ?: return null

        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return "Downloads/$zipName"
    }

    // Android 9 and older can still write the public folder directly.
    val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    if (!downloads.exists() && !downloads.mkdirs()) return null

    val target = File(downloads, zipName)
    source.copyTo(target, overwrite = true)
    return "Downloads/$zipName"
}
