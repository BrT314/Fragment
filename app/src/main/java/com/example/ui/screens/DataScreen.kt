package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BackupArchive
import com.example.data.BackupPayload
import com.example.data.Note
import com.example.data.Tag
import com.example.data.Task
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
    onBack: () -> Unit = {},
    noteTagsMap: Map<Long, List<Tag>> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // The back arrow (and the system back gesture) return to the notes list
    // instead of dropping the user on the launcher.
    BackHandler { onBack() }

    var exportFormat by remember { mutableStateOf("md") } // "md" or "txt"
    var isExporting by remember { mutableStateOf(false) }
    var exportSuccessMessage by remember { mutableStateOf<String?>(null) }
    var exportFailed by remember { mutableStateOf(false) }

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

    val untaggedNotesCount = remember(notes, noteTagsMap) {
        notes.count { note -> noteTagsMap[note.id].isNullOrEmpty() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
            .statusBarsPadding()
            .testTag("data_screen"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp)
    ) {
        // Back arrow
        item {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .offset(x = (-10).dp)
                    .size(44.dp)
                    .testTag("data_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CharcoalPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Title + subtitle
        item {
            Text(
                text = "Backup & Restore",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalPrimary,
                letterSpacing = (-0.6).sp,
                modifier = Modifier.testTag("data_page_title")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Keep your notes safe. Back up anytime, restore when needed.",
                fontSize = 14.sp,
                color = CharcoalSecondary,
                lineHeight = 20.sp
            )
        }

        // Counters, separated by hairline columns
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 30.dp),
                verticalAlignment = Alignment.Top
            ) {
                StatColumn(
                    label = "Notes",
                    value = notes.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatDivider()
                StatColumn(
                    label = "Tags",
                    value = tags.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatDivider()
                StatColumn(
                    label = "Untagged",
                    value = untaggedNotesCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Export section
        item {
            Column(modifier = Modifier.padding(top = 40.dp)) {
                SectionHeading(
                    icon = Icons.Outlined.Download,
                    title = "Export Notes Archive",
                    subtitle = "Choose a file format and export your notes, tags and tasks as a single archive."
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "File Format",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = CharcoalSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FormatPill(
                        title = "Markdown (.md)",
                        isSelected = exportFormat == "md",
                        onClick = { exportFormat = "md" },
                        modifier = Modifier.weight(1f)
                    )
                    FormatPill(
                        title = "Plain Text (.txt)",
                        isSelected = exportFormat == "txt",
                        onClick = { exportFormat = "txt" },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                val canExport = !isExporting && notes.isNotEmpty()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(if (canExport) CocoaBrown else CocoaBrown.copy(alpha = 0.4f))
                        .clickable(enabled = canExport) {
                            coroutineScope.launch {
                                isExporting = true
                                exportSuccessMessage = null
                                val outcome = exportArchive(
                                    context = context,
                                    notes = notes,
                                    tags = tags,
                                    tasks = tasks,
                                    noteTagsMap = noteTagsMap,
                                    format = exportFormat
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
                        .testTag("export_zip_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isExporting) "Generating Archive..." else "Export ZIP",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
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

        // Divider between the two halves of the page
        item {
            HorizontalDivider(
                modifier = Modifier.padding(top = 32.dp, bottom = 30.dp),
                thickness = 1.dp,
                color = DividerColor
            )
        }

        // Restore section
        item {
            SectionHeading(
                icon = Icons.Outlined.UploadFile,
                title = "Restore From Backup",
                subtitle = "Bring back an archive exported from this app. Notes, tags and tasks come back exactly as they were."
            )

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dashedRoundedBorder(
                        color = CharcoalTertiary.copy(alpha = 0.55f),
                        cornerRadius = 16.dp
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isParsing && !isRestoring) {
                        filePicker.launch(arrayOf("*/*"))
                    }
                    .padding(vertical = 30.dp)
                    .testTag("choose_backup_file"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = null,
                    tint = CharcoalSecondary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isParsing) "Reading file..." else "Choose backup file",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = CharcoalPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = ".zip  ·  .md  ·  .txt",
                    fontSize = 12.sp,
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
                        .height(54.dp)
                        .clip(RoundedCornerShape(27.dp))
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
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRestoring) "Restoring..." else "Restore Data",
                        fontSize = 16.sp,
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
private fun StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 4.dp)) {
        Text(
            text = value,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = CharcoalPrimary,
            letterSpacing = (-0.5).sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = CharcoalSecondary,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .padding(top = 2.dp)
            .width(1.dp)
            .height(46.dp)
            .background(DividerColor)
    )
}

@Composable
private fun SectionHeading(icon: ImageVector, title: String, subtitle: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CocoaBrown,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(26.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 14.sp,
                color = CharcoalSecondary,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun FormatPill(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (isSelected) CocoaBrown else Color(0xFFF3F0EA))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Description,
            contentDescription = null,
            tint = if (isSelected) Color.White else CharcoalSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) Color.White else CharcoalPrimary,
            maxLines = 1
        )
        if (isSelected) {
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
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

/**
 * Builds the archive in the cache directory, then copies it into the public
 * Downloads folder so it is visible in any file manager.
 */
private suspend fun exportArchive(
    context: Context,
    notes: List<Note>,
    tags: List<Tag>,
    tasks: List<Task>,
    noteTagsMap: Map<Long, List<Tag>>,
    format: String
): ExportOutcome? = withContext(Dispatchers.IO) {
    try {
        val stamp = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val zipName = "Fragment_$stamp.zip"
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

                    zos.putNextEntry(ZipEntry("Fragment/$stamp/$folder/$uniqueName$ext"))
                    zos.write(payload)
                    zos.closeEntry()
                }
            }

            // The manifest is what makes a restore lossless: it carries ids,
            // pinned state, ordering and the task list, none of which survive in
            // the per-note documents alone.
            val manifest = BackupArchive.buildManifest(notes, noteTagsMap, tags, tasks)
            zos.putNextEntry(ZipEntry("Fragment/$stamp/${BackupArchive.MANIFEST_FILE}"))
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
