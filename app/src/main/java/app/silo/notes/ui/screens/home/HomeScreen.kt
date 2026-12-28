package app.silo.notes.ui.screens.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silo.notes.R
import app.silo.notes.core.BiometricLockHelper
import app.silo.notes.domain.model.NoteSummary
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesSortOrder
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.ui.components.ConfirmDestructiveDialog
import app.silo.notes.ui.components.MoveToFolderSheet
import app.silo.notes.ui.components.SiloEmptyState
import app.silo.notes.ui.components.SiloNoteCard
import app.silo.notes.ui.components.SiloWordmark
import app.silo.notes.ui.components.TemplatePickerSheet
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.siloPressableScale
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenNote: (String) -> Unit,
    onOpenSearch: () -> Unit,
    initialFilter: NotesViewFilter? = null,
    onConsumedInitialFilter: () -> Unit = {},
    quickAction: String? = null,
    onConsumedQuickAction: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tick = rememberSiloHaptics()
    val isRtlUi = LocalLayoutDirection.current == LayoutDirection.Rtl
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var pinnedCollapsed by rememberSaveable { mutableStateOf(false) }
    var showMoveFolderSheet by rememberSaveable { mutableStateOf(false) }
    var showTemplateSheet by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showConfirmDeleteSelected by rememberSaveable { mutableStateOf(false) }
    var showConfirmEmptyTrash by rememberSaveable { mutableStateOf(false) }

    val unlockTitle = stringResource(R.string.biometric_unlock_title)
    val unlockSubtitle = stringResource(R.string.biometric_unlock_subtitle)
    val cancelLabel = stringResource(R.string.action_cancel)

    val openNoteWithLockGuard: (NoteSummary) -> Unit = { note ->
        if (note.isLocked) {
            BiometricLockHelper.authenticateToUnlock(
                context = context,
                title = unlockTitle,
                subtitle = unlockSubtitle,
                cancelLabel = cancelLabel,
                onAuthenticated = { onOpenNote(note.id) },
                onError = { err ->
                    if (err.isNotBlank()) {
                        coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                    }
                }
            )
        } else {
            onOpenNote(note.id)
        }
    }

    val importMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importMarkdownFile(uri, onOpenNote)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(initialFilter) {
        if (initialFilter != null) {
            viewModel.setViewFilter(initialFilter)
            onConsumedInitialFilter()
        }
    }

    LaunchedEffect(quickAction) {
        when (quickAction) {
            "new_note" -> {
                onConsumedQuickAction()
                viewModel.createNewNote(isArabic = isRtlUi, onCreated = onOpenNote)
            }
            "new_checklist" -> {
                onConsumedQuickAction()
                viewModel.createNewNote(
                    templateId = NoteTemplateId.CHECKLIST,
                    isArabic = isRtlUi,
                    onCreated = onOpenNote
                )
            }
        }
    }

    BackHandler(enabled = state.isSelectionMode) {
        viewModel.clearSelection()
    }

    val gridGap = when (SiloTheme.density) {
        SiloLayoutDensity.COMPACT -> 8.dp
        SiloLayoutDensity.COMFORTABLE -> 12.dp
        SiloLayoutDensity.SPACIOUS -> 16.dp
    }

    Scaffold(
        containerColor = SiloTheme.colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(SiloTheme.colors.background)
            ) {
                AnimatedContent(
                    targetState = state.isSelectionMode,
                    label = "HomeTopBarMode"
                ) { inSelection ->
                    if (inSelection) {
                        SelectionActionBar(
                            selectedCount = state.selectedNoteIds.size,
                            viewFilter = state.viewFilter,
                            onClear = viewModel::clearSelection,
                            onSelectAll = viewModel::selectAllVisible,
                            onTogglePin = { tick(); viewModel.togglePinSelected() },
                            onMoveFolder = { showMoveFolderSheet = true },
                            onArchiveToggle = { tick(); viewModel.archiveOrUnarchiveSelected() },
                            onTrash = { tick(); viewModel.moveSelectedToTrash() },
                            onRestore = { tick(); viewModel.restoreSelectedFromTrash() },
                            onDeletePermanently = { showConfirmDeleteSelected = true }
                        )
                    } else {
                        StandardHomeTopBar(
                            layoutMode = state.layoutMode,
                            sortOrder = state.sortOrder,
                            showSortMenu = showSortMenu,
                            onShowSortMenuChange = { showSortMenu = it },
                            onSelectSortOrder = { tick(); viewModel.setSortOrder(it) },
                            isTrashView = state.viewFilter == NotesViewFilter.TRASH && state.totalMatchingCount > 0,
                            onOpenSearch = onOpenSearch,
                            onToggleLayout = { tick(); viewModel.toggleLayoutMode() },
                            onEmptyTrash = { showConfirmEmptyTrash = true }
                        )
                    }
                }

                FilterPillBar(
                    activeViewFilter = state.viewFilter,
                    folders = state.folders,
                    selectedFolderId = state.selectedFolderId,
                    tags = state.tags,
                    selectedTagId = state.selectedTagId,
                    onSelectViewFilter = { tick(); viewModel.setViewFilter(it) },
                    onSelectFolder = { tick(); viewModel.selectFolderFilter(it) },
                    onSelectTag = { tick(); viewModel.selectTagFilter(it) }
                )
            }
        },
        floatingActionButton = {
            if (!state.isSelectionMode && (state.viewFilter == NotesViewFilter.ALL || state.viewFilter == NotesViewFilter.FAVORITES)) {
                Row(
                    modifier = Modifier.padding(bottom = 82.dp),
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier
                            .size(46.dp)
                            .siloPressableScale()
                            .clip(CircleShape)
                            .clickable {
                                tick()
                                showTemplateSheet = true
                            },
                        shape = CircleShape,
                        color = SiloTheme.colors.surface2,
                        border = BorderStroke(1.dp, SiloTheme.colors.borderStrong),
                        shadowElevation = SiloTheme.elevation.raised
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesomeMosaic,
                                contentDescription = stringResource(R.string.templates_sheet_title),
                                tint = SiloTheme.colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            tick()
                            viewModel.createNewNote(isArabic = isRtlUi, onCreated = onOpenNote)
                        },
                        modifier = Modifier.siloPressableScale(),
                        shape = SiloTheme.radius.pill,
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SiloTheme.colors.accent,
                            contentColor = SiloTheme.colors.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(SiloTheme.iconSizes.md)
                        )
                        Spacer(modifier = Modifier.width(SiloTheme.spacing.sm))
                        Text(
                            text = stringResource(R.string.home_new_note),
                            style = SiloTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        if (state.totalMatchingCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                when (state.viewFilter) {
                    NotesViewFilter.ALL -> SiloEmptyState(
                        title = stringResource(R.string.empty_notes_title),
                        body = stringResource(R.string.empty_notes_body),
                        actionLabel = stringResource(R.string.empty_notes_cta),
                        onAction = { viewModel.createNewNote(isArabic = isRtlUi, onCreated = onOpenNote) }
                    )
                    NotesViewFilter.FAVORITES -> SiloEmptyState(
                        title = stringResource(R.string.empty_favorites_title),
                        body = stringResource(R.string.empty_favorites_body)
                    )
                    NotesViewFilter.ARCHIVED -> SiloEmptyState(
                        title = stringResource(R.string.empty_archive_title),
                        body = stringResource(R.string.empty_archive_body)
                    )
                    NotesViewFilter.TRASH -> SiloEmptyState(
                        title = stringResource(R.string.empty_trash_title),
                        body = stringResource(R.string.empty_trash_body)
                    )
                }
            }
        } else if (state.layoutMode == NotesLayoutMode.MASONRY) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = SiloTheme.spacing.lg,
                    end = SiloTheme.spacing.lg,
                    top = SiloTheme.spacing.sm,
                    bottom = 136.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(gridGap),
                verticalItemSpacing = gridGap
            ) {
                if (state.pinnedNotes.isNotEmpty()) {
                    item(key = "__pinned_header__", span = StaggeredGridItemSpan.FullLine) {
                        CollapsibleSectionHeader(
                            title = stringResource(R.string.home_section_pinned),
                            count = state.pinnedNotes.size,
                            collapsed = pinnedCollapsed,
                            onToggle = { pinnedCollapsed = !pinnedCollapsed }
                        )
                    }
                    if (!pinnedCollapsed) {
                        items(state.pinnedNotes, key = { "pin_${it.id}" }) { note ->
                            NoteItemBound(
                                note = note,
                                state = state,
                                viewModel = viewModel,
                                onOpenNote = openNoteWithLockGuard,
                                onLongPress = { tick(); viewModel.toggleNoteSelection(note.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                if (state.recentNotes.isNotEmpty()) {
                    item(key = "__recent_header__", span = StaggeredGridItemSpan.FullLine) {
                        SectionHeaderLabel(text = stringResource(R.string.home_section_recent))
                    }
                    items(state.recentNotes, key = { "rec_${it.id}" }) { note ->
                        NoteItemBound(
                            note = note,
                            state = state,
                            viewModel = viewModel,
                            onOpenNote = openNoteWithLockGuard,
                            onLongPress = { tick(); viewModel.toggleNoteSelection(note.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                if (state.allOtherNotes.isNotEmpty()) {
                    if (state.pinnedNotes.isNotEmpty() || state.recentNotes.isNotEmpty()) {
                        item(key = "__all_header__", span = StaggeredGridItemSpan.FullLine) {
                            SectionHeaderLabel(text = stringResource(R.string.home_section_all))
                        }
                    }
                    items(state.allOtherNotes, key = { it.id }) { note ->
                        NoteItemBound(
                            note = note,
                            state = state,
                            viewModel = viewModel,
                            onOpenNote = openNoteWithLockGuard,
                            onLongPress = { tick(); viewModel.toggleNoteSelection(note.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = SiloTheme.spacing.lg,
                    end = SiloTheme.spacing.lg,
                    top = SiloTheme.spacing.sm,
                    bottom = 136.dp
                ),
                verticalArrangement = Arrangement.spacedBy(gridGap)
            ) {
                if (state.pinnedNotes.isNotEmpty()) {
                    item(key = "__pinned_header__") {
                        CollapsibleSectionHeader(
                            title = stringResource(R.string.home_section_pinned),
                            count = state.pinnedNotes.size,
                            collapsed = pinnedCollapsed,
                            onToggle = { pinnedCollapsed = !pinnedCollapsed }
                        )
                    }
                    if (!pinnedCollapsed) {
                        items(state.pinnedNotes, key = { "pin_${it.id}" }) { note ->
                            NoteItemBound(
                                note = note,
                                state = state,
                                viewModel = viewModel,
                                onOpenNote = openNoteWithLockGuard,
                                onLongPress = { tick(); viewModel.toggleNoteSelection(note.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }

                if (state.recentNotes.isNotEmpty()) {
                    item(key = "__recent_header__") {
                        SectionHeaderLabel(text = stringResource(R.string.home_section_recent))
                    }
                    items(state.recentNotes, key = { "rec_${it.id}" }) { note ->
                        NoteItemBound(
                            note = note,
                            state = state,
                            viewModel = viewModel,
                            onOpenNote = openNoteWithLockGuard,
                            onLongPress = { tick(); viewModel.toggleNoteSelection(note.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                if (state.allOtherNotes.isNotEmpty()) {
                    if (state.pinnedNotes.isNotEmpty() || state.recentNotes.isNotEmpty()) {
                        item(key = "__all_header__") {
                            SectionHeaderLabel(text = stringResource(R.string.home_section_all))
                        }
                    }
                    items(state.allOtherNotes, key = { it.id }) { note ->
                        NoteItemBound(
                            note = note,
                            state = state,
                            viewModel = viewModel,
                            onOpenNote = openNoteWithLockGuard,
                            onLongPress = { tick(); viewModel.toggleNoteSelection(note.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    if (showTemplateSheet) {
        TemplatePickerSheet(
            onSelectTemplate = { templateId ->
                viewModel.createNewNote(templateId = templateId, isArabic = isRtlUi, onCreated = onOpenNote)
            },
            onImportMarkdown = {
                importMarkdownLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*"))
            },
            onDismiss = { showTemplateSheet = false }
        )
    }

    if (showMoveFolderSheet) {
        MoveToFolderSheet(
            folders = state.folders,
            selectedFolderId = state.selectedFolderId,
            onSelectFolder = viewModel::moveSelectedToFolder,
            onDismiss = { showMoveFolderSheet = false }
        )
    }

    if (showConfirmDeleteSelected) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.confirm_permanent_delete_title),
            body = stringResource(R.string.confirm_permanent_delete_multi_body, state.selectedNoteIds.size),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onConfirm = viewModel::deleteSelectedPermanently,
            onDismiss = { showConfirmDeleteSelected = false }
        )
    }

    if (showConfirmEmptyTrash) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.confirm_empty_trash_title),
            body = stringResource(R.string.confirm_empty_trash_body),
            confirmLabel = stringResource(R.string.action_empty_trash),
            onConfirm = viewModel::emptyTrash,
            onDismiss = { showConfirmEmptyTrash = false }
        )
    }
}

@Composable
private fun NoteItemBound(
    note: NoteSummary,
    state: HomeUiState,
    viewModel: HomeViewModel,
    onOpenNote: (NoteSummary) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    SiloNoteCard(
        note = note,
        layoutMode = state.layoutMode,
        selectionMode = state.isSelectionMode,
        isSelected = note.id in state.selectedNoteIds,
        resolveFile = viewModel::resolveAttachmentFile,
        showPreview = state.showNotePreviews,
        onClick = {
            if (state.isSelectionMode) viewModel.toggleNoteSelection(note.id)
            else onOpenNote(note)
        },
        onLongClick = onLongPress,
        modifier = modifier
    )
}

@Composable
private fun StandardHomeTopBar(
    layoutMode: NotesLayoutMode,
    sortOrder: NotesSortOrder,
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    onSelectSortOrder: (NotesSortOrder) -> Unit,
    isTrashView: Boolean,
    onOpenSearch: () -> Unit,
    onToggleLayout: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SiloWordmark(modifier = Modifier.weight(1f))

        AnimatedVisibility(visible = isTrashView) {
            TextButton(onClick = onEmptyTrash) {
                Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = null,
                    tint = SiloTheme.colors.danger,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_empty_trash),
                    style = SiloTheme.typography.labelMedium,
                    color = SiloTheme.colors.danger
                )
            }
        }

        Box {
            IconButton(onClick = { onShowSortMenuChange(true) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = stringResource(R.string.home_sort_title),
                    tint = SiloTheme.colors.textSecondary
                )
            }
            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { onShowSortMenuChange(false) }
            ) {
                NotesSortOrder.entries.forEach { order ->
                    val labelRes = when (order) {
                        NotesSortOrder.UPDATED_DESC -> R.string.sort_updated
                        NotesSortOrder.CREATED_DESC -> R.string.sort_created
                        NotesSortOrder.TITLE_ASC -> R.string.sort_title
                        NotesSortOrder.WORD_COUNT_DESC -> R.string.sort_word_count
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(labelRes)) },
                        trailingIcon = if (sortOrder == order) {
                            { Icon(Icons.Outlined.Check, null, tint = SiloTheme.colors.accent) }
                        } else null,
                        onClick = {
                            onShowSortMenuChange(false)
                            onSelectSortOrder(order)
                        }
                    )
                }
            }
        }

        IconButton(onClick = onOpenSearch) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.nav_search),
                tint = SiloTheme.colors.textSecondary
            )
        }
        IconButton(onClick = onToggleLayout) {
            Icon(
                imageVector = if (layoutMode == NotesLayoutMode.MASONRY) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                contentDescription = stringResource(
                    if (layoutMode == NotesLayoutMode.MASONRY) R.string.home_layout_list else R.string.home_layout_grid
                ),
                tint = SiloTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    viewFilter: NotesViewFilter,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveFolder: () -> Unit,
    onArchiveToggle: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanently: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SiloTheme.spacing.sm, vertical = SiloTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClear) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.home_clear_selection),
                tint = SiloTheme.colors.textPrimary
            )
        }
        Text(
            text = stringResource(R.string.home_selected_count, selectedCount),
            style = SiloTheme.typography.heading3,
            color = SiloTheme.colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSelectAll) {
            Icon(
                imageVector = Icons.Outlined.SelectAll,
                contentDescription = stringResource(R.string.home_select_all),
                tint = SiloTheme.colors.textSecondary
            )
        }
        if (viewFilter != NotesViewFilter.TRASH) {
            if (viewFilter != NotesViewFilter.ARCHIVED) {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.action_pin),
                        tint = SiloTheme.colors.textPrimary
                    )
                }
            }
            IconButton(onClick = onMoveFolder) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = stringResource(R.string.action_move_folder),
                    tint = SiloTheme.colors.textPrimary
                )
            }
            IconButton(onClick = onArchiveToggle) {
                Icon(
                    imageVector = if (viewFilter == NotesViewFilter.ARCHIVED) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = stringResource(
                        if (viewFilter == NotesViewFilter.ARCHIVED) R.string.action_unarchive else R.string.action_archive
                    ),
                    tint = SiloTheme.colors.textPrimary
                )
            }
            IconButton(onClick = onTrash) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_move_to_trash),
                    tint = SiloTheme.colors.danger
                )
            }
        } else {
            IconButton(onClick = onRestore) {
                Icon(
                    imageVector = Icons.Outlined.RestoreFromTrash,
                    contentDescription = stringResource(R.string.action_restore),
                    tint = SiloTheme.colors.accent
                )
            }
            IconButton(onClick = onDeletePermanently) {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = stringResource(R.string.action_delete_permanently),
                    tint = SiloTheme.colors.danger
                )
            }
        }
    }
}

@Composable
private fun FilterPillBar(
    activeViewFilter: NotesViewFilter,
    folders: List<app.silo.notes.domain.model.Folder>,
    selectedFolderId: String?,
    tags: List<app.silo.notes.domain.model.Tag>,
    selectedTagId: String?,
    onSelectViewFilter: (NotesViewFilter) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSelectTag: (String?) -> Unit
) {
    val isDark = SiloTheme.mode.isDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotesViewFilter.entries.forEach { vf ->
            val label = stringResource(
                when (vf) {
                    NotesViewFilter.ALL -> R.string.home_filter_all
                    NotesViewFilter.FAVORITES -> R.string.home_filter_favorites
                    NotesViewFilter.ARCHIVED -> R.string.home_filter_archived
                    NotesViewFilter.TRASH -> R.string.home_filter_trash
                }
            )
            SiloFilterPill(
                label = label,
                selected = activeViewFilter == vf,
                onClick = { onSelectViewFilter(vf) }
            )
        }

        folders.forEach { folder ->
            val dotColor = AccentSwatch.fromKey(folder.colorKey).resolve(isDark)
            SiloFilterPill(
                label = folder.name,
                selected = selectedFolderId == folder.id,
                dotColor = dotColor,
                onClick = { onSelectFolder(folder.id) }
            )
        }

        tags.forEach { tag ->
            SiloFilterPill(
                label = "#${tag.name}",
                selected = selectedTagId == tag.id,
                onClick = { onSelectTag(tag.id) }
            )
        }
    }
}

@Composable
fun SiloFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    dotColor: androidx.compose.ui.graphics.Color? = null
) {
    val reducedMotion = LocalSiloReducedMotion.current
    val bg by animateColorAsState(
        targetValue = if (selected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface1,
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "PillBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) SiloTheme.colors.accent else SiloTheme.colors.borderSubtle,
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "PillBorder"
    )

    Surface(
        modifier = Modifier
            .siloPressableScale(pressedScale = 0.96f)
            .clip(SiloTheme.radius.pill)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.pill,
        color = bg,
        border = BorderStroke(width = 1.dp, color = border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = SiloTheme.typography.labelMedium,
                color = if (selected) SiloTheme.colors.onAccentContainer else SiloTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    count: Int,
    collapsed: Boolean,
    onToggle: () -> Unit
) {
    val reducedMotion = LocalSiloReducedMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (collapsed) 0f else 180f,
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "PinnedChevron"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloTheme.radius.xs)
            .clickable(onClick = onToggle)
            .padding(vertical = SiloTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = SiloTheme.typography.labelMedium,
                color = SiloTheme.colors.textSecondary
            )
            Text(
                text = "($count)",
                style = SiloTheme.typography.labelSmall,
                color = SiloTheme.colors.textMuted
            )
        }
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = SiloTheme.colors.textMuted,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = chevronRotation }
        )
    }
}

@Composable
private fun SectionHeaderLabel(text: String) {
    Text(
        text = text,
        style = SiloTheme.typography.labelMedium,
        color = SiloTheme.colors.textSecondary,
        modifier = Modifier.padding(top = SiloTheme.spacing.xs, bottom = 2.dp)
    )
}
