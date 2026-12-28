package app.silo.notes.domain.repository

import android.net.Uri
import app.silo.notes.domain.model.AppLanguage
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.FolderDeleteStrategy
import app.silo.notes.domain.model.FolderNode
import app.silo.notes.domain.model.ImageAttachment
import app.silo.notes.domain.model.NoteBlock
import app.silo.notes.domain.model.NoteDetail
import app.silo.notes.domain.model.NoteSummary
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesSortOrder
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.domain.model.SearchResultItem
import app.silo.notes.domain.model.SearchStatusFilter
import app.silo.notes.domain.model.StorageStats
import app.silo.notes.domain.model.Tag
import app.silo.notes.domain.model.UserPreferences
import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloFontScale
import app.silo.notes.ui.theme.SiloFontStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloLineSpacing
import app.silo.notes.ui.theme.SiloNavBarStyle
import app.silo.notes.ui.theme.SiloParagraphSpacing
import app.silo.notes.ui.theme.SiloThemeMode
import kotlinx.coroutines.flow.Flow

interface NotesRepository {
    fun observeNotes(filter: NotesViewFilter): Flow<List<NoteSummary>>
    fun observeAllNotes(): Flow<List<NoteSummary>>
    fun observeNoteDetail(noteId: String): Flow<NoteDetail?>
    suspend fun getNoteDetail(noteId: String): NoteDetail?

    suspend fun createNote(
        folderId: String? = null,
        initialTitle: String = "",
        initialBlocks: List<NoteBlock>? = null
    ): String

    suspend fun duplicateNote(sourceNoteId: String): String?

    suspend fun saveNoteGraph(
        noteId: String,
        title: String,
        blocks: List<NoteBlock>,
        touchUpdatedAt: Boolean = true
    )

    suspend fun setPinned(noteIds: List<String>, pinned: Boolean)
    suspend fun setFavorite(noteIds: List<String>, favorite: Boolean)
    suspend fun setLocked(noteIds: List<String>, locked: Boolean)
    suspend fun setArchived(noteIds: List<String>, archived: Boolean)
    suspend fun moveToTrash(noteIds: List<String>)
    suspend fun restoreFromTrash(noteIds: List<String>)
    suspend fun deletePermanently(noteIds: List<String>)
    suspend fun emptyTrash()
    suspend fun moveNotesToFolder(noteIds: List<String>, folderId: String?)
    suspend fun setNoteTags(noteId: String, tagIds: List<String>)

    // Folders
    fun observeFolderTree(): Flow<List<FolderNode>>
    fun observeFolders(): Flow<List<Folder>>
    suspend fun createFolder(
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String
    ): Result<Folder>

    suspend fun updateFolder(
        folderId: String,
        name: String,
        parentId: String?,
        colorKey: String,
        iconKey: String
    ): Result<Folder>

    suspend fun deleteFolder(
        folderId: String,
        strategy: FolderDeleteStrategy,
        targetFolderId: String? = null
    ): Result<Unit>

    // Tags
    fun observeTags(): Flow<List<Tag>>
    suspend fun createOrGetTag(name: String, colorKey: String = "ember"): Tag
    suspend fun renameTag(tagId: String, newName: String, colorKey: String): Result<Unit>
    suspend fun deleteTag(tagId: String)

    // Search
    suspend fun searchNotes(
        query: String,
        statusFilter: SearchStatusFilter = SearchStatusFilter.ACTIVE,
        folderId: String? = null,
        tagId: String? = null
    ): List<SearchResultItem>

    // Media & Storage
    suspend fun importImage(sourceUri: Uri): Result<ImageAttachment>
    fun resolveAttachmentFilePath(relativePath: String): java.io.File
    suspend fun cleanOrphanedAttachments(): Int
    fun observeStorageStats(): Flow<StorageStats>
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(mode: SiloThemeMode)
    suspend fun setAccentPreset(preset: SiloAccentPreset)
    suspend fun setFontStyle(style: SiloFontStyle)
    suspend fun setFontScale(scale: SiloFontScale)
    suspend fun setLineSpacing(spacing: SiloLineSpacing)
    suspend fun setParagraphSpacing(spacing: SiloParagraphSpacing)
    suspend fun setCardStyle(style: SiloCardStyle)
    suspend fun setLayoutDensity(density: SiloLayoutDensity)
    suspend fun setNavBarStyle(style: SiloNavBarStyle)
    suspend fun setSortOrder(order: NotesSortOrder)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setLayoutMode(mode: NotesLayoutMode)
    suspend fun setDefaultFolderId(folderId: String?)
    suspend fun setDefaultTemplateId(templateId: String)
    suspend fun setShowNotePreviews(enabled: Boolean)
    suspend fun setShowWordCount(enabled: Boolean)
    suspend fun setShowReadingTime(enabled: Boolean)
    suspend fun setAutoContinueLists(enabled: Boolean)
    suspend fun setMarkdownShortcutsEnabled(enabled: Boolean)
    suspend fun setShowToolbarByDefault(enabled: Boolean)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun addRecentSearch(query: String)
    suspend fun clearRecentSearches()
}
