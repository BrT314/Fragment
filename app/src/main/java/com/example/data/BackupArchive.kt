package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * One note restored from an archive, together with the tag names it carried in
 * the document header (or in its folder name, for archives without a manifest).
 */
data class RestoredNote(val note: Note, val tagNames: List<String>)

/**
 * Everything a single backup file can restore.
 *
 * [tasks] is null when the file simply has no task data (a plain-text archive):
 * those restores leave the existing tasks untouched. [replaceAll] is
 * false for a lone document, which is added instead of replacing the notebook.
 */
data class BackupPayload(
    val notes: List<RestoredNote>,
    val tags: List<Tag>,
    val tasks: List<Task>?,
    val replaceAll: Boolean,
    val sourceName: String,
    val projects: List<Project> = emptyList()
) {
    val noteCount: Int get() = notes.size
    val tagCount: Int get() = tags.size
    val taskCount: Int get() = tasks?.size ?: 0
    val hasTasks: Boolean get() = tasks != null
}

/**
 * Reads and writes the archive manifest, and falls back to parsing the exported
 * documents so archives produced by older releases can still be imported.
 */
object BackupArchive {

    /** Manifest sitting next to the exported folders inside the ZIP. */
    const val MANIFEST_FILE = "backup.json"

    private const val FORMAT_VERSION = 1
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    // region writing

    fun buildManifest(
        notes: List<Note>,
        noteTags: Map<Long, List<Tag>>,
        tags: List<Tag>,
        tasks: List<Task>,
        projects: List<Project> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", "Fragment")
        root.put("format", FORMAT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        val notesJson = JSONArray()
        notes.forEach { note ->
            val item = JSONObject()
            item.put("id", note.id)
            item.put("title", note.title)
            item.put("content", note.content)
            item.put("updatedAt", note.updatedAt)
            item.put("isPinned", note.isPinned)
            item.put("orderIndex", note.orderIndex)

            val tagNames = JSONArray()
            noteTags[note.id].orEmpty().forEach { tagNames.put(it.name) }
            item.put("tags", tagNames)

            notesJson.put(item)
        }
        root.put("notes", notesJson)

        val tagsJson = JSONArray()
        tags.forEach { tag ->
            val item = JSONObject()
            item.put("id", tag.id)
            item.put("name", tag.name)
            item.put("createdAt", tag.createdAt)
            item.put("orderIndex", tag.orderIndex)
            tagsJson.put(item)
        }
        root.put("tags", tagsJson)

        val tasksJson = JSONArray()
        tasks.forEach { task ->
            val item = JSONObject()
            item.put("id", task.id)
            item.put("title", task.title)
            item.put("isCompleted", task.isCompleted)
            item.put("dueDate", task.dueDate ?: JSONObject.NULL)
            item.put("dueTimestamp", task.dueTimestamp ?: JSONObject.NULL)
            item.put("reminderEnabled", task.reminderEnabled)
            item.put("reminderTimestamp", task.reminderTimestamp ?: JSONObject.NULL)
            item.put("notes", task.notes ?: JSONObject.NULL)
            item.put("createdAt", task.createdAt)
            item.put("completedAt", task.completedAt ?: JSONObject.NULL)
            item.put("orderIndex", task.orderIndex)
            item.put("projectId", task.projectId ?: JSONObject.NULL)

            val occurrences = JSONArray()
            task.occurrences.forEach { occurrence ->
                val entry = JSONObject()
                entry.put("id", occurrence.id)
                entry.put("timestamp", occurrence.timestamp)
                occurrences.put(entry)
            }
            item.put("occurrences", occurrences)

            tasksJson.put(item)
        }
        root.put("tasks", tasksJson)

        val projectsJson = JSONArray()
        projects.forEach { project ->
            val item = JSONObject()
            item.put("id", project.id)
            item.put("name", project.name)
            item.put("isCompleted", project.isCompleted)
            item.put("completedAt", project.completedAt ?: JSONObject.NULL)
            item.put("createdAt", project.createdAt)
            item.put("orderIndex", project.orderIndex)
            projectsJson.put(item)
        }
        root.put("projects", projectsJson)

        return root.toString(2)
    }

    // endregion

    // region reading

    /**
     * Parses a backup file. Returns null when the bytes are neither a ZIP
     * archive nor a readable Fragment document.
     */
    fun parse(bytes: ByteArray, sourceName: String): BackupPayload? {
        if (bytes.isEmpty()) return null
        return when {
            isZip(bytes) -> parseZip(bytes, sourceName)
            // Only plain-text documents are accepted; a legacy .md file has to
            // be renamed to .txt before it can be imported.
            sourceName.lowercase(Locale.US).endsWith(".txt") -> parseSingleDocument(bytes, sourceName)
            else -> null
        }
    }

    private fun isZip(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        return bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            (bytes[2] == 3.toByte() || bytes[2] == 5.toByte())
    }

    private fun parseZip(bytes: ByteArray, sourceName: String): BackupPayload? {
        var manifest: String? = null
        val documents = mutableListOf<Pair<String, String>>()

        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory) {
                        val lower = name.lowercase(Locale.US)
                        when {
                            lower.endsWith("/" + MANIFEST_FILE) || lower == MANIFEST_FILE -> {
                                manifest = zip.readBytes().toString(Charsets.UTF_8)
                            }
                            lower.endsWith(".txt") -> {
                                documents += name to zip.readBytes().toString(Charsets.UTF_8)
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }.getOrNull()

        manifest?.let { return parseManifest(it, sourceName) }
        if (documents.isEmpty()) return null

        // A note with several tags is written once per tag folder, so identical
        // documents are merged back together instead of imported repeatedly.
        val merged = LinkedHashMap<String, RestoredNote>()
        documents.forEach { (path, text) ->
            val folder = path.substringBeforeLast('/', "").substringAfterLast('/')
            val fallbackTitle = path.substringAfterLast('/').substringBeforeLast('.')
            val restored = parseDocument(text, fallbackTitle, folder) ?: return@forEach
            val key = buildString {
                append(restored.note.title)
                append('\u0000')
                append(restored.note.content)
                append('\u0000')
                append(restored.note.updatedAt)
            }
            val existing = merged[key]
            merged[key] = if (existing == null) {
                restored
            } else {
                existing.copy(tagNames = (existing.tagNames + restored.tagNames).distinct())
            }
        }

        if (merged.isEmpty()) return null
        return BackupPayload(
            notes = merged.values.toList(),
            tags = emptyList(),
            tasks = null,
            replaceAll = true,
            sourceName = sourceName
        )
    }

    private fun parseManifest(raw: String, sourceName: String): BackupPayload? = runCatching {
        val root = JSONObject(raw)
        val notes = mutableListOf<RestoredNote>()

        root.optJSONArray("notes")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val tagNames = mutableListOf<String>()
                item.optJSONArray("tags")?.let { tags ->
                    for (j in 0 until tags.length()) {
                        val name = tags.optString(j).trim()
                        if (name.isNotEmpty()) tagNames += name
                    }
                }
                notes += RestoredNote(
                    note = Note(
                        id = item.optLong("id", 0L),
                        title = item.optString("title", ""),
                        content = item.optString("content", ""),
                        updatedAt = item.optLong("updatedAt", System.currentTimeMillis()),
                        isPinned = item.optBoolean("isPinned", false),
                        orderIndex = item.optInt("orderIndex", 0)
                    ),
                    tagNames = tagNames.distinct()
                )
            }
        }

        val tags = mutableListOf<Tag>()
        root.optJSONArray("tags")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    tags += Tag(
                        id = item.optLong("id", 0L),
                        name = name,
                        createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                        orderIndex = item.optInt("orderIndex", 0)
                    )
                }
            }
        }

        val tasks = root.optJSONArray("tasks")?.let { array ->
            val list = mutableListOf<Task>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val occurrences = mutableListOf<ReminderOccurrence>()
                item.optJSONArray("occurrences")?.let { entries ->
                    for (j in 0 until entries.length()) {
                        val entry = entries.optJSONObject(j) ?: continue
                        occurrences += ReminderOccurrence(
                            id = entry.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                            timestamp = entry.optLong("timestamp", 0L)
                        )
                    }
                }
                list += Task(
                    id = item.optLong("id", 0L),
                    title = item.optString("title", ""),
                    isCompleted = item.optBoolean("isCompleted", false),
                    dueDate = if (item.isNull("dueDate")) null else item.optString("dueDate", "").ifBlank { null },
                    dueTimestamp = if (item.isNull("dueTimestamp")) null else item.optLong("dueTimestamp", 0L),
                    reminderEnabled = item.optBoolean("reminderEnabled", false),
                    reminderTimestamp = if (item.isNull("reminderTimestamp")) null else item.optLong("reminderTimestamp", 0L),
                    occurrences = occurrences,
                    notes = if (item.isNull("notes")) null else item.optString("notes", "").ifBlank { null },
                    createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                    completedAt = if (item.isNull("completedAt")) null else item.optLong("completedAt", 0L),
                    orderIndex = item.optInt("orderIndex", 0),
                    projectId = if (item.isNull("projectId")) null else item.optLong("projectId", 0L).takeIf { it != 0L }
                )
            }
            list
        }

        val projects = mutableListOf<Project>()
        root.optJSONArray("projects")?.let { array ->
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    projects += Project(
                        id = item.optLong("id", 0L),
                        name = name,
                        isCompleted = item.optBoolean("isCompleted", false),
                        completedAt = if (item.isNull("completedAt")) null else item.optLong("completedAt", 0L),
                        createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                        orderIndex = item.optInt("orderIndex", 0)
                    )
                }
            }
        }

        if (notes.isEmpty() && tags.isEmpty() && tasks.isNullOrEmpty() && projects.isEmpty()) return null
        BackupPayload(
            notes = notes,
            tags = tags,
            tasks = tasks,
            projects = projects,
            replaceAll = true,
            sourceName = sourceName
        )
    }.getOrNull()

    private fun parseSingleDocument(bytes: ByteArray, sourceName: String): BackupPayload? {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val fallbackTitle = sourceName.substringAfterLast('/').substringBeforeLast('.')
        val restored = parseDocument(text, fallbackTitle, null) ?: return null
        return BackupPayload(
            notes = listOf(restored),
            tags = emptyList(),
            tasks = null,
            replaceAll = false,
            sourceName = sourceName
        )
    }

    private fun parseDocument(raw: String, fallbackTitle: String, folderName: String?): RestoredNote? {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        if (text.isBlank()) return null

        val lines = text.split('\n')
        var title = ""
        var timeText = ""
        var tagText = ""
        var index = 0

        while (index < lines.size && index < 3) {
            val line = lines[index]
            when {
                line.startsWith("[标题]") -> title = line.substringAfter("[标题]").trim()
                line.startsWith("[时间]") -> timeText = line.substringAfter("[时间]").trim()
                line.startsWith("[标签]") -> tagText = line.substringAfter("[标签]").trim()
                else -> break
            }
            index++
        }

        if (index < lines.size && lines[index].trim().matches(Regex("-{3,}"))) {
            index++
        }

        val body = lines.drop(index).joinToString("\n").trim()
        if (body.isEmpty() && title.isEmpty()) return null

        val tagNames = tagText
            .split(' ')
            .map { it.removePrefix("#").trim() }
            .filter { it.isNotEmpty() && !it.equals("untagged", true) }
            .toMutableList()

        if (tagNames.isEmpty() && !folderName.isNullOrBlank() && !folderName.equals("Untagged", true)) {
            val folderTag = folderName.removePrefix("#").trim()
            if (folderTag.isNotEmpty()) tagNames += folderTag
        }

        val updatedAt = runCatching { timeFormat.parse(timeText)?.time }.getOrNull()
            ?: System.currentTimeMillis()

        val finalTitle = title.ifBlank { fallbackTitle.trim() }

        return RestoredNote(
            note = Note(
                id = 0,
                title = finalTitle,
                content = body,
                updatedAt = updatedAt,
                isPinned = false,
                orderIndex = 0
            ),
            tagNames = tagNames.distinct()
        )
    }

    // endregion
}
