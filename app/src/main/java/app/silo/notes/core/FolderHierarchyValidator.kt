package app.silo.notes.core

import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.FolderNode

object FolderHierarchyValidator {
    /**
     * Returns true iff setting [folderId]'s parent to [candidateParentId] will not create
     * a self-reference or ancestor cycle.
     */
    fun canAssignParent(
        folderId: String,
        candidateParentId: String?,
        parentByFolderId: Map<String, String?>
    ): Boolean {
        if (candidateParentId == null) return true
        if (candidateParentId == folderId) return false

        val visited = HashSet<String>()
        var cursor: String? = candidateParentId
        while (cursor != null) {
            if (cursor == folderId) return false
            if (!visited.add(cursor)) return false
            cursor = parentByFolderId[cursor]
        }
        return true
    }

    /**
     * Returns all folder IDs inside [rootFolderId]'s subtree, including [rootFolderId] itself.
     */
    fun collectSubtreeIds(rootFolderId: String, folders: List<Folder>): Set<String> {
        val childrenByParent = folders.groupBy { it.parentId }
        val result = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(rootFolderId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (result.add(current)) {
                childrenByParent[current].orEmpty().forEach { child ->
                    queue.add(child.id)
                }
            }
        }
        return result
    }

    /**
     * Flattens [folders] into a depth-first ordered list of [FolderNode] items for clean tree UI rendering.
     * Any orphaned folder whose parent is missing falls back gracefully to top level.
     */
    fun buildFlattenedTree(
        folders: List<Folder>,
        noteCountsByFolderId: Map<String, Int>
    ): List<FolderNode> {
        val folderIds = folders.mapTo(HashSet()) { it.id }
        val sorted = folders.sortedWith(compareBy<Folder> { it.sortOrder }.thenBy { it.name.lowercase() })
        val childrenByParent = sorted.groupBy { folder ->
            folder.parentId?.takeIf { it in folderIds && it != folder.id }
        }

        val result = ArrayList<FolderNode>(folders.size)
        val visited = HashSet<String>()

        fun visit(folder: Folder, depth: Int) {
            if (!visited.add(folder.id)) return
            val children = childrenByParent[folder.id].orEmpty()
            result.add(
                FolderNode(
                    folder = folder,
                    depth = depth,
                    noteCount = noteCountsByFolderId[folder.id] ?: 0,
                    subfolderCount = children.size
                )
            )
            children.forEach { child -> visit(child, depth + 1) }
        }

        childrenByParent[null].orEmpty().forEach { root -> visit(root, 0) }
        sorted.forEach { remaining ->
            if (remaining.id !in visited) visit(remaining, 0)
        }
        return result
    }
}
