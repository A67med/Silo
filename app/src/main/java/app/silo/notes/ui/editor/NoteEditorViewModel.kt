package app.silo.notes.ui.editor

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.silo.notes.core.FormatUtils
import app.silo.notes.data.local.BackupAndExportManager
import app.silo.notes.data.local.SessionDraftStore
import app.silo.notes.domain.model.BlockAlignment
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.ImageAttachment
import app.silo.notes.domain.model.ImageLayoutConfig
import app.silo.notes.domain.model.InlineSpanOps
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.domain.model.Tag
import app.silo.notes.domain.model.UserPreferences
import app.silo.notes.domain.repository.NotesRepository
import app.silo.notes.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject

enum class EditorSaveStatus {
    LOADING,
    SAVED,
    SAVING
}

enum class NoteExportFormat {
    MARKDOWN,
    PLAIN_TEXT,
    BUNDLE_ZIP
}

sealed interface EditorUiEvent {
    data object NavigateBack : EditorUiEvent
    data class OpenNote(val noteId: String) : EditorUiEvent
    data class ShowMessage(val message: String, val isError: Boolean = false) : EditorUiEvent
}

data class NoteEditorUiState(
    val noteId: String = "",
    val isLoaded: Boolean = false,
    val document: EditorDocumentSnapshot = EditorDocumentSnapshot(),
    val folderId: String? = null,
    val folderName: String? = null,
    val folderColorKey: String? = null,
    val assignedTags: List<Tag> = emptyList(),
    val attachments: Map<String, ImageAttachment> = emptyMap(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val isLocked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val saveStatus: EditorSaveStatus = EditorSaveStatus.LOADING,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeInlineStyles: Set<InlineStyle> = emptySet(),
    val wordCount: Int = 0,
    val charCount: Int = 0,
    val readingTimeMinutes: Int = 0,
    val isReadingMode: Boolean = false,
    val isFocusMode: Boolean = false
)

@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val notesRepository: NotesRepository,
    preferencesRepository: PreferencesRepository,
    private val draftStore: SessionDraftStore,
    private val exportManager: BackupAndExportManager
) : ViewModel() {

    private val noteId: String = checkNotNull(savedStateHandle["noteId"])
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    private val history = EditorUndoHistory()

    private var debounceSaveJob: Job? = null
    private var hasDirtyChanges = false

    private val _uiState = MutableStateFlow(NoteEditorUiState(noteId = noteId))
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<EditorUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<EditorUiEvent> = _events.asSharedFlow()

    val allFolders: StateFlow<List<Folder>> = notesRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<Tag>> = notesRepository.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    init {
        loadInitialNote()
        observeExternalMetadataUpdates()
    }

    private fun loadInitialNote() {
        viewModelScope.launch {
            val detail = notesRepository.getNoteDetail(noteId)
            if (detail == null) {
                _events.tryEmit(EditorUiEvent.NavigateBack)
                return@launch
            }

            val recoveredDraft = draftStore.readDraftIfNewer(noteId, detail.note.updatedAt)
            val initialTitle = recoveredDraft?.first ?: detail.note.title
            val initialBlocks = (recoveredDraft?.second ?: detail.blocks)
                .sortedBy { it.position }
                .map { EditableBlockState.fromDomain(it) }
                .ifEmpty { listOf(EditableBlockState(id = java.util.UUID.randomUUID().toString(), type = BlockType.BODY)) }

            val firstTextBlock = initialBlocks.firstOrNull { it.type.isTextual }
            val doc = EditorDocumentSnapshot(
                title = initialTitle,
                blocks = initialBlocks,
                focusedBlockId = if (initialTitle.isEmpty()) null else firstTextBlock?.id,
                selectionStart = firstTextBlock?.text?.length ?: 0,
                selectionEnd = firstTextBlock?.text?.length ?: 0,
                externalSyncRevision = 1L
            )
            history.reset()

            val (words, chars) = computeDocMetrics(doc)
            _uiState.update { state ->
                state.copy(
                    isLoaded = true,
                    document = doc,
                    folderId = detail.note.folderId,
                    folderName = detail.note.folderName,
                    folderColorKey = detail.note.folderColorKey,
                    assignedTags = detail.note.tags,
                    attachments = detail.attachments,
                    isPinned = detail.note.isPinned,
                    isFavorite = detail.note.isFavorite,
                    isArchived = detail.note.isArchived,
                    isTrashed = detail.note.isTrashed,
                    isLocked = detail.note.isLocked,
                    createdAt = detail.note.createdAt,
                    updatedAt = detail.note.updatedAt,
                    saveStatus = EditorSaveStatus.SAVED,
                    wordCount = words,
                    charCount = chars,
                    readingTimeMinutes = FormatUtils.estimateReadingTimeMinutes(words)
                )
            }

            if (recoveredDraft != null) {
                hasDirtyChanges = true
                persistNow()
            }
        }
    }

    private fun observeExternalMetadataUpdates() {
        viewModelScope.launch {
            notesRepository.observeNoteDetail(noteId).collect { detail ->
                if (detail == null) return@collect
                _uiState.update { state ->
                    if (!state.isLoaded) state
                    else state.copy(
                        folderId = detail.note.folderId,
                        folderName = detail.note.folderName,
                        folderColorKey = detail.note.folderColorKey,
                        assignedTags = detail.note.tags,
                        attachments = state.attachments + detail.attachments,
                        isPinned = detail.note.isPinned,
                        isFavorite = detail.note.isFavorite,
                        isArchived = detail.note.isArchived,
                        isTrashed = detail.note.isTrashed,
                        isLocked = detail.note.isLocked,
                        createdAt = detail.note.createdAt,
                        updatedAt = maxOf(state.updatedAt, detail.note.updatedAt)
                    )
                }
            }
        }
    }

    fun toggleReadingMode() {
        _uiState.update { it.copy(isReadingMode = !it.isReadingMode) }
    }

    fun toggleFocusMode() {
        _uiState.update { it.copy(isFocusMode = !it.isFocusMode) }
    }

    fun onTitleChange(newTitle: String) {
        val current = _uiState.value.document
        if (current.title == newTitle) return
        history.recordBeforeMutation(current, isStructural = false, activeBlockId = "__title__")
        val updated = EditorStateReducer.updateTitle(current, newTitle)
        commitDocumentToMemory(updated, immediatePersist = false)
    }

    fun onTitleFocused() {
        val current = _uiState.value.document
        val updated = EditorStateReducer.updateFocusAndSelection(current, null, 0, 0)
        _uiState.update {
            it.copy(document = updated, activeInlineStyles = emptySet())
        }
    }

    fun onBlockFocusAndSelection(blockId: String, selStart: Int, selEnd: Int) {
        val current = _uiState.value.document
        val updated = EditorStateReducer.updateFocusAndSelection(current, blockId, selStart, selEnd)
        _uiState.update {
            it.copy(document = updated, activeInlineStyles = computeActiveStyles(updated))
        }
    }

    fun onBlockTextChanged(blockId: String, newText: String, selStart: Int, selEnd: Int) {
        val current = _uiState.value.document
        val existingBlock = current.blocks.firstOrNull { it.id == blockId } ?: return
        if (existingBlock.text == newText) {
            onBlockFocusAndSelection(blockId, selStart, selEnd)
            return
        }

        val willSplit = newText.contains('\n') &&
            existingBlock.type != BlockType.IMAGE &&
            !existingBlock.type.allowsMultilineInsideBlock
        history.recordBeforeMutation(
            previous = current,
            isStructural = willSplit,
            activeBlockId = blockId
        )

        val outcome = EditorStateReducer.applyTextChange(
            snapshot = current,
            blockId = blockId,
            newText = newText,
            newSelStart = selStart,
            newSelEnd = selEnd,
            autoContinueLists = preferences.value.autoContinueLists,
            markdownShortcutsEnabled = preferences.value.markdownShortcutsEnabled
        )
        commitDocumentToMemory(outcome.snapshot, immediatePersist = outcome.isStructural)
    }

    fun onBackspaceAtBlockStart(blockId: String): Boolean {
        val current = _uiState.value.document
        val outcome = EditorStateReducer.handleBackspaceAtBlockStart(current, blockId)
        if (!outcome.isStructural) return false
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        commitDocumentToMemory(outcome.snapshot, immediatePersist = true)
        return true
    }

    fun onToggleChecklist(blockId: String) {
        val current = _uiState.value.document
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        val updated = EditorStateReducer.toggleChecklist(current, blockId)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onChangeBlockType(targetType: BlockType) {
        val current = _uiState.value.document
        val blockId = current.focusedBlockId ?: current.blocks.lastOrNull()?.id ?: return
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        val updated = EditorStateReducer.changeBlockType(current, blockId, targetType)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onChangeBlockAlignment(alignment: BlockAlignment) {
        val current = _uiState.value.document
        val blockId = current.focusedBlockId ?: return
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        val updated = EditorStateReducer.setBlockAlignment(current, blockId, alignment)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onToggleInlineStyle(style: InlineStyle) {
        val current = _uiState.value.document
        val blockId = current.focusedBlockId ?: return
        val isSelection = current.selectionStart != current.selectionEnd
        if (isSelection) {
            history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        }
        val updated = EditorStateReducer.toggleInlineStyle(current, style)
        if (isSelection) {
            commitDocumentToMemory(updated, immediatePersist = true)
        } else {
            _uiState.update {
                it.copy(
                    document = updated,
                    activeInlineStyles = computeActiveStyles(updated)
                )
            }
        }
    }

    fun onApplyLink(url: String, label: String?) {
        val current = _uiState.value.document
        val blockId = current.focusedBlockId ?: current.blocks.lastOrNull { it.type.isTextual }?.id ?: return
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        val updated = EditorStateReducer.applyLink(current, url, label)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onUpdateImageLayout(blockId: String, layout: ImageLayoutConfig) {
        val current = _uiState.value.document
        val existing = current.blocks.firstOrNull { it.id == blockId } ?: return
        if (existing.imageLayout == layout.normalized()) return
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        val updated = EditorStateReducer.updateImageLayout(current, blockId, layout)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onInsertBlock(type: BlockType) {
        val current = _uiState.value.document
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = current.focusedBlockId)
        val updated = EditorStateReducer.insertBlock(current, type)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onMoveFocusedBlock(delta: Int) {
        val current = _uiState.value.document
        val blockId = current.focusedBlockId ?: return
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = blockId)
        val updated = EditorStateReducer.moveBlock(current, blockId, delta)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onDeleteBlock(blockId: String? = _uiState.value.document.focusedBlockId) {
        val targetId = blockId ?: return
        val current = _uiState.value.document
        history.recordBeforeMutation(current, isStructural = true, activeBlockId = targetId)
        val updated = EditorStateReducer.deleteBlock(current, targetId)
        commitDocumentToMemory(updated, immediatePersist = true)
    }

    fun onUndo() {
        val current = _uiState.value.document
        val restored = history.undo(current) ?: return
        commitDocumentToMemory(restored, immediatePersist = true)
    }

    fun onRedo() {
        val current = _uiState.value.document
        val restored = history.redo(current) ?: return
        commitDocumentToMemory(restored, immediatePersist = true)
    }

    fun onImportImage(uri: Uri, replaceBlockId: String? = null) {
        viewModelScope.launch {
            notesRepository.importImage(uri)
                .onSuccess { attachment ->
                    _uiState.update { state ->
                        state.copy(attachments = state.attachments + (attachment.id to attachment))
                    }
                    val current = _uiState.value.document
                    history.recordBeforeMutation(current, isStructural = true, activeBlockId = replaceBlockId ?: current.focusedBlockId)
                    val updated = if (replaceBlockId != null) {
                        EditorStateReducer.replaceImageAttachment(current, replaceBlockId, attachment.id)
                    } else {
                        EditorStateReducer.insertBlock(
                            snapshot = current,
                            newType = BlockType.IMAGE,
                            attachmentId = attachment.id
                        )
                    }
                    commitDocumentToMemory(updated, immediatePersist = true)
                }
                .onFailure { err ->
                    _events.tryEmit(EditorUiEvent.ShowMessage(err.message ?: "Image import failed", isError = true))
                }
        }
    }

    fun resolveAttachmentFile(relativePath: String): File =
        notesRepository.resolveAttachmentFilePath(relativePath)

    // --- Metadata & Organization ---

    fun togglePinned() {
        val target = !_uiState.value.isPinned
        viewModelScope.launch {
            notesRepository.setPinned(listOf(noteId), target)
        }
    }

    fun toggleFavorite() {
        val target = !_uiState.value.isFavorite
        viewModelScope.launch {
            notesRepository.setFavorite(listOf(noteId), target)
        }
    }

    fun toggleLocked(messageOnToggle: String) {
        val target = !_uiState.value.isLocked
        viewModelScope.launch {
            notesRepository.setLocked(listOf(noteId), target)
            _events.tryEmit(EditorUiEvent.ShowMessage(messageOnToggle))
        }
    }

    fun duplicateCurrentNote() {
        viewModelScope.launch {
            flushPendingSave()
            val copyId = notesRepository.duplicateNote(noteId)
            if (copyId != null) {
                _events.tryEmit(EditorUiEvent.OpenNote(copyId))
            }
        }
    }

    fun toggleArchived() {
        val target = !_uiState.value.isArchived
        viewModelScope.launch {
            flushPendingSave()
            notesRepository.setArchived(listOf(noteId), target)
            if (target) {
                _events.tryEmit(EditorUiEvent.NavigateBack)
            }
        }
    }

    fun moveToTrash() {
        viewModelScope.launch {
            flushPendingSave()
            notesRepository.moveToTrash(listOf(noteId))
            _events.tryEmit(EditorUiEvent.NavigateBack)
        }
    }

    fun restoreFromTrash() {
        viewModelScope.launch {
            notesRepository.restoreFromTrash(listOf(noteId))
        }
    }

    fun deletePermanently() {
        viewModelScope.launch {
            debounceSaveJob?.cancel()
            hasDirtyChanges = false
            draftStore.clearDraft(noteId)
            notesRepository.deletePermanently(listOf(noteId))
            _events.tryEmit(EditorUiEvent.NavigateBack)
        }
    }

    fun assignFolder(folderId: String?) {
        viewModelScope.launch {
            notesRepository.moveNotesToFolder(listOf(noteId), folderId)
        }
    }

    fun toggleTagOnNote(tagId: String) {
        viewModelScope.launch {
            val currentIds = _uiState.value.assignedTags.map { it.id }
            val nextIds = if (tagId in currentIds) currentIds - tagId else currentIds + tagId
            notesRepository.setNoteTags(noteId, nextIds)
        }
    }

    fun createAndAssignTag(name: String, colorKey: String = "ember") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val ignored = runCatching {
                val created = notesRepository.createOrGetTag(trimmed, colorKey)
                val currentIds = _uiState.value.assignedTags.map { it.id }
                if (created.id !in currentIds) {
                    notesRepository.setNoteTags(noteId, currentIds + created.id)
                }
            }
            ignored.getOrNull()
        }
    }

    // --- Export ---

    fun exportNote(format: NoteExportFormat, destinationUri: Uri, successLabel: String) {
        viewModelScope.launch {
            flushPendingSave()
            val detail = notesRepository.getNoteDetail(noteId) ?: return@launch
            val result = when (format) {
                NoteExportFormat.MARKDOWN -> exportManager.exportNoteMarkdown(detail, destinationUri)
                NoteExportFormat.PLAIN_TEXT -> exportManager.exportNotePlainText(detail, destinationUri)
                NoteExportFormat.BUNDLE_ZIP -> exportManager.exportNoteBundleZip(detail, destinationUri)
            }
            result
                .onSuccess { _events.tryEmit(EditorUiEvent.ShowMessage(successLabel)) }
                .onFailure { _events.tryEmit(EditorUiEvent.ShowMessage(it.message ?: "Export failed", isError = true)) }
        }
    }

    // --- Auto-save & Lifecycle Safety ---

    private fun computeActiveStyles(doc: EditorDocumentSnapshot): Set<InlineStyle> {
        val focused = doc.focusedBlock ?: return emptySet()
        return if (doc.selectionStart != doc.selectionEnd) {
            InlineSpanOps.activeStylesAt(focused.spans, doc.selectionStart, doc.selectionEnd)
        } else {
            InlineSpanOps.activeStylesAt(focused.spans, doc.selectionStart, doc.selectionEnd) + doc.pendingTypingStyles
        }
    }

    private fun commitDocumentToMemory(
        updated: EditorDocumentSnapshot,
        immediatePersist: Boolean
    ) {
        val (words, chars) = computeDocMetrics(updated)
        hasDirtyChanges = true
        _uiState.update { state ->
            state.copy(
                document = updated,
                saveStatus = EditorSaveStatus.SAVING,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                activeInlineStyles = computeActiveStyles(updated),
                wordCount = words,
                charCount = chars,
                readingTimeMinutes = FormatUtils.estimateReadingTimeMinutes(words)
            )
        }

        val domainBlocks = updated.blocks.mapIndexed { index, b -> b.toDomain(noteId, index) }
        persistenceScope.launch {
            draftStore.writeDraft(noteId, updated.title, domainBlocks)
        }

        debounceSaveJob?.cancel()
        if (immediatePersist) {
            debounceSaveJob = viewModelScope.launch { persistNow() }
        } else {
            debounceSaveJob = viewModelScope.launch {
                delay(AUTO_SAVE_DEBOUNCE_MS)
                persistNow()
            }
        }
    }

    private suspend fun persistNow() {
        saveMutex.withLock {
            if (!hasDirtyChanges || !_uiState.value.isLoaded) {
                _uiState.update { it.copy(saveStatus = EditorSaveStatus.SAVED) }
                return
            }
            val snap = _uiState.value.document
            val blocks = snap.blocks.mapIndexed { index, b -> b.toDomain(noteId, index) }
            notesRepository.saveNoteGraph(
                noteId = noteId,
                title = snap.title,
                blocks = blocks,
                touchUpdatedAt = true
            )
            draftStore.clearDraft(noteId)
            hasDirtyChanges = false
            _uiState.update {
                it.copy(
                    saveStatus = EditorSaveStatus.SAVED,
                    updatedAt = System.currentTimeMillis()
                )
            }
        }
    }

    fun flushPendingSave() {
        debounceSaveJob?.cancel()
        if (!hasDirtyChanges || !_uiState.value.isLoaded) return
        val snap = _uiState.value.document
        val blocks = snap.blocks.mapIndexed { index, b -> b.toDomain(noteId, index) }
        persistenceScope.launch(NonCancellable) {
            saveMutex.withLock {
                if (!hasDirtyChanges) return@withLock
                notesRepository.saveNoteGraph(
                    noteId = noteId,
                    title = snap.title,
                    blocks = blocks,
                    touchUpdatedAt = true
                )
                draftStore.clearDraft(noteId)
                hasDirtyChanges = false
            }
        }
    }

    override fun onCleared() {
        flushPendingSave()
    }

    private fun computeDocMetrics(doc: EditorDocumentSnapshot): Pair<Int, Int> {
        val text = buildString {
            if (doc.title.isNotBlank()) append(doc.title).append(' ')
            doc.blocks.forEach { b ->
                if (b.text.isNotBlank()) append(b.text).append(' ')
            }
        }
        val words = FormatUtils.countWords(text)
        val chars = text.trim().length
        return words to chars
    }

    companion object {
        private const val AUTO_SAVE_DEBOUNCE_MS = 400L
    }
}
