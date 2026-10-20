package com.example.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Note
import com.example.data.Tag
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CharcoalPrimary
import com.example.ui.theme.CharcoalSecondary
import com.example.ui.theme.CharcoalTertiary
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
    noteTagsMap: Map<Long, List<Tag>> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var exportFormat by remember { mutableStateOf("md") } // "md" or "txt"
    val headerLang = "zh" // export headers stay in Chinese
    var isExporting by remember { mutableStateOf(false) }
    var exportSuccessMessage by remember { mutableStateOf<String?>(null) }

    val untaggedNotesCount = remember(notes, noteTagsMap) {
        notes.count { note -> noteTagsMap[note.id].isNullOrEmpty() }
    }

    val todayStr = remember {
        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
    }
    val rootFolderName = "Fragments_Export_$todayStr"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
            .statusBarsPadding()
            .testTag("data_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFEAE6DF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Archive,
                            contentDescription = null,
                            tint = CharcoalPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Backup & Restore",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalPrimary
                    )
                }
            }
        }

        // Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFF4F1EA))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = ".ZIP",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = CharcoalSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Format Selector
                    Text(
                        text = "File Format",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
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
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFEEF8F1))
                                .border(1.dp, Color(0xFFC5E8D2), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color(0xFF1F6E43),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = exportSuccessMessage!!,
                                fontSize = 12.sp,
                                color = Color(0xFF1F6E43)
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
                                    val file = exportNotesToZip(
                                        context = context,
                                        notes = notes,
                                        noteTagsMap = noteTagsMap,
                                        format = exportFormat,
                                        headerLang = headerLang,
                                        rootName = rootFolderName
                                    )
                                    isExporting = false
                                    if (file != null) {
                                        exportSuccessMessage = "Saved to Downloads: ${file.name}"
                                        shareExportFile(context, file)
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

    }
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
        color = if (isSelected) CharcoalPrimary else Color(0xFFFAF8F5),
        border = BorderStroke(1.dp, if (isSelected) CharcoalPrimary else DividerColor)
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

private fun buildNotePreviewContent(note: Note, tags: List<Tag>, headerLang: String): String {
    val titleTag = if (headerLang == "zh") "[标题]" else "[Title]"
    val timeTag = if (headerLang == "zh") "[时间]" else "[Date]"
    val tagsTag = if (headerLang == "zh") "[标签]" else "[Tags]"

    val title = note.title.ifBlank { if (headerLang == "zh") "无标题" else "Untitled" }
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.updatedAt))
    val tagStr = if (tags.isNotEmpty()) tags.joinToString(" ") { "#${it.name}" } else "#untagged"

    return "$titleTag $title\n$timeTag $time\n$tagsTag $tagStr\n\n${note.content}"
}

private suspend fun exportNotesToZip(
    context: Context,
    notes: List<Note>,
    noteTagsMap: Map<Long, List<Tag>>,
    format: String,
    headerLang: String,
    rootName: String
): File? = withContext(Dispatchers.IO) {
    try {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val zipFile = File(exportDir, "$rootName.zip")
        val zos = ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile)))

        val ext = if (format == "md") ".md" else ".txt"

        notes.forEach { note ->
            val noteTags = noteTagsMap[note.id] ?: emptyList()
            val content = buildNotePreviewContent(note, noteTags, headerLang)
            val baseName = sanitizeFileName(note.title, note.content, note.id)

            val targetFolders = if (noteTags.isEmpty()) {
                listOf("Untagged")
            } else {
                noteTags.map { it.name.replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), "_") }
            }

            targetFolders.forEach { folder ->
                val entryPath = "$rootName/$folder/$baseName$ext"
                try {
                    zos.putNextEntry(ZipEntry(entryPath))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                } catch (_: Exception) {}
            }
        }

        zos.close()
        zipFile
    } catch (e: Exception) {
        null
    }
}

private fun sanitizeFileName(title: String, content: String, fallbackId: Long): String {
    val raw = if (title.isNotBlank()) {
        title.trim()
    } else if (content.isNotBlank()) {
        content.trim().take(15).trim()
    } else {
        "Fragment_$fallbackId"
    }

    val sanitized = raw.replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), "_").trim()
    return sanitized.ifBlank { "Fragment_$fallbackId" }
}

private fun shareExportFile(context: Context, file: File) {
    try {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Export Fragments"))
    } catch (_: Exception) {
        // Fallback
    }
}
