@file:Suppress("DEPRECATION")

package app.silo.notes.ui.screens.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silo.notes.R
import app.silo.notes.core.BidiTextUtils
import app.silo.notes.core.BiometricLockHelper
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.SearchStatusFilter
import app.silo.notes.ui.components.SiloEmptyState
import app.silo.notes.ui.components.SiloNoteCard
import app.silo.notes.ui.screens.home.SiloFilterPill
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.SiloTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onOpenNote: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isDark = SiloTheme.mode.isDark
    val context = LocalContext.current
    val appLayoutDir = LocalLayoutDirection.current
    val unlockTitle = stringResource(R.string.biometric_unlock_title)
    val unlockSubtitle = stringResource(R.string.biometric_unlock_subtitle)
    val cancelLabel = stringResource(R.string.action_cancel)
    val queryDir = BidiTextUtils.resolveLayoutDirection(state.query, appLayoutDir)
    val queryTextDir = BidiTextUtils.resolveTextDirection(state.query, queryDir)

    Scaffold(
        containerColor = SiloTheme.colors.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = SiloTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                // Tactile local search bar
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SiloTheme.spacing.lg),
                    shape = SiloTheme.radius.lg,
                    color = SiloTheme.colors.surface1,
                    border = BorderStroke(1.dp, SiloTheme.colors.borderStrong)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SiloTheme.spacing.md, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = SiloTheme.colors.accent,
                            modifier = Modifier.size(SiloTheme.iconSizes.md)
                        )
                        BasicTextField(
                            value = state.query,
                            onValueChange = viewModel::onQueryChange,
                            singleLine = true,
                            textStyle = SiloTheme.typography.bodyLarge.copy(
                                color = SiloTheme.colors.textPrimary,
                                textDirection = queryTextDir,
                                textAlign = TextAlign.Start
                            ),
                            cursorBrush = SolidColor(SiloTheme.colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { viewModel.onSubmitQuery() }),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (state.query.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.search_placeholder),
                                            style = SiloTheme.typography.bodyLarge,
                                            color = SiloTheme.colors.textMuted
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                        if (state.query.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.onQueryChange("") },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.search_clear),
                                    tint = SiloTheme.colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Filters row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = SiloTheme.spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                ) {
                    SearchStatusFilter.entries.forEach { sf ->
                        val label = stringResource(
                            when (sf) {
                                SearchStatusFilter.ACTIVE -> R.string.search_status_active
                                SearchStatusFilter.ARCHIVED -> R.string.search_status_archived
                                SearchStatusFilter.TRASHED -> R.string.search_status_trashed
                                SearchStatusFilter.ALL -> R.string.search_status_all
                            }
                        )
                        SiloFilterPill(
                            label = label,
                            selected = state.statusFilter == sf,
                            onClick = { viewModel.setStatusFilter(sf) }
                        )
                    }

                    state.folders.forEach { folder ->
                        SiloFilterPill(
                            label = folder.name,
                            selected = state.selectedFolderId == folder.id,
                            dotColor = AccentSwatch.fromKey(folder.colorKey).resolve(isDark),
                            onClick = { viewModel.toggleFolderFilter(folder.id) }
                        )
                    }

                    state.tags.forEach { tag ->
                        SiloFilterPill(
                            label = "#${tag.name}",
                            selected = state.selectedTagId == tag.id,
                            onClick = { viewModel.toggleTagFilter(tag.id) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (!state.hasActiveCriteria) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = SiloTheme.spacing.lg,
                    end = SiloTheme.spacing.lg,
                    top = SiloTheme.spacing.lg,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
            ) {
                if (state.recentSearches.isNotEmpty()) {
                    item(key = "__recent_searches__") {
                        Column(verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.search_recent),
                                    style = SiloTheme.typography.labelMedium,
                                    color = SiloTheme.colors.textSecondary
                                )
                                TextButton(onClick = viewModel::clearRecentSearches) {
                                    Text(
                                        text = stringResource(R.string.search_clear_recent),
                                        style = SiloTheme.typography.labelSmall,
                                        color = SiloTheme.colors.textMuted
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                            ) {
                                state.recentSearches.forEach { term ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(SiloTheme.radius.pill)
                                            .clickable { viewModel.applyRecentSearch(term) },
                                        shape = SiloTheme.radius.pill,
                                        color = SiloTheme.colors.surface1,
                                        border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.History,
                                                contentDescription = null,
                                                tint = SiloTheme.colors.textMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = term,
                                                style = SiloTheme.typography.labelMedium,
                                                color = SiloTheme.colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "__idle_empty__") {
                    SiloEmptyState(
                        title = stringResource(R.string.empty_search_idle_title),
                        body = stringResource(R.string.empty_search_idle_body),
                        icon = Icons.Outlined.Search
                    )
                }
            }
        } else if (state.results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                SiloEmptyState(
                    title = stringResource(R.string.empty_search_no_results_title),
                    body = stringResource(R.string.empty_search_no_results_body),
                    icon = Icons.Outlined.Search
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = SiloTheme.spacing.lg,
                    end = SiloTheme.spacing.lg,
                    top = SiloTheme.spacing.md,
                    bottom = 136.dp
                ),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                item(key = "__results_count__") {
                    Text(
                        text = stringResource(R.string.search_results_count, state.results.size),
                        style = SiloTheme.typography.labelSmall,
                        color = SiloTheme.colors.textMuted
                    )
                }

                items(state.results, key = { it.note.id }) { item ->
                    val openResult: () -> Unit = {
                        viewModel.recordAndOpenResult()
                        if (item.note.isLocked) {
                            BiometricLockHelper.authenticateToUnlock(
                                context = context,
                                title = unlockTitle,
                                subtitle = unlockSubtitle,
                                cancelLabel = cancelLabel,
                                onAuthenticated = { onOpenNote(item.note.id) },
                                onError = {}
                            )
                        } else {
                            onOpenNote(item.note.id)
                        }
                    }
                    SiloNoteCard(
                        note = item.note,
                        layoutMode = NotesLayoutMode.LIST,
                        selectionMode = false,
                        isSelected = false,
                        resolveFile = viewModel::resolveAttachmentFile,
                        highlightQuery = state.query,
                        overrideSnippet = item.matchedSnippet,
                        onClick = openResult,
                        onLongClick = openResult,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}
