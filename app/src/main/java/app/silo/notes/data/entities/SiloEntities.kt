package app.silo.notes.data.entities

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["sort_order"])
    ]
)
data class FolderEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "parent_id")
    val parentId: String? = null,
    @ColumnInfo(name = "color_key")
    val colorKey: String = "ember",
    @ColumnInfo(name = "icon_key")
    val iconKey: String = "folder",
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

@Entity(
    tableName = "image_attachments",
    indices = [Index(value = ["created_at"])]
)
data class ImageAttachmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "relative_path")
    val relativePath: String,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String?,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "width")
    val width: Int,
    @ColumnInfo(name = "height")
    val height: Int,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "original_name")
    val originalName: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = ImageAttachmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["cover_attachment_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["folder_id"]),
        Index(value = ["cover_attachment_id"]),
        Index(value = ["is_trashed", "is_archived", "is_pinned", "updated_at"]),
        Index(value = ["is_favorite", "updated_at"])
    ]
)
data class NoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "folder_id")
    val folderId: String? = null,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,
    @ColumnInfo(name = "is_trashed")
    val isTrashed: Boolean = false,
    @ColumnInfo(name = "is_locked", defaultValue = "0")
    val isLocked: Boolean = false,
    @ColumnInfo(name = "trashed_at")
    val trashedAt: Long? = null,
    @ColumnInfo(name = "preview_text")
    val previewText: String = "",
    @ColumnInfo(name = "cover_attachment_id")
    val coverAttachmentId: String? = null,
    @ColumnInfo(name = "word_count")
    val wordCount: Int = 0,
    @ColumnInfo(name = "char_count")
    val charCount: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

@Entity(
    tableName = "note_blocks",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["note_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["note_id", "position"]),
        Index(value = ["attachment_id"])
    ]
)
data class NoteBlockEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "note_id")
    val noteId: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "position")
    val position: Int,
    @ColumnInfo(name = "plain_text")
    val plainText: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "attachment_id")
    val attachmentId: String? = null,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "color_key")
    val colorKey: String = "ember",
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["note_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["note_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["note_id"]),
        Index(value = ["tag_id"])
    ]
)
data class NoteTagCrossRef(
    @ColumnInfo(name = "note_id")
    val noteId: String,
    @ColumnInfo(name = "tag_id")
    val tagId: String
)

@Fts4
@Entity(tableName = "note_search_fts")
data class NoteSearchFtsEntity(
    @ColumnInfo(name = "note_id")
    val noteId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "blocks_text")
    val blocksText: String,
    @ColumnInfo(name = "tags_text")
    val tagsText: String,
    @ColumnInfo(name = "folder_name")
    val folderName: String
)

data class NoteWithRelations(
    @Embedded
    val note: NoteEntity,
    @Relation(
        parentColumn = "folder_id",
        entityColumn = "id"
    )
    val folder: FolderEntity?,
    @Relation(
        parentColumn = "cover_attachment_id",
        entityColumn = "id"
    )
    val coverAttachment: ImageAttachmentEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = NoteTagCrossRef::class,
            parentColumn = "note_id",
            entityColumn = "tag_id"
        )
    )
    val tags: List<TagEntity>
)

data class FolderNoteCountRow(
    @ColumnInfo(name = "folder_id")
    val folderId: String?,
    @ColumnInfo(name = "note_count")
    val noteCount: Int
)

data class TagNoteCountRow(
    @ColumnInfo(name = "tag_id")
    val tagId: String,
    @ColumnInfo(name = "note_count")
    val noteCount: Int
)
