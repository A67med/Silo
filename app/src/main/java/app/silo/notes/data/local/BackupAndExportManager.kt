package app.silo.notes.data.local

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import app.silo.notes.BuildConfig
import app.silo.notes.data.dao.SiloDao
import app.silo.notes.data.database.SiloDatabase
import app.silo.notes.data.entities.FolderEntity
import app.silo.notes.data.entities.ImageAttachmentEntity
import app.silo.notes.data.entities.NoteBlockEntity
import app.silo.notes.data.entities.NoteEntity
import app.silo.notes.data.entities.NoteSearchFtsEntity
import app.silo.notes.data.entities.NoteTagCrossRef
import app.silo.notes.data.entities.TagEntity
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.domain.model.NoteBlock
import app.silo.notes.domain.model.NoteDetail
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupManifest(
    val archiveType: String = ARCHIVE_TYPE,
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val createdAt: Long,
    val databaseSha256: String,
    val notesCount: Int,
    val foldersCount: Int,
    val tagsCount: Int,
    val attachmentsCount: Int
) {
    companion object {
        const val ARCHIVE_TYPE = "silo_local_backup"
        const val CURRENT_FORMAT_VERSION = 1
    }
}

@Serializable
data class BackupFolderRecord(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val colorKey: String = "sage",
    val iconKey: String = "folder",
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupTagRecord(
    val id: String,
    val name: String,
    val colorKey: String = "sage",
    val createdAt: Long
)

@Serializable
data class BackupNoteTagRecord(
    val noteId: String,
    val tagId: String
)

@Serializable
data class BackupAttachmentRecord(
    val id: String,
    val relativePath: String,
    val thumbnailPath: String? = null,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val originalName: String? = null,
    val createdAt: Long
)

@Serializable
data class BackupBlockRecord(
    val id: String,
    val noteId: String,
    val type: String,
    val position: Int,
    val plainText: String,
    val payloadJson: String,
    val attachmentId: String? = null,
    val updatedAt: Long
)

@Serializable
data class BackupNoteRecord(
    val id: String,
    val title: String,
    val folderId: String? = null,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val isLocked: Boolean = false,
    val trashedAt: Long? = null,
    val previewText: String = "",
    val coverAttachmentId: String? = null,
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupDatabaseSnapshot(
    val formatVersion: Int = BackupManifest.CURRENT_FORMAT_VERSION,
    val folders: List<BackupFolderRecord>,
    val tags: List<BackupTagRecord>,
    val attachments: List<BackupAttachmentRecord>,
    val notes: List<BackupNoteRecord>,
    val blocks: List<BackupBlockRecord>,
    val noteTags: List<BackupNoteTagRecord>
)

enum class BackupRestoreMode {
    MERGE,
    REPLACE
}

data class ValidatedBackupPreview(
    val sourceUri: Uri,
    val manifest: BackupManifest
)

@Singleton
class BackupAndExportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SiloDatabase,
    private val dao: SiloDao,
    private val attachmentStorage: AttachmentStorageManager,
    private val json: Json
) {
    // --- Note Export Renderers (Pure & Unit-Testable) ---

    fun renderMarkdown(detail: NoteDetail, imagePathPrefix: String = "images"): String = buildString {
        if (detail.note.title.isNotBlank()) {
            append("# ").append(detail.note.title.trim()).append("\n\n")
        }
        if (detail.note.tags.isNotEmpty()) {
            append(detail.note.tags.joinToString(" ") { "#${it.name}" }).append("\n\n")
        }

        var numberedIndex = 0
        for (block in detail.blocks.sortedBy { it.position }) {
            if (block.type == BlockType.NUMBERED_LIST) numberedIndex++ else numberedIndex = 0
            val formattedText = renderInlineMarkdown(block.text, block.spans)

            when (block.type) {
                BlockType.HEADING_1 -> append("# ").append(formattedText).append("\n\n")
                BlockType.HEADING_2 -> append("## ").append(formattedText).append("\n\n")
                BlockType.HEADING_3 -> append("### ").append(formattedText).append("\n\n")
                BlockType.BODY -> append(formattedText).append("\n\n")
                BlockType.CAPTION -> append("_").append(block.text).append("_\n\n")
                BlockType.CHECKLIST -> {
                    val mark = if (block.isChecked) "x" else " "
                    append("- [").append(mark).append("] ").append(formattedText).append("\n")
                }
                BlockType.BULLET_LIST -> append("- ").append(formattedText).append("\n")
                BlockType.NUMBERED_LIST -> append(numberedIndex).append(". ").append(formattedText).append("\n")
                BlockType.QUOTE -> {
                    block.text.lines().forEach { line ->
                        append("> ").append(line).append("\n")
                    }
                    append("\n")
                }
                BlockType.CALLOUT -> {
                    append("> [!NOTE]\n")
                    block.text.lines().forEach { line ->
                        append("> ").append(line).append("\n")
                    }
                    append("\n")
                }
                BlockType.CODE_BLOCK -> {
                    append("```\n").append(block.text).append("\n```\n\n")
                }
                BlockType.DIVIDER -> append("\n---\n\n")
                BlockType.IMAGE -> {
                    val attachment = block.attachmentId?.let { detail.attachments[it] }
                    val fileName = attachment?.relativePath?.substringAfterLast('/') ?: "${block.attachmentId ?: "image"}.jpg"
                    val alt = block.text.ifBlank { attachment?.originalName ?: "Image" }
                    append("![").append(alt).append("](").append(imagePathPrefix).append("/").append(fileName).append(")\n")
                    if (block.text.isNotBlank()) {
                        append("*").append(block.text).append("*\n")
                    }
                    append("\n")
                }
            }
        }
    }.trimEnd() + "\n"

    fun renderPlainText(detail: NoteDetail): String = buildString {
        if (detail.note.title.isNotBlank()) {
            append(detail.note.title.trim()).append("\n")
            append("=".repeat(detail.note.title.trim().length.coerceIn(4, 40))).append("\n\n")
        }
        var numberedIndex = 0
        for (block in detail.blocks.sortedBy { it.position }) {
            if (block.type == BlockType.NUMBERED_LIST) numberedIndex++ else numberedIndex = 0
            when (block.type) {
                BlockType.CHECKLIST -> {
                    val box = if (block.isChecked) "[x] " else "[ ] "
                    append(box).append(block.text).append("\n")
                }
                BlockType.BULLET_LIST -> append("• ").append(block.text).append("\n")
                BlockType.NUMBERED_LIST -> append(numberedIndex).append(". ").append(block.text).append("\n")
                BlockType.QUOTE -> append("“").append(block.text).append("”\n\n")
                BlockType.CALLOUT -> append("[Note] ").append(block.text).append("\n\n")
                BlockType.CODE_BLOCK -> append("```\n").append(block.text).append("\n```\n\n")
                BlockType.DIVIDER -> append("--------------------\n\n")
                BlockType.IMAGE -> {
                    if (block.text.isNotBlank()) append("[Image: ").append(block.text).append("]\n\n")
                    else append("[Image]\n\n")
                }
                else -> append(block.text).append("\n\n")
            }
        }
    }.trimEnd() + "\n"

    private fun renderInlineMarkdown(text: String, spans: List<InlineSpan>): String {
        if (text.isEmpty() || spans.isEmpty()) return text
        val opens = HashMap<Int, MutableList<InlineStyle>>()
        val closes = HashMap<Int, MutableList<InlineStyle>>()
        for (span in spans) {
            val s = span.start.coerceIn(0, text.length)
            val e = span.end.coerceIn(0, text.length)
            if (s < e) {
                opens.getOrPut(s) { mutableListOf() }.add(span.style)
                closes.getOrPut(e) { mutableListOf() }.add(span.style)
            }
        }
        return buildString(text.length + spans.size * 4) {
            for (i in 0..text.length) {
                closes[i]?.asReversed()?.forEach { append(styleMarker(it)) }
                opens[i]?.forEach { append(styleMarker(it)) }
                if (i < text.length) append(text[i])
            }
        }
    }

    private fun styleMarker(style: InlineStyle): String = when (style) {
        InlineStyle.BOLD -> "**"
        InlineStyle.ITALIC -> "*"
        InlineStyle.UNDERLINE -> "<u>"
        InlineStyle.STRIKETHROUGH -> "~~"
        InlineStyle.CODE -> "`"
        InlineStyle.HIGHLIGHT -> "=="
        InlineStyle.LINK -> ""
    }

    /**
     * Parses raw Markdown or plain text into a title and structured [NoteBlock] list for local import.
     */
    fun parseMarkdownDocument(rawText: String, fallbackTitle: String = ""): Pair<String, List<NoteBlock>> {
        val lines = rawText.replace("\r\n", "\n").lines()
        var title = fallbackTitle
        val blocks = ArrayList<NoteBlock>()
        var inCodeFence = false
        val codeBuffer = StringBuilder()

        fun addBlock(type: BlockType, text: String = "", checked: Boolean = false) {
            blocks.add(
                NoteBlock(
                    id = java.util.UUID.randomUUID().toString(),
                    noteId = "",
                    type = type,
                    position = blocks.size,
                    text = text,
                    isChecked = checked
                )
            )
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trimStart()
            if (trimmed.startsWith("```")) {
                if (inCodeFence) {
                    addBlock(BlockType.CODE_BLOCK, codeBuffer.toString().trimEnd('\n'))
                    codeBuffer.clear()
                    inCodeFence = false
                } else {
                    inCodeFence = true
                }
                continue
            }
            if (inCodeFence) {
                if (codeBuffer.isNotEmpty()) codeBuffer.append('\n')
                codeBuffer.append(rawLine)
                continue
            }

            if (trimmed.isEmpty()) continue
            if (title.isBlank() && trimmed.startsWith("# ")) {
                title = trimmed.drop(2).trim()
                continue
            }

            when {
                trimmed == "---" || trimmed == "***" -> addBlock(BlockType.DIVIDER)
                trimmed.startsWith("- [x] ", ignoreCase = true) -> addBlock(BlockType.CHECKLIST, trimmed.drop(6), checked = true)
                trimmed.startsWith("- [ ] ") -> addBlock(BlockType.CHECKLIST, trimmed.drop(6), checked = false)
                trimmed.startsWith("### ") -> addBlock(BlockType.HEADING_3, trimmed.drop(4))
                trimmed.startsWith("## ") -> addBlock(BlockType.HEADING_2, trimmed.drop(3))
                trimmed.startsWith("# ") -> addBlock(BlockType.HEADING_1, trimmed.drop(2))
                trimmed.startsWith("> ") -> addBlock(BlockType.QUOTE, trimmed.drop(2))
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> addBlock(BlockType.BULLET_LIST, trimmed.drop(2))
                Regex("^\\d+\\.\\s+").containsMatchIn(trimmed) -> addBlock(
                    BlockType.NUMBERED_LIST,
                    trimmed.replaceFirst(Regex("^\\d+\\.\\s+"), "")
                )
                else -> addBlock(BlockType.BODY, rawLine)
            }
        }
        if (inCodeFence && codeBuffer.isNotEmpty()) {
            addBlock(BlockType.CODE_BLOCK, codeBuffer.toString().trimEnd('\n'))
        }
        if (blocks.isEmpty()) {
            addBlock(BlockType.BODY, "")
        }
        return title to blocks
    }

    suspend fun readMarkdownFromUri(sourceUri: Uri, fallbackTitle: String = ""): Result<Pair<String, List<NoteBlock>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(sourceUri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: error("Cannot read selected file")
                parseMarkdownDocument(text, fallbackTitle)
            }
        }

    // --- Single Note SAF Exports ---

    suspend fun exportNoteMarkdown(detail: NoteDetail, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val md = renderMarkdown(detail)
                context.contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                    out.write(md.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open selected destination")
            }
        }

    suspend fun exportNotePlainText(detail: NoteDetail, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val txt = renderPlainText(detail)
                context.contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                    out.write(txt.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open selected destination")
            }
        }

    suspend fun exportNoteBundleZip(detail: NoteDetail, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val md = renderMarkdown(detail, imagePathPrefix = "images")
                context.contentResolver.openOutputStream(destinationUri, "w")?.use { rawOut ->
                    ZipOutputStream(rawOut.buffered()).use { zip ->
                        zip.putNextEntry(ZipEntry("note.md"))
                        zip.write(md.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()

                        detail.attachments.values.forEach { attachment ->
                            val file = attachmentStorage.resolveFile(attachment.relativePath)
                            if (file.exists()) {
                                val fileName = attachment.relativePath.substringAfterLast('/')
                                zip.putNextEntry(ZipEntry("images/$fileName"))
                                file.inputStream().use { it.copyTo(zip) }
                                zip.closeEntry()
                            }
                        }
                    }
                } ?: error("Cannot open selected destination")
            }
        }

    // --- Full Local Backup & Validated Restore ---

    suspend fun createFullBackup(destinationUri: Uri): Result<BackupManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snapshot = database.withTransaction {
                    BackupDatabaseSnapshot(
                        folders = dao.getAllFolders().map {
                            BackupFolderRecord(it.id, it.name, it.parentId, it.colorKey, it.iconKey, it.sortOrder, it.createdAt, it.updatedAt)
                        },
                        tags = dao.getAllTags().map {
                            BackupTagRecord(it.id, it.name, it.colorKey, it.createdAt)
                        },
                        attachments = dao.getAllAttachments().map {
                            BackupAttachmentRecord(it.id, it.relativePath, it.thumbnailPath, it.mimeType, it.width, it.height, it.sizeBytes, it.originalName, it.createdAt)
                        },
                        notes = dao.getAllNotesRaw().map {
                            BackupNoteRecord(
                                id = it.id,
                                title = it.title,
                                folderId = it.folderId,
                                isPinned = it.isPinned,
                                isFavorite = it.isFavorite,
                                isArchived = it.isArchived,
                                isTrashed = it.isTrashed,
                                isLocked = it.isLocked,
                                trashedAt = it.trashedAt,
                                previewText = it.previewText,
                                coverAttachmentId = it.coverAttachmentId,
                                wordCount = it.wordCount,
                                charCount = it.charCount,
                                createdAt = it.createdAt,
                                updatedAt = it.updatedAt
                            )
                        },
                        blocks = dao.getAllBlocksRaw().map {
                            BackupBlockRecord(it.id, it.noteId, it.type, it.position, it.plainText, it.payloadJson, it.attachmentId, it.updatedAt)
                        },
                        noteTags = dao.getAllNoteTagsRaw().map {
                            BackupNoteTagRecord(it.noteId, it.tagId)
                        }
                    )
                }

                val dbJsonBytes = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
                val sha256 = sha256Hex(dbJsonBytes)
                val manifest = BackupManifest(
                    createdAt = System.currentTimeMillis(),
                    databaseSha256 = sha256,
                    notesCount = snapshot.notes.size,
                    foldersCount = snapshot.folders.size,
                    tagsCount = snapshot.tags.size,
                    attachmentsCount = snapshot.attachments.size
                )
                val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)

                context.contentResolver.openOutputStream(destinationUri, "w")?.use { rawOut ->
                    ZipOutputStream(rawOut.buffered()).use { zip ->
                        zip.putNextEntry(ZipEntry(ENTRY_MANIFEST))
                        zip.write(manifestBytes)
                        zip.closeEntry()

                        zip.putNextEntry(ZipEntry(ENTRY_DATABASE))
                        zip.write(dbJsonBytes)
                        zip.closeEntry()

                        val writtenPaths = HashSet<String>()
                        snapshot.attachments.forEach { att ->
                            listOfNotNull(att.relativePath, att.thumbnailPath).forEach { relPath ->
                                val safeRel = sanitizeRelativeArchivePath(relPath)
                                if (safeRel != null && writtenPaths.add(safeRel)) {
                                    val file = attachmentStorage.resolveFile(safeRel)
                                    if (file.exists()) {
                                        zip.putNextEntry(ZipEntry("media/$safeRel"))
                                        file.inputStream().use { it.copyTo(zip) }
                                        zip.closeEntry()
                                    }
                                }
                            }
                        }
                    }
                } ?: error("Cannot open destination URI")

                manifest
            }
        }

    /**
     * Strictly validates a backup archive's manifest, format version, SHA-256 checksum, and JSON
     * schema integrity BEFORE modifying any local user data.
     */
    suspend fun validateBackup(sourceUri: Uri): Result<ValidatedBackupPreview> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (manifest, _) = readAndVerifyArchive(sourceUri, extractMediaToTemp = null)
                ValidatedBackupPreview(sourceUri = sourceUri, manifest = manifest)
            }
        }

    suspend fun restoreBackup(sourceUri: Uri, mode: BackupRestoreMode): Result<BackupManifest> =
        withContext(Dispatchers.IO) {
            val stagingDir = File(context.cacheDir, "restore_staging_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                runCatching {
                    val (manifest, snapshot) = readAndVerifyArchive(sourceUri, extractMediaToTemp = stagingDir)

                    // Copy staged media files into app-private filesDir before committing DB rows
                    stagingDir.walkTopDown().filter { it.isFile }.forEach { stagedFile ->
                        val relPath = stagedFile.relativeTo(stagingDir).invariantSeparatorsPath
                        val safeRel = sanitizeRelativeArchivePath(relPath) ?: return@forEach
                        val dest = attachmentStorage.resolveFile(safeRel)
                        dest.parentFile?.mkdirs()
                        if (mode == BackupRestoreMode.REPLACE || !dest.exists()) {
                            stagedFile.copyTo(dest, overwrite = true)
                        }
                    }

                    database.withTransaction {
                        if (mode == BackupRestoreMode.REPLACE) {
                            dao.clearAllFtsEntries()
                            dao.clearAllNoteTags()
                            dao.clearAllBlocks()
                            dao.clearAllNotes()
                            dao.clearAllTags()
                            dao.clearAllFolders()
                            dao.clearAllAttachments()
                        }

                        // Insert folders in topological parent-first order so self-FK constraints always hold
                        val orderedFolders = orderFoldersParentFirst(snapshot.folders)
                        dao.insertFolders(
                            orderedFolders.map {
                                FolderEntity(it.id, it.name, it.parentId, it.colorKey, it.iconKey, it.sortOrder, it.createdAt, it.updatedAt)
                            }
                        )

                        // Handle potential tag-name uniqueness collisions on MERGE gracefully
                        val existingTagsByName = dao.getAllTags().associateBy { it.name.lowercase() }
                        val tagIdRemap = HashMap<String, String>()
                        val tagsToInsert = ArrayList<TagEntity>()
                        for (tag in snapshot.tags) {
                            val match = existingTagsByName[tag.name.lowercase()]
                            if (match != null && match.id != tag.id) {
                                tagIdRemap[tag.id] = match.id
                            } else {
                                tagIdRemap[tag.id] = tag.id
                                tagsToInsert.add(TagEntity(tag.id, tag.name, tag.colorKey, tag.createdAt))
                            }
                        }
                        if (tagsToInsert.isNotEmpty()) {
                            dao.insertTags(tagsToInsert)
                        }

                        if (snapshot.attachments.isNotEmpty()) {
                            dao.insertAttachments(
                                snapshot.attachments.map {
                                    ImageAttachmentEntity(it.id, it.relativePath, it.thumbnailPath, it.mimeType, it.width, it.height, it.sizeBytes, it.originalName, it.createdAt)
                                }
                            )
                        }

                        if (snapshot.notes.isNotEmpty()) {
                            dao.insertNotes(
                                snapshot.notes.map {
                                    NoteEntity(
                                        id = it.id,
                                        title = it.title,
                                        folderId = it.folderId,
                                        isPinned = it.isPinned,
                                        isFavorite = it.isFavorite,
                                        isArchived = it.isArchived,
                                        isTrashed = it.isTrashed,
                                        isLocked = it.isLocked,
                                        trashedAt = it.trashedAt,
                                        previewText = it.previewText,
                                        coverAttachmentId = it.coverAttachmentId,
                                        wordCount = it.wordCount,
                                        charCount = it.charCount,
                                        createdAt = it.createdAt,
                                        updatedAt = it.updatedAt
                                    )
                                }
                            )
                        }

                        snapshot.notes.forEach { dao.deleteAllBlocksForNote(it.id) }
                        if (snapshot.blocks.isNotEmpty()) {
                            dao.upsertBlocks(
                                snapshot.blocks.map {
                                    NoteBlockEntity(it.id, it.noteId, it.type, it.position, it.plainText, it.payloadJson, it.attachmentId, it.updatedAt)
                                }
                            )
                        }

                        snapshot.notes.forEach { dao.clearTagsForNote(it.id) }
                        val remappedRefs = snapshot.noteTags.map {
                            NoteTagCrossRef(noteId = it.noteId, tagId = tagIdRemap[it.tagId] ?: it.tagId)
                        }.distinct()
                        if (remappedRefs.isNotEmpty()) {
                            dao.insertNoteTags(remappedRefs)
                        }

                        // Rebuild FTS index across all current notes for guaranteed search consistency
                        dao.clearAllFtsEntries()
                        val allFoldersMap = dao.getAllFolders().associateBy { it.id }
                        val allTagsMap = dao.getAllTags().associateBy { it.id }
                        val tagsByNote = dao.getAllNoteTagsRaw().groupBy { it.noteId }
                        val blocksByNote = dao.getAllBlocksRaw().groupBy { it.noteId }
                        val ftsRows = dao.getAllNotesRaw().map { note ->
                            val blocksText = blocksByNote[note.id].orEmpty()
                                .sortedBy { it.position }
                                .map { it.plainText.trim() }
                                .filter { it.isNotEmpty() }
                                .joinToString("\n")
                            val tagsText = tagsByNote[note.id].orEmpty()
                                .mapNotNull { allTagsMap[it.tagId]?.name }
                                .joinToString(" ")
                            val folderName = note.folderId?.let { allFoldersMap[it]?.name }.orEmpty()
                            NoteSearchFtsEntity(
                                noteId = note.id,
                                title = note.title,
                                blocksText = blocksText,
                                tagsText = tagsText,
                                folderName = folderName
                            )
                        }
                        if (ftsRows.isNotEmpty()) {
                            dao.insertFtsEntries(ftsRows)
                        }
                    }

                    if (mode == BackupRestoreMode.REPLACE) {
                        val activePaths = dao.getAllAttachments().flatMapTo(HashSet()) {
                            listOfNotNull(it.relativePath, it.thumbnailPath)
                        }
                        attachmentStorage.sweepUnlistedDiskFiles(activePaths)
                    }

                    manifest
                }
            } finally {
                stagingDir.deleteRecursively()
            }
        }

    private fun readAndVerifyArchive(
        sourceUri: Uri,
        extractMediaToTemp: File?
    ): Pair<BackupManifest, BackupDatabaseSnapshot> {
        var manifestBytes: ByteArray? = null
        var dbBytes: ByteArray? = null

        context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
            ZipInputStream(rawIn.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        when {
                            entry.name == ENTRY_MANIFEST -> {
                                manifestBytes = readBoundedBytes(zip, MAX_JSON_BYTES)
                            }
                            entry.name == ENTRY_DATABASE -> {
                                dbBytes = readBoundedBytes(zip, MAX_JSON_BYTES)
                            }
                            entry.name.startsWith("media/") && extractMediaToTemp != null -> {
                                val rel = sanitizeRelativeArchivePath(entry.name.removePrefix("media/"))
                                if (rel != null) {
                                    val outFile = File(extractMediaToTemp, rel)
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { out -> zip.copyTo(out) }
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Cannot read selected backup file")

        val rawManifest = manifestBytes ?: error("Missing manifest.json in backup archive")
        val rawDb = dbBytes ?: error("Missing database.json in backup archive")

        val manifest = json.decodeFromString<BackupManifest>(rawManifest.toString(Charsets.UTF_8))
        require(manifest.archiveType == BackupManifest.ARCHIVE_TYPE) {
            "Unrecognized archive type"
        }
        require(manifest.formatVersion in 1..BackupManifest.CURRENT_FORMAT_VERSION) {
            "Unsupported backup format version (${manifest.formatVersion})"
        }

        val actualSha = sha256Hex(rawDb)
        require(actualSha.equals(manifest.databaseSha256, ignoreCase = true)) {
            "Backup checksum mismatch"
        }

        val snapshot = json.decodeFromString<BackupDatabaseSnapshot>(rawDb.toString(Charsets.UTF_8))
        require(snapshot.notes.size == manifest.notesCount) {
            "Backup note count mismatch"
        }
        return manifest to snapshot
    }

    private fun orderFoldersParentFirst(folders: List<BackupFolderRecord>): List<BackupFolderRecord> {
        val byId = folders.associateBy { it.id }
        val ordered = ArrayList<BackupFolderRecord>(folders.size)
        val visited = HashSet<String>()

        fun visit(folder: BackupFolderRecord, stack: MutableSet<String>) {
            if (folder.id in visited) return
            if (!stack.add(folder.id)) return // Guard against corrupted cyclic external JSON
            val parent = folder.parentId?.let { byId[it] }
            if (parent != null && parent.id !in stack) {
                visit(parent, stack)
            }
            stack.remove(folder.id)
            if (visited.add(folder.id)) {
                val safeParent = folder.parentId?.takeIf { it in visited && it != folder.id }
                ordered.add(folder.copy(parentId = safeParent))
            }
        }

        folders.forEach { visit(it, HashSet()) }
        return ordered
    }

    /**
     * Prevents Zip-Slip path traversal by strictly restricting extracted paths to
     * `attachments/<file>` or `thumbnails/<file>`.
     */
    internal fun sanitizeRelativeArchivePath(raw: String): String? {
        val normalized = raw.replace('\\', '/').trimStart('/')
        if (normalized.contains("..")) return null
        val parts = normalized.split('/')
        if (parts.size != 2) return null
        val dir = parts[0]
        val fileName = parts[1]
        if (dir != AttachmentStorageManager.ATTACHMENTS_FOLDER && dir != AttachmentStorageManager.THUMBNAILS_FOLDER) {
            return null
        }
        if (fileName.isBlank() || fileName.startsWith(".")) return null
        return "$dir/$fileName"
    }

    private fun readBoundedBytes(input: ZipInputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(chunk)
            if (read <= 0) break
            total += read
            require(total <= maxBytes) { "Archive entry exceeds safe size limit" }
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    companion object {
        private const val ENTRY_MANIFEST = "manifest.json"
        private const val ENTRY_DATABASE = "database.json"
        private const val MAX_JSON_BYTES = 64 * 1024 * 1024
    }
}
