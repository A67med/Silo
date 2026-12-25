package app.silo.notes.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.SearchResultItem
import app.silo.notes.domain.model.SearchStatusFilter
import app.silo.notes.domain.model.Tag
import app.silo.notes.domain.repository.NotesRepository
import app.silo.notes.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val statusFilter: SearchStatusFilter = SearchStatusFilter.ACTIVE,
    val selectedFolderId: String? = null,
    val selectedTagId: String? = null,
    val results: List<SearchResultItem> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val hasActiveCriteria: Boolean = false
)

private data class SearchCriteria(
    val query: String = "",
    val status: SearchStatusFilter = SearchStatusFilter.ACTIVE,
    val folderId: String? = null,
    val tagId: String? = null
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val notesRepository: NotesRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val criteria = MutableStateFlow(SearchCriteria())

    private val searchResultsFlow = combine(
        criteria.debounce(150L),
        notesRepository.observeAllNotes()
    ) { crit, _ -> crit }
        .flatMapLatest { crit ->
            flow {
                val hasAnyCriteria = crit.query.isNotBlank() ||
                    crit.folderId != null ||
                    crit.tagId != null ||
                    crit.status != SearchStatusFilter.ACTIVE

                if (!hasAnyCriteria) {
                    emit(emptyList())
                } else {
                    emit(
                        notesRepository.searchNotes(
                            query = crit.query,
                            statusFilter = crit.status,
                            folderId = crit.folderId,
                            tagId = crit.tagId
                        )
                    )
                }
            }
        }

    val uiState: StateFlow<SearchUiState> = combine(
        criteria,
        searchResultsFlow,
        notesRepository.observeFolders(),
        notesRepository.observeTags(),
        preferencesRepository.preferences
    ) { crit, results, folders, tags, prefs ->
        val hasCriteria = crit.query.isNotBlank() ||
            crit.folderId != null ||
            crit.tagId != null ||
            crit.status != SearchStatusFilter.ACTIVE

        SearchUiState(
            query = crit.query,
            statusFilter = crit.status,
            selectedFolderId = crit.folderId,
            selectedTagId = crit.tagId,
            results = results,
            folders = folders,
            tags = tags,
            recentSearches = prefs.recentSearches,
            hasActiveCriteria = hasCriteria
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun onQueryChange(newQuery: String) {
        criteria.update { it.copy(query = newQuery) }
    }

    fun onSubmitQuery() {
        val q = criteria.value.query.trim()
        if (q.length >= 2) {
            viewModelScope.launch {
                preferencesRepository.addRecentSearch(q)
            }
        }
    }

    fun applyRecentSearch(query: String) {
        criteria.update { it.copy(query = query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearches()
        }
    }

    fun setStatusFilter(filter: SearchStatusFilter) {
        criteria.update { it.copy(status = filter) }
    }

    fun toggleFolderFilter(folderId: String) {
        criteria.update {
            it.copy(folderId = if (it.folderId == folderId) null else folderId)
        }
    }

    fun toggleTagFilter(tagId: String) {
        criteria.update {
            it.copy(tagId = if (it.tagId == tagId) null else tagId)
        }
    }

    fun recordAndOpenResult() {
        onSubmitQuery()
    }

    fun resolveAttachmentFile(relativePath: String): File =
        notesRepository.resolveAttachmentFilePath(relativePath)
}
