package app.silo.notes.domain.model

data class Folder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val colorKey: String = "sage",
    val iconKey: String = "folder",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class FolderNode(
    val folder: Folder,
    val depth: Int,
    val noteCount: Int,
    val subfolderCount: Int
)

enum class FolderDeleteStrategy {
    MOVE_TO_PARENT,
    MOVE_TO_UNFILED,
    MOVE_TO_FOLDER
}

data class Tag(
    val id: String,
    val name: String,
    val colorKey: String = "sage",
    val createdAt: Long = System.currentTimeMillis(),
    val noteCount: Int = 0
)
