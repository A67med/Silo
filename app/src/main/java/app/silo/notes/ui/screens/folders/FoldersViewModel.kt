package app.silo.notes.ui.screens.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.FolderDeleteStrategy
import app.silo.notes.domain.model.FolderNode
import app.silo.notes.domain.model.NoteSummary
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.domain.model.Tag
import app.silo.notes.domain.repository.NotesRepository
import app.silo.notes.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class FoldersUiState(
    val folderTree: List<FolderNode> = emptyList(),
    val allFolders: List<Folder> = emptyList(),
    val activeFolderId: String? = null,
    val showUnfiledDetail: Boolean = false,
    val unfiledCount: Int = 0,
    val folderNotes: List<NoteSummary> = emptyList(),
    val childFolders: List<FolderNode> = emptyList(),
    val breadcrumb: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val layoutMode: NotesLayoutMode = NotesLayoutMode.MASONRY
)

@HiltViewModel
class FoldersViewModel @Inject constructor(
    private val notesRepository: NotesRepository,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val selectedFolderId = MutableStateFlow<String?>(null)
    private val viewingUnfiled = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<FoldersUiState> = combine(
        notesRepository.observeFolderTree(),
        notesRepository.observeNotes(NotesViewFilter.ALL),
        notesRepository.observeTags(),
        preferencesRepository.preferences,
        combine(selectedFolderId, viewingUnfiled) { id, unfiled -> id to unfiled }
    ) { tree, activeNotes, tags, prefs, (activeId, isUnfiled) ->
        val allFolders = tree.map { it.folder }
        val folderById = allFolders.associateBy { it.id }
        val resolvedId = activeId?.takeIf { it in folderById }

        val folderNotes = when {
            isUnfiled -> activeNotes.filter { it.folderId == null }
            resolvedId != null -> activeNotes.filter { it.folderId == resolvedId }
            else -> emptyList()
        }

        val children = if (resolvedId != null) {
            tree.filter { it.folder.parentId == resolvedId }
        } else {
            emptyList()
        }

        val crumbs = ArrayList<Folder>()
        var cursor = resolvedId?.let { folderById[it] }
        val visited = HashSet<String>()
        while (cursor != null && visited.add(cursor.id)) {
            crumbs.add(0, cursor)
            cursor = cursor.parentId?.let { folderById[it] }
        }

        FoldersUiState(
            folderTree = tree,
            allFolders = allFolders,
            activeFolderId = resolvedId,
            showUnfiledDetail = isUnfiled,
            unfiledCount = activeNotes.count { it.folderId == null },
            folderNotes = folderNotes,
            childFolders = children,
            breadcrumb = crumbs,
            tags = tags,
            layoutMode = prefs.layoutMode
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FoldersUiState())

    fun openFolder(folderId: String) {
        viewingUnfiled.value = false
        selectedFolderId.value = folderId
    }

    fun openUnfiled() {
        selectedFolderId.value = null
        viewingUnfiled.value = true
    }

    fun navigateUpInFolders(): Boolean {
        val state = uiState.value
        if (state.showUnfiledDetail) {
            viewingUnfiled.value = false
            return true
        }
        val currentId = state.activeFolderId ?: return false
        val parentId = state.allFolders.firstOrNull { it.id == currentId }?.parentId
        selectedFolderId.value = parentId
        return true
    }

    fun closeDetailToRoot() {
        selectedFolderId.value = null
        viewingUnfiled.value = false
    }

    fun createFolder(name: String, parentId: String?, colorKey: String, iconKey: String) {
        viewModelScope.launch {
            notesRepository.createFolder(name, parentId, colorKey, iconKey)
                .onFailure { _messages.tryEmit(it.message ?: "Could not create folder") }
        }
    }

    fun updateFolder(folderId: String, name: String, parentId: String?, colorKey: String, iconKey: String) {
        viewModelScope.launch {
            notesRepository.updateFolder(folderId, name, parentId, colorKey, iconKey)
                .onFailure { _messages.tryEmit(it.message ?: "Could not update folder") }
        }
    }

    fun deleteFolder(folderId: String, strategy: FolderDeleteStrategy, targetFolderId: String?) {
        viewModelScope.launch {
            notesRepository.deleteFolder(folderId, strategy, targetFolderId)
                .onSuccess {
                    if (selectedFolderId.value == folderId) {
                        selectedFolderId.value = null
                    }
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not delete folder") }
        }
    }

    fun createNoteInActiveFolder(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val targetFolder = if (uiState.value.showUnfiledDetail) null else uiState.value.activeFolderId
            val id = notesRepository.createNote(folderId = targetFolder)
            onCreated(id)
        }
    }

    // --- Tags Management ---

    fun createTag(name: String, colorKey: String = "sage") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            runCatching { notesRepository.createOrGetTag(trimmed, colorKey) }
                .onFailure { _messages.tryEmit(it.message ?: "Could not create tag") }
        }
    }

    fun renameTag(tagId: String, newName: String, colorKey: String) {
        viewModelScope.launch {
            notesRepository.renameTag(tagId, newName, colorKey)
                .onFailure { _messages.tryEmit(it.message ?: "Could not rename tag") }
        }
    }

    fun deleteTag(tagId: String) {
        viewModelScope.launch {
            notesRepository.deleteTag(tagId)
        }
    }

    fun resolveAttachmentFile(relativePath: String): File =
        notesRepository.resolveAttachmentFilePath(relativePath)
}
