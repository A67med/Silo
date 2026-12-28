package app.silo.notes.ui.screens.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.silo.notes.core.FolderHierarchyValidator
import app.silo.notes.data.local.BackupAndExportManager
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.NoteSummary
import app.silo.notes.domain.model.NoteTemplateFactory
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesSortOrder
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.domain.model.Tag
import app.silo.notes.domain.repository.NotesRepository
import app.silo.notes.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class HomeUiState(
    val viewFilter: NotesViewFilter = NotesViewFilter.ALL,
    val selectedFolderId: String? = null,
    val selectedTagId: String? = null,
    val pinnedNotes: List<NoteSummary> = emptyList(),
    val recentNotes: List<NoteSummary> = emptyList(),
    val allOtherNotes: List<NoteSummary> = emptyList(),
    val totalMatchingCount: Int = 0,
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val layoutMode: NotesLayoutMode = NotesLayoutMode.MASONRY,
    val sortOrder: NotesSortOrder = NotesSortOrder.UPDATED_DESC,
    val showNotePreviews: Boolean = true,
    val defaultFolderId: String? = null,
    val defaultTemplateId: NoteTemplateId = NoteTemplateId.BLANK,
    val selectedNoteIds: Set<String> = emptySet()
) {
    val isSelectionMode: Boolean
        get() = selectedNoteIds.isNotEmpty()
}

private data class HomeFilterSelection(
    val viewFilter: NotesViewFilter = NotesViewFilter.ALL,
    val folderId: String? = null,
    val tagId: String? = null,
    val selectedNoteIds: Set<String> = emptySet()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val notesRepository: NotesRepository,
    private val preferencesRepository: PreferencesRepository,
    private val backupAndExportManager: BackupAndExportManager
) : ViewModel() {

    private val localFilter = MutableStateFlow(HomeFilterSelection())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val rawNotesFlow = localFilter
        .flatMapLatest { notesRepository.observeNotes(it.viewFilter) }

    val uiState: StateFlow<HomeUiState> = combine(
        localFilter,
        rawNotesFlow,
        notesRepository.observeFolders(),
        notesRepository.observeTags(),
        preferencesRepository.preferences
    ) { filterState, notes, folders, tags, prefs ->
        val allowedFolderIds = filterState.folderId?.let { id ->
            FolderHierarchyValidator.collectSubtreeIds(id, folders)
        }

        val filtered = notes
            .filter { note ->
                val folderMatches = allowedFolderIds == null || (note.folderId != null && note.folderId in allowedFolderIds)
                val tagMatches = filterState.tagId == null || note.tags.any { it.id == filterState.tagId }
                folderMatches && tagMatches
            }
            .let { list -> sortNotes(list, prefs.sortOrder) }

        val pinned = if (filterState.viewFilter == NotesViewFilter.ALL || filterState.viewFilter == NotesViewFilter.FAVORITES) {
            filtered.filter { it.isPinned }
        } else {
            emptyList()
        }
        val unpinned = if (pinned.isEmpty()) filtered else filtered.filterNot { it.isPinned }

        val (recent, remaining) = if (
            filterState.viewFilter == NotesViewFilter.ALL &&
            prefs.sortOrder == NotesSortOrder.UPDATED_DESC &&
            unpinned.size > 4
        ) {
            unpinned.take(3) to unpinned.drop(3)
        } else {
            emptyList<NoteSummary>() to unpinned
        }

        val validSelection = filterState.selectedNoteIds.intersect(filtered.mapTo(HashSet()) { it.id })

        HomeUiState(
            viewFilter = filterState.viewFilter,
            selectedFolderId = filterState.folderId,
            selectedTagId = filterState.tagId,
            pinnedNotes = pinned,
            recentNotes = recent,
            allOtherNotes = remaining,
            totalMatchingCount = filtered.size,
            folders = folders,
            tags = tags,
            layoutMode = prefs.layoutMode,
            sortOrder = prefs.sortOrder,
            showNotePreviews = prefs.showNotePreviews,
            defaultFolderId = prefs.defaultFolderId,
            defaultTemplateId = NoteTemplateId.fromKey(prefs.defaultTemplateId),
            selectedNoteIds = validSelection
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    private fun sortNotes(notes: List<NoteSummary>, sortOrder: NotesSortOrder): List<NoteSummary> =
        when (sortOrder) {
            NotesSortOrder.UPDATED_DESC -> notes.sortedByDescending { it.updatedAt }
            NotesSortOrder.CREATED_DESC -> notes.sortedByDescending { it.createdAt }
            NotesSortOrder.TITLE_ASC -> notes.sortedBy { it.title.ifBlank { "\uFFFF" }.lowercase() }
            NotesSortOrder.WORD_COUNT_DESC -> notes.sortedByDescending { it.wordCount }
        }

    fun setViewFilter(filter: NotesViewFilter) {
        localFilter.update {
            it.copy(viewFilter = filter, selectedNoteIds = emptySet())
        }
    }

    fun selectFolderFilter(folderId: String?) {
        localFilter.update {
            val next = if (it.folderId == folderId) null else folderId
            it.copy(folderId = next, selectedNoteIds = emptySet())
        }
    }

    fun selectTagFilter(tagId: String?) {
        localFilter.update {
            val next = if (it.tagId == tagId) null else tagId
            it.copy(tagId = next, selectedNoteIds = emptySet())
        }
    }

    fun toggleLayoutMode() {
        val next = if (uiState.value.layoutMode == NotesLayoutMode.MASONRY) {
            NotesLayoutMode.LIST
        } else {
            NotesLayoutMode.MASONRY
        }
        viewModelScope.launch {
            preferencesRepository.setLayoutMode(next)
        }
    }

    fun setSortOrder(order: NotesSortOrder) {
        viewModelScope.launch {
            preferencesRepository.setSortOrder(order)
        }
    }

    fun toggleNoteSelection(noteId: String) {
        localFilter.update { current ->
            val updated = if (noteId in current.selectedNoteIds) {
                current.selectedNoteIds - noteId
            } else {
                current.selectedNoteIds + noteId
            }
            current.copy(selectedNoteIds = updated)
        }
    }

    fun selectAllVisible() {
        val state = uiState.value
        val allIds = (state.pinnedNotes + state.recentNotes + state.allOtherNotes).mapTo(HashSet()) { it.id }
        localFilter.update { it.copy(selectedNoteIds = allIds) }
    }

    fun clearSelection() {
        localFilter.update { it.copy(selectedNoteIds = emptySet()) }
    }

    fun createNewNote(
        templateId: NoteTemplateId = uiState.value.defaultTemplateId,
        isArabic: Boolean = false,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val folderId = state.selectedFolderId ?: state.defaultFolderId
            val built = NoteTemplateFactory.build(templateId, isArabic = isArabic)
            val noteId = notesRepository.createNote(
                folderId = folderId,
                initialTitle = built.title,
                initialBlocks = built.blocks
            )
            onCreated(noteId)
        }
    }

    fun importMarkdownFile(uri: Uri, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            backupAndExportManager.readMarkdownFromUri(uri)
                .onSuccess { (title, blocks) ->
                    val state = uiState.value
                    val folderId = state.selectedFolderId ?: state.defaultFolderId
                    val noteId = notesRepository.createNote(
                        folderId = folderId,
                        initialTitle = title,
                        initialBlocks = blocks
                    )
                    onCreated(noteId)
                }
                .onFailure { err ->
                    _messages.tryEmit(err.message ?: "Import failed")
                }
        }
    }

    // --- Batch Multi-Select Actions ---

    fun togglePinSelected() {
        val state = uiState.value
        val ids = state.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        val visible = state.pinnedNotes + state.recentNotes + state.allOtherNotes
        val selectedNotes = visible.filter { it.id in state.selectedNoteIds }
        val shouldPin = selectedNotes.any { !it.isPinned }
        viewModelScope.launch {
            notesRepository.setPinned(ids, shouldPin)
            clearSelection()
        }
    }

    fun moveSelectedToFolder(folderId: String?) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            notesRepository.moveNotesToFolder(ids, folderId)
            clearSelection()
        }
    }

    fun archiveOrUnarchiveSelected() {
        val state = uiState.value
        val ids = state.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        val targetArchive = state.viewFilter != NotesViewFilter.ARCHIVED
        viewModelScope.launch {
            notesRepository.setArchived(ids, targetArchive)
            clearSelection()
        }
    }

    fun moveSelectedToTrash() {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            notesRepository.moveToTrash(ids)
            clearSelection()
        }
    }

    fun restoreSelectedFromTrash() {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            notesRepository.restoreFromTrash(ids)
            clearSelection()
        }
    }

    fun deleteSelectedPermanently() {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            notesRepository.deletePermanently(ids)
            clearSelection()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            notesRepository.emptyTrash()
            clearSelection()
        }
    }

    fun resolveAttachmentFile(relativePath: String): File =
        notesRepository.resolveAttachmentFilePath(relativePath)
}
