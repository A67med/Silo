package app.silo.notes.data.repositories

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import app.silo.notes.core.FolderHierarchyValidator
import app.silo.notes.core.FormatUtils
import app.silo.notes.data.dao.SiloDao
import app.silo.notes.data.database.SiloDatabase
import app.silo.notes.data.entities.FolderEntity
import app.silo.notes.data.entities.ImageAttachmentEntity
import app.silo.notes.data.entities.NoteBlockEntity
import app.silo.notes.data.entities.NoteEntity
import app.silo.notes.data.entities.NoteSearchFtsEntity
import app.silo.notes.data.entities.NoteTagCrossRef
import app.silo.notes.data.entities.NoteWithRelations
import app.silo.notes.data.entities.TagEntity
import app.silo.notes.data.local.AttachmentStorageManager
import app.silo.notes.domain.model.BlockPayload
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.FolderDeleteStrategy
import app.silo.notes.domain.model.FolderNode
import app.silo.notes.domain.model.ImageAttachment
import app.silo.notes.domain.model.InlineSpanOps
import app.silo.notes.domain.model.NoteBlock
import app.silo.notes.domain.model.NoteDetail
import app.silo.notes.domain.model.NoteSummary
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.domain.model.SearchResultItem
import app.silo.notes.domain.model.SearchStatusFilter
import app.silo.notes.domain.model.StorageStats
import app.silo.notes.domain.model.Tag
import app.silo.notes.domain.repository.NotesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SiloNotesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SiloDatabase,
    private val dao: SiloDao,
    private val attachmentStorage: AttachmentStorageManager,
    private val json: Json
) : NotesRepository {

    override fun observeNotes(filter: NotesViewFilter): Flow<List<NoteSummary>> {
        val source = when (filter) {
            NotesViewFilter.ALL -> dao.observeActiveNotes()
            NotesViewFilter.FAVORITES -> dao.observeFavoriteNotes()
            NotesViewFilter.ARCHIVED -> dao.observeArchivedNotes()
            NotesViewFilter.TRASH -> dao.observeTrashedNotes()
        }
        return source.map { list -> list.map { it.toSummary() } }
    }

    override fun observeAllNotes(): Flow<List<NoteSummary>> =
        dao.observeAllNotesIncludingStatus().map { list -> list.map { it.toSummary() } }

    override fun observeNoteDetail(noteId: String): Flow<NoteDetail?> =
        combine(
            dao.observeNoteWithRelations(noteId),
            dao.observeBlocksForNote(noteId),
            dao.observeAllAttachments()
        ) { relation, blockEntities, allAttachments ->
            val noteRel = relation ?: return@combine null
            val attachmentMap = allAttachments.associate { it.id to it.toDomain() }
            val blocks = blockEntities.map { it.toDomain(json) }
            NoteDetail(
                note = noteRel.toSummary(),
                blocks = blocks,
                attachments = attachmentMap.filterKeys { id -> blocks.any { it.attachmentId == id } }
            )
        }

    override suspend fun getNoteDetail(noteId: String): NoteDetail? = withContext(Dispatchers.IO) {
        val relation = dao.getNoteWithRelations(noteId) ?: return@withContext null
        val blocks = dao.getBlocksForNote(noteId).map { it.toDomain(json) }
        val attachmentIds = blocks.mapNotNull { it.attachmentId }.distinct()
        val attachments = if (attachmentIds.isEmpty()) {
            emptyMap()
        } else {
            dao.getAttachmentsByIds(attachmentIds).associate { it.id to it.toDomain() }
        }
        NoteDetail(
            note = relation.toSummary(),
            blocks = blocks,
            attachments = attachments
        )
    }

    override suspend fun createNote(
        folderId: String?,
        initialTitle: String,
        initialBlocks: List<NoteBlock>?
    ): String = withContext(Dispatchers.IO + NonCancellable) {
        val now = System.currentTimeMillis()
        val noteId = UUID.randomUUID().toString()
        val validFolderId = folderId?.takeIf { dao.getFolderById(it) != null }

        val blocks = (initialBlocks?.takeIf { it.isNotEmpty() } ?: listOf(
            NoteBlock(
                id = UUID.randomUUID().toString(),
                noteId = noteId,
                type = BlockType.BODY,
                position = 0,
                text = "",
                updatedAt = now
            )
        )).mapIndexed { index, block ->
            block.copy(noteId = noteId, position = index, updatedAt = now)
        }

        val summaryMetrics = computeNoteMetrics(initialTitle, blocks)

        database.withTransaction {
            val entity = NoteEntity(
                id = noteId,
                title = initialTitle.trim(),
                folderId = validFolderId,
                isPinned = false,
                isFavorite = false,
                isArchived = false,
                isTrashed = false,
                trashedAt = null,
                previewText = summaryMetrics.preview,
                coverAttachmentId = summaryMetrics.coverAttachmentId,
                wordCount = summaryMetrics.wordCount,
                charCount = summaryMetrics.charCount,
                createdAt = now,
                updatedAt = now
            )
            dao.upsertNote(entity)
            dao.upsertBlocks(blocks.map { it.toEntity(json, now) })
            rebuildFtsForNote(noteId)
        }
        noteId
    }

    override suspend fun duplicateNote(sourceNoteId: String): String? =
        withContext(Dispatchers.IO + NonCancellable) {
            val detail = getNoteDetail(sourceNoteId) ?: return@withContext null
            val copyTitle = if (detail.note.title.isBlank()) "" else "${detail.note.title} (Copy)"
            val clonedBlocks = detail.blocks.map { block ->
                block.copy(id = UUID.randomUUID().toString(), noteId = "")
            }
            val newId = createNote(
                folderId = detail.note.folderId,
                initialTitle = copyTitle,
                initialBlocks = clonedBlocks
            )
            if (detail.note.tags.isNotEmpty()) {
                setNoteTags(newId, detail.note.tags.map { it.id })
            }
            newId
        }

    override suspend fun saveNoteGraph(
        noteId: String,
        title: String,
        blocks: List<NoteBlock>,
        touchUpdatedAt: Boolean
    ) = withContext(Dispatchers.IO + NonCancellable) {
        database.withTransaction {
            val existing = dao.getNoteEntity(noteId) ?: return@withTransaction
            val now = if (touchUpdatedAt) System.currentTimeMillis() else existing.updatedAt

            val normalizedBlocks = (blocks.takeIf { it.isNotEmpty() } ?: listOf(
                NoteBlock(
                    id = UUID.randomUUID().toString(),
                    noteId = noteId,
                    type = BlockType.BODY,
                    position = 0,
                    text = ""
                )
            )).mapIndexed { index, block ->
                val cleanSpans = InlineSpanOps.normalize(block.spans, block.text.length)
                block.copy(
                    noteId = noteId,
                    position = index,
                    spans = cleanSpans,
                    updatedAt = now
                )
            }

            val metrics = computeNoteMetrics(title, normalizedBlocks)
            val validCoverId = metrics.coverAttachmentId?.takeIf { dao.getAttachmentById(it) != null }

            dao.upsertNote(
                existing.copy(
                    title = title,
                    previewText = metrics.preview,
                    coverAttachmentId = validCoverId,
                    wordCount = metrics.wordCount,
                    charCount = metrics.charCount,
                    updatedAt = now
                )
            )

            val retainedIds = normalizedBlocks.map { it.id }
            dao.deleteBlocksNotIn(noteId, retainedIds)
            dao.upsertBlocks(normalizedBlocks.map { it.toEntity(json, now) })
            rebuildFtsForNote(noteId)
        }
    }

    override suspend fun setPinned(noteIds: List<String>, pinned: Boolean) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            dao.updatePinnedState(noteIds, pinned, System.currentTimeMillis())
        }

    override suspend fun setFavorite(noteIds: List<String>, favorite: Boolean) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            dao.updateFavoriteState(noteIds, favorite, System.currentTimeMillis())
        }

    override suspend fun setLocked(noteIds: List<String>, locked: Boolean) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            dao.updateLockedState(noteIds, locked, System.currentTimeMillis())
        }

    override suspend fun setArchived(noteIds: List<String>, archived: Boolean) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            dao.updateArchiveState(noteIds, archived, System.currentTimeMillis())
        }

    override suspend fun moveToTrash(noteIds: List<String>) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            dao.moveNotesToTrash(noteIds, System.currentTimeMillis())
        }

    override suspend fun restoreFromTrash(noteIds: List<String>) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            dao.restoreNotesFromTrash(noteIds, System.currentTimeMillis())
        }

    override suspend fun deletePermanently(noteIds: List<String>) =
        withContext(Dispatchers.IO + NonCancellable) {
            if (noteIds.isEmpty()) return@withContext
            database.withTransaction {
                dao.deleteFtsEntries(noteIds)
                dao.deleteNotesByIds(noteIds)
            }
            cleanOrphanedAttachments()
        }

    override suspend fun emptyTrash() = withContext(Dispatchers.IO + NonCancellable) {
        val trashedIds = dao.getTrashedNoteIds()
        if (trashedIds.isNotEmpty()) {
            deletePermanently(trashedIds)
        }
    }

    override suspend fun moveNotesToFolder(noteIds: List<String>, folderId: String?) =
        withContext(Dispatchers.IO) {
            if (noteIds.isEmpty()) return@withContext
            database.withTransaction {
                dao.moveNotesToFolder(noteIds, folderId, System.currentTimeMillis())
                noteIds.forEach { rebuildFtsForNote(it) }
            }
        }

    override suspend fun setNoteTags(noteId: String, tagIds: List<String>) =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                dao.clearTagsForNote(noteId)
                val distinct = tagIds.distinct()
                if (distinct.isNotEmpty()) {
                    dao.insertNoteTags(distinct.map { NoteTagCrossRef(noteId = noteId, tagId = it) })
                }
                rebuildFtsForNote(noteId)
            }
        }

    // --- Folders ---

    override fun observeFolders(): Flow<List<Folder>> =
        dao.observeFolders().map { list -> list.map { it.toDomain() } }

    override fun observeFolderTree(): Flow<List<FolderNode>> =
        combine(
            dao.observeFolders(),
            dao.observeActiveFolderNoteCounts()
        ) { folderEntities, countRows ->
            val folders = folderEntities.map { it.toDomain() }
            val counts = countRows
                .filter { it.folderId != null }
                .associate { it.folderId!! to it.noteCount }
            FolderHierarchyValidator.buildFlattenedTree(folders, counts)
        }

    override suspend fun createFolder(
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String
    ): Result<Folder> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Folder name cannot be empty"))
        }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val all = dao.getAllFolders()
        val validParent = parentId?.takeIf { candidate -> all.any { it.id == candidate } }
        val entity = FolderEntity(
            id = id,
            name = trimmed,
            parentId = validParent,
            colorKey = colorKey,
            iconKey = iconKey,
            sortOrder = all.size,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertFolder(entity)
        Result.success(entity.toDomain())
    }

    override suspend fun updateFolder(
        folderId: String,
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String
    ): Result<Folder> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Folder name cannot be empty"))
        }
        val all = dao.getAllFolders()
        val existing = all.firstOrNull { it.id == folderId }
            ?: return@withContext Result.failure(IllegalArgumentException("Folder not found"))

        val parentMap = all.associate { it.id to it.parentId }
        if (!FolderHierarchyValidator.canAssignParent(folderId, parentId, parentMap)) {
            return@withContext Result.failure(IllegalStateException("Circular folder hierarchy prevented"))
        }

        val updated = existing.copy(
            name = trimmed,
            parentId = parentId,
            colorKey = colorKey,
            iconKey = iconKey,
            updatedAt = System.currentTimeMillis()
        )
        database.withTransaction {
            dao.upsertFolder(updated)
            if (existing.name != trimmed) {
                dao.getNoteIdsInFolder(folderId).forEach { rebuildFtsForNote(it) }
            }
        }
        Result.success(updated.toDomain())
    }

    override suspend fun deleteFolder(
        folderId: String,
        strategy: FolderDeleteStrategy,
        targetFolderId: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = dao.getFolderById(folderId)
            ?: return@withContext Result.failure(IllegalArgumentException("Folder not found"))

        val destinationForNotes: String? = when (strategy) {
            FolderDeleteStrategy.MOVE_TO_PARENT -> existing.parentId
            FolderDeleteStrategy.MOVE_TO_UNFILED -> null
            FolderDeleteStrategy.MOVE_TO_FOLDER -> {
                if (targetFolderId == folderId) null else targetFolderId
            }
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val affectedNotes = dao.getNoteIdsInFolder(folderId)
            if (affectedNotes.isNotEmpty()) {
                dao.moveNotesToFolder(affectedNotes, destinationForNotes, now)
            }
            dao.reparentChildFolders(
                oldParentId = folderId,
                newParentId = existing.parentId,
                updatedAt = now
            )
            dao.deleteFolderById(folderId)
            affectedNotes.forEach { rebuildFtsForNote(it) }
        }
        Result.success(Unit)
    }

    // --- Tags ---

    override fun observeTags(): Flow<List<Tag>> =
        combine(
            dao.observeTags(),
            dao.observeActiveTagNoteCounts()
        ) { entities, countRows ->
            val countMap = countRows.associate { it.tagId to it.noteCount }
            entities.map { entity ->
                entity.toDomain(noteCount = countMap[entity.id] ?: 0)
            }
        }

    override suspend fun createOrGetTag(name: String, colorKey: String): Tag =
        withContext(Dispatchers.IO) {
            val trimmed = name.trim().removePrefix("#").trim()
            require(trimmed.isNotEmpty()) { "Tag name cannot be empty" }
            val existing = dao.findTagByName(trimmed)
            if (existing != null) return@withContext existing.toDomain()

            val created = TagEntity(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                colorKey = colorKey,
                createdAt = System.currentTimeMillis()
            )
            dao.upsertTag(created)
            created.toDomain()
        }

    override suspend fun renameTag(tagId: String, newName: String, colorKey: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val trimmed = newName.trim().removePrefix("#").trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Tag name cannot be empty"))
            }
            val duplicate = dao.findTagByName(trimmed)
            if (duplicate != null && duplicate.id != tagId) {
                return@withContext Result.failure(IllegalStateException("A tag with that name already exists"))
            }
            val current = dao.getAllTags().firstOrNull { it.id == tagId }
                ?: return@withContext Result.failure(IllegalArgumentException("Tag not found"))

            database.withTransaction {
                dao.updateTag(current.copy(name = trimmed, colorKey = colorKey))
                dao.getNoteIdsForTag(tagId).forEach { rebuildFtsForNote(it) }
            }
            Result.success(Unit)
        }

    override suspend fun deleteTag(tagId: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val affectedNotes = dao.getNoteIdsForTag(tagId)
            dao.deleteTagById(tagId)
            affectedNotes.forEach { rebuildFtsForNote(it) }
        }
    }

    // --- Search ---

    override suspend fun searchNotes(
        query: String,
        statusFilter: SearchStatusFilter,
        folderId: String?,
        tagId: String?
    ): List<SearchResultItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val hasQuery = trimmed.isNotEmpty()

        val candidateIds: Set<String>? = if (hasQuery) {
            val ftsQuery = buildSafeFtsPrefixQuery(trimmed)
            val ftsHits = if (ftsQuery != null) {
                runCatching { dao.searchNoteIdsFts(ftsQuery) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val substringHits = dao.searchNoteIdsSubstring(trimmed)
            (ftsHits + substringHits).toSet()
        } else {
            null
        }

        if (candidateIds != null && candidateIds.isEmpty()) return@withContext emptyList()

        val allFolders = dao.getAllFolders().map { it.toDomain() }
        val allowedFolders: Set<String>? = folderId?.let {
            FolderHierarchyValidator.collectSubtreeIds(it, allFolders)
        }

        val allNotes = dao.getAllNotesRaw()
            .filter { note ->
                val matchesCandidate = candidateIds == null || note.id in candidateIds
                val matchesStatus = when (statusFilter) {
                    SearchStatusFilter.ACTIVE -> !note.isTrashed && !note.isArchived
                    SearchStatusFilter.ARCHIVED -> !note.isTrashed && note.isArchived
                    SearchStatusFilter.TRASHED -> note.isTrashed
                    SearchStatusFilter.ALL -> true
                }
                val matchesFolder = allowedFolders == null || (note.folderId != null && note.folderId in allowedFolders)
                matchesCandidate && matchesStatus && matchesFolder
            }
            .sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt })

        if (allNotes.isEmpty()) return@withContext emptyList()

        val ftsMap = dao.getFtsEntriesForNotes(allNotes.map { it.id }).associateBy { it.noteId }
        val results = ArrayList<SearchResultItem>(allNotes.size)

        for (noteEntity in allNotes) {
            val rel = dao.getNoteWithRelations(noteEntity.id) ?: continue
            if (tagId != null && rel.tags.none { it.id == tagId }) continue
            val summary = rel.toSummary()
            val snippet = if (hasQuery) {
                extractHighlightedSnippet(
                    query = trimmed,
                    fts = ftsMap[noteEntity.id],
                    fallback = summary.previewText
                )
            } else {
                summary.previewText
            }
            results.add(SearchResultItem(note = summary, matchedSnippet = snippet))
        }
        results
    }

    private fun buildSafeFtsPrefixQuery(raw: String): String? {
        val tokens = raw
            .split(Regex("[\\s\\p{Punct}]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { token -> "${token}*" }
    }

    private fun extractHighlightedSnippet(
        query: String,
        fts: NoteSearchFtsEntity?,
        fallback: String
    ): String {
        val corpus = listOfNotNull(
            fts?.blocksText?.takeIf { it.isNotBlank() },
            fts?.tagsText?.takeIf { it.isNotBlank() }?.let { "#$it" },
            fts?.folderName?.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        if (corpus.isBlank()) return fallback
        val idx = corpus.indexOf(query, ignoreCase = true)
        if (idx < 0) return fallback.ifBlank { corpus.take(140) }

        val windowStart = (idx - 42).coerceAtLeast(0)
        val windowEnd = (idx + query.length + 78).coerceAtMost(corpus.length)
        val prefix = if (windowStart > 0) "…" else ""
        val suffix = if (windowEnd < corpus.length) "…" else ""
        return prefix + corpus.substring(windowStart, windowEnd).replace('\n', ' ').trim() + suffix
    }

    // --- Media & Orphan Cleanup ---

    override suspend fun importImage(sourceUri: Uri): Result<ImageAttachment> =
        withContext(Dispatchers.IO) {
            attachmentStorage.importFromUri(sourceUri).onSuccess { attachment ->
                dao.upsertAttachment(attachment.toEntity())
            }
        }

    override fun resolveAttachmentFilePath(relativePath: String): File =
        attachmentStorage.resolveFile(relativePath)

    override suspend fun cleanOrphanedAttachments(): Int = withContext(Dispatchers.IO) {
        val referencedIds = dao.getAllReferencedAttachmentIds().toSet()
        val allAttachments = dao.getAllAttachments()

        val orphanedEntities = allAttachments.filter { it.id !in referencedIds }
        val retainedEntities = allAttachments.filter { it.id in referencedIds }

        val pathsToDelete = orphanedEntities.flatMap {
            listOfNotNull(it.relativePath, it.thumbnailPath)
        }
        var deletedFiles = attachmentStorage.deleteAttachmentFiles(pathsToDelete)

        if (orphanedEntities.isNotEmpty()) {
            dao.deleteAttachmentsByIds(orphanedEntities.map { it.id })
        }

        val activeRelativePaths = retainedEntities.flatMapTo(HashSet()) {
            listOfNotNull(it.relativePath, it.thumbnailPath)
        }
        deletedFiles += attachmentStorage.sweepUnlistedDiskFiles(activeRelativePaths)
        deletedFiles
    }

    override fun observeStorageStats(): Flow<StorageStats> =
        combine(
            dao.observeAllAttachments(),
            dao.observeTrashedNotesCount()
        ) { attachments, trashedCount ->
            val dbMain = context.getDatabasePath(SiloDatabase.DATABASE_NAME)
            val dbWal = File(dbMain.path + "-wal")
            val dbShm = File(dbMain.path + "-shm")
            val dbBytes = listOf(dbMain, dbWal, dbShm).sumOf { if (it.exists()) it.length() else 0L }
            val mediaBytes = attachmentStorage.calculateTotalMediaBytes()
            StorageStats(
                databaseBytes = dbBytes,
                attachmentsBytes = mediaBytes,
                attachmentCount = attachments.size,
                trashedNotesCount = trashedCount
            )
        }

    // --- Internal FTS & Summary Synchronization ---

    suspend fun rebuildFtsForNote(noteId: String) {
        val relation = dao.getNoteWithRelations(noteId)
        dao.deleteFtsEntry(noteId)
        if (relation == null) return
        val blocks = dao.getBlocksForNote(noteId)
        val blocksText = blocks
            .map { it.plainText.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        val tagsText = relation.tags.joinToString(" ") { it.name }
        val folderName = relation.folder?.name.orEmpty()
        dao.insertFtsEntry(
            NoteSearchFtsEntity(
                noteId = noteId,
                title = relation.note.title,
                blocksText = blocksText,
                tagsText = tagsText,
                folderName = folderName
            )
        )
    }

    private data class NoteMetrics(
        val preview: String,
        val coverAttachmentId: String?,
        val wordCount: Int,
        val charCount: Int
    )

    private fun computeNoteMetrics(title: String, blocks: List<NoteBlock>): NoteMetrics {
        val nonEmptyLines = blocks
            .filter { it.type != BlockType.DIVIDER }
            .mapNotNull { block ->
                val txt = block.text.trim()
                if (txt.isEmpty()) null
                else when (block.type) {
                    BlockType.CHECKLIST -> (if (block.isChecked) "☑ " else "☐ ") + txt
                    BlockType.BULLET_LIST -> "• $txt"
                    else -> txt
                }
            }
        val preview = nonEmptyLines.joinToString("  ").take(220)
        val coverAttachmentId = blocks.firstOrNull { it.type == BlockType.IMAGE && !it.attachmentId.isNullOrBlank() }?.attachmentId
        val fullText = buildString {
            if (title.isNotBlank()) append(title).append(' ')
            blocks.forEach { b ->
                if (b.text.isNotBlank()) append(b.text).append(' ')
            }
        }
        return NoteMetrics(
            preview = preview,
            coverAttachmentId = coverAttachmentId,
            wordCount = FormatUtils.countWords(fullText),
            charCount = fullText.trim().length
        )
    }
}

internal fun FolderEntity.toDomain(): Folder = Folder(
    id = id,
    name = name,
    parentId = parentId,
    colorKey = colorKey,
    iconKey = iconKey,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt
)

internal fun TagEntity.toDomain(noteCount: Int = 0): Tag = Tag(
    id = id,
    name = name,
    colorKey = colorKey,
    createdAt = createdAt,
    noteCount = noteCount
)

internal fun ImageAttachmentEntity.toDomain(): ImageAttachment = ImageAttachment(
    id = id,
    relativePath = relativePath,
    thumbnailPath = thumbnailPath,
    mimeType = mimeType,
    width = width,
    height = height,
    sizeBytes = sizeBytes,
    originalName = originalName,
    createdAt = createdAt
)

internal fun ImageAttachment.toEntity(): ImageAttachmentEntity = ImageAttachmentEntity(
    id = id,
    relativePath = relativePath,
    thumbnailPath = thumbnailPath,
    mimeType = mimeType,
    width = width,
    height = height,
    sizeBytes = sizeBytes,
    originalName = originalName,
    createdAt = createdAt
)

internal fun NoteBlockEntity.toDomain(json: Json): NoteBlock {
    val payload = runCatching {
        json.decodeFromString<BlockPayload>(payloadJson)
    }.getOrDefault(BlockPayload())
    return NoteBlock(
        id = id,
        noteId = noteId,
        type = BlockType.fromStorageKey(type),
        position = position,
        text = plainText,
        spans = InlineSpanOps.normalize(payload.spans, plainText.length),
        isChecked = payload.checked,
        attachmentId = attachmentId ?: payload.attachmentId,
        alignment = payload.alignment,
        imageLayout = payload.toImageLayoutConfig(),
        updatedAt = updatedAt
    )
}

internal fun NoteBlock.toEntity(json: Json, updatedAtOverride: Long = updatedAt): NoteBlockEntity {
    val normalizedLayout = imageLayout.normalized()
    val payload = BlockPayload(
        schemaVersion = BlockPayload.CURRENT_SCHEMA_VERSION,
        spans = InlineSpanOps.normalize(spans, text.length),
        checked = isChecked,
        attachmentId = attachmentId,
        alignment = alignment,
        imageWidthFraction = normalizedLayout.widthFraction,
        imageAspectRatio = normalizedLayout.aspectRatioOverride,
        imageAlignment = normalizedLayout.alignment,
        imageLockAspectRatio = normalizedLayout.lockAspectRatio,
        imageCropPreset = normalizedLayout.cropPreset
    )
    return NoteBlockEntity(
        id = id,
        noteId = noteId,
        type = type.storageKey,
        position = position,
        plainText = text,
        payloadJson = json.encodeToString(payload),
        attachmentId = attachmentId,
        updatedAt = updatedAtOverride
    )
}

internal fun NoteWithRelations.toSummary(): NoteSummary = NoteSummary(
    id = note.id,
    title = note.title,
    previewText = note.previewText,
    folderId = note.folderId,
    folderName = folder?.name,
    folderColorKey = folder?.colorKey,
    tags = tags.sortedBy { it.name.lowercase() }.map { it.toDomain() },
    coverThumbnailPath = coverAttachment?.thumbnailPath ?: coverAttachment?.relativePath,
    coverOriginalPath = coverAttachment?.relativePath,
    isPinned = note.isPinned,
    isFavorite = note.isFavorite,
    isArchived = note.isArchived,
    isTrashed = note.isTrashed,
    isLocked = note.isLocked,
    trashedAt = note.trashedAt,
    wordCount = note.wordCount,
    charCount = note.charCount,
    createdAt = note.createdAt,
    updatedAt = note.updatedAt
)
