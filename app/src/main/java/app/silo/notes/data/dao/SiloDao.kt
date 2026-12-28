package app.silo.notes.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import app.silo.notes.data.entities.FolderEntity
import app.silo.notes.data.entities.FolderNoteCountRow
import app.silo.notes.data.entities.ImageAttachmentEntity
import app.silo.notes.data.entities.NoteBlockEntity
import app.silo.notes.data.entities.NoteEntity
import app.silo.notes.data.entities.NoteSearchFtsEntity
import app.silo.notes.data.entities.NoteTagCrossRef
import app.silo.notes.data.entities.NoteWithRelations
import app.silo.notes.data.entities.TagEntity
import app.silo.notes.data.entities.TagNoteCountRow
import kotlinx.coroutines.flow.Flow

@Dao
interface SiloDao {
    // --- Notes Observation ---

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE is_trashed = 0 AND is_archived = 0
        ORDER BY is_pinned DESC, updated_at DESC
        """
    )
    fun observeActiveNotes(): Flow<List<NoteWithRelations>>

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE is_trashed = 0 AND is_archived = 0 AND is_favorite = 1
        ORDER BY is_pinned DESC, updated_at DESC
        """
    )
    fun observeFavoriteNotes(): Flow<List<NoteWithRelations>>

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE is_trashed = 0 AND is_archived = 1
        ORDER BY updated_at DESC
        """
    )
    fun observeArchivedNotes(): Flow<List<NoteWithRelations>>

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE is_trashed = 1
        ORDER BY COALESCE(trashed_at, updated_at) DESC
        """
    )
    fun observeTrashedNotes(): Flow<List<NoteWithRelations>>

    @Transaction
    @Query("SELECT * FROM notes ORDER BY updated_at DESC")
    fun observeAllNotesIncludingStatus(): Flow<List<NoteWithRelations>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    fun observeNoteWithRelations(noteId: String): Flow<NoteWithRelations?>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteWithRelations(noteId: String): NoteWithRelations?

    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteEntity(noteId: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesRaw(): List<NoteEntity>

    @Query("SELECT COUNT(*) FROM notes WHERE is_trashed = 1")
    fun observeTrashedNotesCount(): Flow<Int>

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id IN (:noteIds)")
    suspend fun deleteNotesByIds(noteIds: List<String>)

    @Query("SELECT id FROM notes WHERE is_trashed = 1")
    suspend fun getTrashedNoteIds(): List<String>

    @Query("UPDATE notes SET is_pinned = :pinned, updated_at = :updatedAt WHERE id IN (:noteIds)")
    suspend fun updatePinnedState(noteIds: List<String>, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET is_favorite = :favorite, updated_at = :updatedAt WHERE id IN (:noteIds)")
    suspend fun updateFavoriteState(noteIds: List<String>, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET is_locked = :locked, updated_at = :updatedAt WHERE id IN (:noteIds)")
    suspend fun updateLockedState(noteIds: List<String>, locked: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET is_archived = :archived, is_pinned = CASE WHEN :archived = 1 THEN 0 ELSE is_pinned END, updated_at = :updatedAt WHERE id IN (:noteIds)")
    suspend fun updateArchiveState(noteIds: List<String>, archived: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET is_trashed = 1, is_pinned = 0, trashed_at = :trashedAt, updated_at = :trashedAt WHERE id IN (:noteIds)")
    suspend fun moveNotesToTrash(noteIds: List<String>, trashedAt: Long)

    @Query("UPDATE notes SET is_trashed = 0, trashed_at = NULL, updated_at = :updatedAt WHERE id IN (:noteIds)")
    suspend fun restoreNotesFromTrash(noteIds: List<String>, updatedAt: Long)

    @Query("UPDATE notes SET folder_id = :folderId, updated_at = :updatedAt WHERE id IN (:noteIds)")
    suspend fun moveNotesToFolder(noteIds: List<String>, folderId: String?, updatedAt: Long)

    @Query("SELECT id FROM notes WHERE folder_id = :folderId")
    suspend fun getNoteIdsInFolder(folderId: String): List<String>

    // --- Blocks ---

    @Query("SELECT * FROM note_blocks WHERE note_id = :noteId ORDER BY position ASC")
    fun observeBlocksForNote(noteId: String): Flow<List<NoteBlockEntity>>

    @Query("SELECT * FROM note_blocks WHERE note_id = :noteId ORDER BY position ASC")
    suspend fun getBlocksForNote(noteId: String): List<NoteBlockEntity>

    @Query("SELECT * FROM note_blocks ORDER BY note_id ASC, position ASC")
    suspend fun getAllBlocksRaw(): List<NoteBlockEntity>

    @Upsert
    suspend fun upsertBlocks(blocks: List<NoteBlockEntity>)

    @Query("DELETE FROM note_blocks WHERE note_id = :noteId")
    suspend fun deleteAllBlocksForNote(noteId: String)

    @Query("DELETE FROM note_blocks WHERE note_id = :noteId AND id NOT IN (:retainedIds)")
    suspend fun deleteBlocksNotIn(noteId: String, retainedIds: List<String>)

    // --- Folders ---

    @Query("SELECT * FROM folders ORDER BY sort_order ASC, name COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY sort_order ASC, name COLLATE NOCASE ASC")
    suspend fun getAllFolders(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: String): FolderEntity?

    @Query(
        """
        SELECT folder_id, COUNT(*) AS note_count
        FROM notes
        WHERE is_trashed = 0 AND is_archived = 0
        GROUP BY folder_id
        """
    )
    fun observeActiveFolderNoteCounts(): Flow<List<FolderNoteCountRow>>

    @Upsert
    suspend fun upsertFolder(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Query("UPDATE folders SET parent_id = :newParentId, updated_at = :updatedAt WHERE parent_id = :oldParentId")
    suspend fun reparentChildFolders(oldParentId: String, newParentId: String?, updatedAt: Long)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: String)

    // --- Tags ---

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findTagByName(name: String): TagEntity?

    @Query(
        """
        SELECT nt.tag_id AS tag_id, COUNT(*) AS note_count
        FROM note_tags nt
        INNER JOIN notes n ON n.id = nt.note_id
        WHERE n.is_trashed = 0 AND n.is_archived = 0
        GROUP BY nt.tag_id
        """
    )
    fun observeActiveTagNoteCounts(): Flow<List<TagNoteCountRow>>

    @Upsert
    suspend fun upsertTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTags(tags: List<TagEntity>)

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagById(tagId: String)

    @Query("SELECT note_id FROM note_tags WHERE tag_id = :tagId")
    suspend fun getNoteIdsForTag(tagId: String): List<String>

    @Query("SELECT * FROM note_tags")
    suspend fun getAllNoteTagsRaw(): List<NoteTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteTags(refs: List<NoteTagCrossRef>)

    @Query("DELETE FROM note_tags WHERE note_id = :noteId")
    suspend fun clearTagsForNote(noteId: String)

    // --- Image Attachments ---

    @Query("SELECT * FROM image_attachments WHERE id IN (:ids)")
    suspend fun getAttachmentsByIds(ids: List<String>): List<ImageAttachmentEntity>

    @Query("SELECT * FROM image_attachments WHERE id = :id LIMIT 1")
    suspend fun getAttachmentById(id: String): ImageAttachmentEntity?

    @Query("SELECT * FROM image_attachments")
    suspend fun getAllAttachments(): List<ImageAttachmentEntity>

    @Query("SELECT * FROM image_attachments")
    fun observeAllAttachments(): Flow<List<ImageAttachmentEntity>>

    @Upsert
    suspend fun upsertAttachment(attachment: ImageAttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachments(attachments: List<ImageAttachmentEntity>)

    @Query("SELECT DISTINCT attachment_id FROM note_blocks WHERE attachment_id IS NOT NULL")
    suspend fun getAllReferencedAttachmentIds(): List<String>

    @Query("DELETE FROM image_attachments WHERE id IN (:ids)")
    suspend fun deleteAttachmentsByIds(ids: List<String>)

    // --- Full-Text Search (FTS4) ---

    @Query("DELETE FROM note_search_fts WHERE note_id = :noteId")
    suspend fun deleteFtsEntry(noteId: String)

    @Query("DELETE FROM note_search_fts WHERE note_id IN (:noteIds)")
    suspend fun deleteFtsEntries(noteIds: List<String>)

    @Query("DELETE FROM note_search_fts")
    suspend fun clearAllFtsEntries()

    @Insert
    suspend fun insertFtsEntry(entry: NoteSearchFtsEntity)

    @Insert
    suspend fun insertFtsEntries(entries: List<NoteSearchFtsEntity>)

    @Query(
        """
        SELECT DISTINCT note_id
        FROM note_search_fts
        WHERE note_search_fts MATCH :ftsQuery
        """
    )
    suspend fun searchNoteIdsFts(ftsQuery: String): List<String>

    /**
     * Substring fallback used for short/Arabic/punctuation queries that FTS simple tokenizer
     * splits or treats specially, guaranteeing instant local recall for mixed Arabic/English text.
     */
    @Query(
        """
        SELECT DISTINCT note_id
        FROM note_search_fts
        WHERE title LIKE '%' || :rawQuery || '%'
           OR blocks_text LIKE '%' || :rawQuery || '%'
           OR tags_text LIKE '%' || :rawQuery || '%'
           OR folder_name LIKE '%' || :rawQuery || '%'
        """
    )
    suspend fun searchNoteIdsSubstring(rawQuery: String): List<String>

    @Query("SELECT * FROM note_search_fts WHERE note_id IN (:noteIds)")
    suspend fun getFtsEntriesForNotes(noteIds: List<String>): List<NoteSearchFtsEntity>

    // --- Bulk Reset for Validated Backup Replace ---

    @Query("DELETE FROM note_tags")
    suspend fun clearAllNoteTags()

    @Query("DELETE FROM note_blocks")
    suspend fun clearAllBlocks()

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM tags")
    suspend fun clearAllTags()

    @Query("DELETE FROM folders")
    suspend fun clearAllFolders()

    @Query("DELETE FROM image_attachments")
    suspend fun clearAllAttachments()
}
