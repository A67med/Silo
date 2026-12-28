package app.silo.notes.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.silo.notes.data.local.BackupAndExportManager
import app.silo.notes.data.local.BackupRestoreMode
import app.silo.notes.data.local.ValidatedBackupPreview
import app.silo.notes.domain.model.AppLanguage
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesSortOrder
import app.silo.notes.domain.model.StorageStats
import app.silo.notes.domain.model.UserPreferences
import app.silo.notes.domain.repository.NotesRepository
import app.silo.notes.domain.repository.PreferencesRepository
import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloFontScale
import app.silo.notes.ui.theme.SiloFontStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloLineSpacing
import app.silo.notes.ui.theme.SiloNavBarStyle
import app.silo.notes.ui.theme.SiloParagraphSpacing
import app.silo.notes.ui.theme.SiloThemeMode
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
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val folders: List<Folder> = emptyList(),
    val storageStats: StorageStats = StorageStats(0L, 0L, 0, 0),
    val pendingRestorePreview: ValidatedBackupPreview? = null,
    val isBusy: Boolean = false
)

sealed interface SettingsEvent {
    data object BackupSaved : SettingsEvent
    data class BackupRestored(val notesCount: Int) : SettingsEvent
    data class BackupError(val reason: String) : SettingsEvent
    data class OrphansCleaned(val count: Int) : SettingsEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val notesRepository: NotesRepository,
    private val backupManager: BackupAndExportManager
) : ViewModel() {

    private val pendingPreview = MutableStateFlow<ValidatedBackupPreview?>(null)
    private val busy = MutableStateFlow(false)

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        notesRepository.observeFolders(),
        notesRepository.observeStorageStats(),
        pendingPreview,
        busy
    ) { prefs, folders, stats, preview, isBusy ->
        SettingsUiState(
            preferences = prefs,
            folders = folders,
            storageStats = stats,
            pendingRestorePreview = preview,
            isBusy = isBusy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setThemeMode(mode: SiloThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAccentPreset(preset: SiloAccentPreset) {
        viewModelScope.launch { preferencesRepository.setAccentPreset(preset) }
    }

    fun setFontStyle(style: SiloFontStyle) {
        viewModelScope.launch { preferencesRepository.setFontStyle(style) }
    }

    fun setFontScale(scale: SiloFontScale) {
        viewModelScope.launch { preferencesRepository.setFontScale(scale) }
    }

    fun setLineSpacing(spacing: SiloLineSpacing) {
        viewModelScope.launch { preferencesRepository.setLineSpacing(spacing) }
    }

    fun setParagraphSpacing(spacing: SiloParagraphSpacing) {
        viewModelScope.launch { preferencesRepository.setParagraphSpacing(spacing) }
    }

    fun setCardStyle(style: SiloCardStyle) {
        viewModelScope.launch { preferencesRepository.setCardStyle(style) }
    }

    fun setLayoutDensity(density: SiloLayoutDensity) {
        viewModelScope.launch { preferencesRepository.setLayoutDensity(density) }
    }

    fun setNavBarStyle(style: SiloNavBarStyle) {
        viewModelScope.launch { preferencesRepository.setNavBarStyle(style) }
    }

    fun setSortOrder(order: NotesSortOrder) {
        viewModelScope.launch { preferencesRepository.setSortOrder(order) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun setLayoutMode(mode: NotesLayoutMode) {
        viewModelScope.launch { preferencesRepository.setLayoutMode(mode) }
    }

    fun setDefaultFolderId(folderId: String?) {
        viewModelScope.launch { preferencesRepository.setDefaultFolderId(folderId) }
    }

    fun setDefaultTemplate(templateId: NoteTemplateId) {
        viewModelScope.launch { preferencesRepository.setDefaultTemplateId(templateId.storageKey) }
    }

    fun setShowNotePreviews(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowNotePreviews(enabled) }
    }

    fun setShowWordCount(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowWordCount(enabled) }
    }

    fun setShowReadingTime(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowReadingTime(enabled) }
    }

    fun setAutoContinueLists(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoContinueLists(enabled) }
    }

    fun setMarkdownShortcutsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMarkdownShortcutsEnabled(enabled) }
    }

    fun setShowToolbarByDefault(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowToolbarByDefault(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun createBackup(destinationUri: Uri) {
        viewModelScope.launch {
            busy.value = true
            backupManager.createFullBackup(destinationUri)
                .onSuccess { _events.tryEmit(SettingsEvent.BackupSaved) }
                .onFailure { _events.tryEmit(SettingsEvent.BackupError(it.message ?: "Backup failed")) }
            busy.value = false
        }
    }

    fun inspectBackupForRestore(sourceUri: Uri) {
        viewModelScope.launch {
            busy.value = true
            backupManager.validateBackup(sourceUri)
                .onSuccess { preview -> pendingPreview.value = preview }
                .onFailure { _events.tryEmit(SettingsEvent.BackupError(it.message ?: "Invalid backup")) }
            busy.value = false
        }
    }

    fun dismissRestorePreview() {
        pendingPreview.value = null
    }

    fun confirmRestore(mode: BackupRestoreMode) {
        val preview = pendingPreview.value ?: return
        pendingPreview.value = null
        viewModelScope.launch {
            busy.value = true
            backupManager.restoreBackup(preview.sourceUri, mode)
                .onSuccess { manifest -> _events.tryEmit(SettingsEvent.BackupRestored(manifest.notesCount)) }
                .onFailure { _events.tryEmit(SettingsEvent.BackupError(it.message ?: "Restore failed")) }
            busy.value = false
        }
    }

    fun cleanOrphanAttachments() {
        viewModelScope.launch {
            busy.value = true
            val removed = notesRepository.cleanOrphanedAttachments()
            _events.tryEmit(SettingsEvent.OrphansCleaned(removed))
            busy.value = false
        }
    }
}
