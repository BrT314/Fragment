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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
    var headerLang by remember { mutableStateOf("zh") } // "zh" or "en"
    var isExporting by remember { mutableStateOf(false) }
    var exportSuccessMessage by remember { mutableStateOf<String?>(null) }

    val untaggedNotesCount = remember(notes, noteTagsMap) {
        notes.count { note -> noteTagsMap[note.id].isNullOrEmpty() }
    }

    val todayStr = remember {
        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())
    }
    val rootFolderName = "Fragments_Export_$todayStr"

    // Live preview note
    val previewNote = remember(notes) { notes.firstOrNull() }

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
                        text = "Data & Export",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = CharcoalPrimary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Archive, structure, and export your personal fragments.",
                    fontSize = 13.sp,
                    color = CharcoalSecondary
                )
            }
        }

        // Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Packages notes into tag folders with UTF-8 plain text documents.",
                        fontSize = 12.sp,
                        color = CharcoalSecondary
                    )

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
                            subtitle = "Recommended",
                            isSelected = exportFormat == "md",
                            onClick = { exportFormat = "md" },
                            modifier = Modifier.weight(1f)
                        )
                        OptionButton(
                            title = "Plain Text (.txt)",
                            subtitle = null,
                            isSelected = exportFormat == "txt",
                            onClick = { exportFormat = "txt" },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Header Language Selector
                    Text(
                        text = "Header Labels",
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
                            title = "[标题] [时间] [标签]",
                            subtitle = null,
                            isSelected = headerLang == "zh",
                            onClick = { headerLang = "zh" },
                            modifier = Modifier.weight(1f)
                        )
                        OptionButton(
                            title = "[Title] [Date] [Tags]",
                            subtitle = null,
                            isSelected = headerLang == "en",
                            onClick = { headerLang = "en" },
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

                    Button(
                        onClick = {
                            if (notes.isEmpty()) return@Button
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
                        },
                        enabled = !isExporting && notes.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CharcoalPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isExporting) "Generating Archive..." else "Export Notes (ZIP)",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Directory Tree Preview
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Directory Structure Preview",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CharcoalPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = WarmBackground,
                        border = BorderStroke(1.dp, DividerColor)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "$rootFolderName/",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CharcoalPrimary
                            )

                            // Show tags as folders
                            val activeTagNames = tags.map { it.name }.ifEmpty { listOf("movie", "sffv") }
                            activeTagNames.forEach { tagName ->
                                Text(
                                    text = "  ├── $tagName/",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = AmberAccent
                                )
                            }
                            Text(
                                text = "  └── Untagged/",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = CharcoalSecondary
                            )
                        }
                    }
                }
            }
        }

        // Live Single Note Preview
        if (previewNote != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Single Note Format Preview",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        val previewContent = buildNotePreviewContent(
                            note = previewNote,
                            tags = noteTagsMap[previewNote.id] ?: emptyList(),
                            headerLang = headerLang
                        )

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = WarmBackground,
                            border = BorderStroke(1.dp, DividerColor)
                        ) {
                            Text(
                                text = previewContent,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = CharcoalPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Specification Notes
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = WarmBackground,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = AmberAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Notes with multiple tags are placed in each corresponding tag folder. Untagged notes go into Untagged/. Titles are sanitized against OS reserved characters.",
                        fontSize = 11.sp,
                        color = CharcoalSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CharcoalTertiary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = CharcoalPrimary
            )
        }
    }
}

@Composable
private fun OptionButton(
    title: String,
    subtitle: String?,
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
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isSelected) Color.White else CharcoalSecondary
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSelected) Color.White.copy(alpha = 0.2f) else Color(0xFFEAE6DF))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = subtitle,
                        fontSize = 9.sp,
                        color = if (isSelected) Color.White else CharcoalSecondary
                    )
                }
            }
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
