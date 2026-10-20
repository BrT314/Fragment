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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BackupArchive
import com.example.data.BackupPayload
import com.example.data.Note
import com.example.data.Tag
import com.example.data.Task
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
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
    noteTagsMap: Map<Long, List<Tag>> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Header
        item {
            Text(
                text = "Backup & Restore",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalPrimary,
                letterSpacing = (-0.6).sp,
                modifier = Modifier.testTag("data_page_title")
            )
        }

        // Stats Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                StatCard(title = "Notes", value = notes.size.toString(), modifier = Modifier.weight(1f))
                StatCard(title = "Tags", value = tags.size.toString(), modifier = Modifier.weight(1f))
                StatCard(title = "Untagged", value = untaggedNotesCount.toString(), modifier = Modifier.weight(1f))
            }
        }

        // Main Export Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = AmberAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Export Notes Archive",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Format Selector
                    Text(
                        text = "File Format",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OptionButton(
                            title = "Markdown (.md)",
                            isSelected = exportFormat == "md",
                            onClick = { exportFormat = "md" },
                            modifier = Modifier.weight(1f)
                        )
                        OptionButton(
                            title = "Plain Text (.txt)",
                            isSelected = exportFormat == "txt",
                            onClick = { exportFormat = "txt" },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (exportSuccessMessage != null) {
                        val bannerBg = if (exportFailed) Color(0xFFFCEDEC) else Color(0xFFEEF8F1)
                        val bannerBorder = if (exportFailed) Color(0xFFF0CFCB) else Color(0xFFC5E8D2)
                        val bannerInk = if (exportFailed) Color(0xFF8C2F26) else Color(0xFF1F6E43)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(bannerBg)
                                .border(1.dp, bannerBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!exportFailed) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = bannerInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = exportSuccessMessage!!,
                                fontSize = 12.sp,
                                color = bannerInk
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val canExport = !isExporting && notes.isNotEmpty()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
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
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = if (canExport) CharcoalPrimary else CharcoalTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isExporting) "Generating Archive..." else "Export ZIP",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canExport) CharcoalPrimary else CharcoalTertiary
                        )
                    }
                }
            }
        }

        // Import card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = null,
                            tint = AmberAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Restore From Backup",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bring back an archive exported from this app. Notes, tags and tasks come back exactly as they were.",
                        fontSize = 12.sp,
                        color = CharcoalSecondary,
                        lineHeight = 17.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFAF8F5))
                            .border(1.dp, DividerColor, RoundedCornerShape(12.dp))
                            .clickable(enabled = !isParsing && !isRestoring) {
                                filePicker.launch(arrayOf("*/*"))
                            }
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = null,
                            tint = CharcoalSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isParsing) "Reading file..." else "Choose backup file",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = CharcoalPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ".zip  ·  .md  ·  .txt",
                            fontSize = 11.sp,
                            color = CharcoalSecondary
                        )
                    }

                    val pending = importPayload
                    if (pending != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = pending.sourceName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CharcoalPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = describeBackup(pending),
                            fontSize = 12.sp,
                            color = CharcoalSecondary,
                            lineHeight = 17.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CocoaBrown)
                                .clickable(enabled = !isRestoring) { showRestoreDialog = true }
                                .padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Restore,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isRestoring) "Restoring..." else "Restore Data",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }

                    if (importStatus != null) {
                        val bannerBg = if (importFailed) Color(0xFFFCEDEC) else Color(0xFFEEF8F1)
                        val bannerBorder = if (importFailed) Color(0xFFF0CFCB) else Color(0xFFC5E8D2)
                        val bannerInk = if (importFailed) Color(0xFF8C2F26) else Color(0xFF1F6E43)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(bannerBg)
                                .border(1.dp, bannerBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = importStatus!!,
                                fontSize = 12.sp,
                                color = bannerInk
                            )
                        }
                    }
                }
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

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = CharcoalPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DividerColor)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = CharcoalSecondary,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun OptionButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) CocoaBrown else Color(0xFFFAF8F5),
        border = BorderStroke(1.dp, if (isSelected) CocoaBrown else DividerColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) Color.White else CharcoalSecondary
            )
        }
    }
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
