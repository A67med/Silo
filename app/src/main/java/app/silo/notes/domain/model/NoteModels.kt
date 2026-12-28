package app.silo.notes.domain.model

data class ImageAttachment(
    val id: String,
    val relativePath: String,
    val thumbnailPath: String?,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val originalName: String?,
    val createdAt: Long
)

data class NoteSummary(
    val id: String,
    val title: String,
    val previewText: String,
    val folderId: String?,
    val folderName: String?,
    val folderColorKey: String?,
    val tags: List<Tag>,
    val coverThumbnailPath: String?,
    val coverOriginalPath: String?,
    val isPinned: Boolean,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val isTrashed: Boolean,
    val isLocked: Boolean = false,
    val trashedAt: Long?,
    val wordCount: Int,
    val charCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

data class NoteDetail(
    val note: NoteSummary,
    val blocks: List<NoteBlock>,
    val attachments: Map<String, ImageAttachment>
)

enum class NotesViewFilter {
    ALL,
    FAVORITES,
    ARCHIVED,
    TRASH
}

enum class NotesSortOrder {
    UPDATED_DESC,
    CREATED_DESC,
    TITLE_ASC,
    WORD_COUNT_DESC
}

enum class SearchStatusFilter {
    ACTIVE,
    ARCHIVED,
    TRASHED,
    ALL
}

data class SearchResultItem(
    val note: NoteSummary,
    val matchedSnippet: String
)
