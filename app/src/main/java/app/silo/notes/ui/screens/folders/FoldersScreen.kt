package app.silo.notes.ui.screens.folders

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silo.notes.R
import app.silo.notes.core.BiometricLockHelper
import app.silo.notes.core.FolderHierarchyValidator
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.FolderNode
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.Tag
import app.silo.notes.ui.components.DeleteFolderDialog
import app.silo.notes.ui.components.FolderEditorDialog
import app.silo.notes.ui.components.SiloEmptyState
import app.silo.notes.ui.components.SiloIcons
import app.silo.notes.ui.components.SiloNoteCard
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.siloPressableScale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FoldersScreen(
    onOpenNote: (String) -> Unit,
    viewModel: FoldersViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val tick = rememberSiloHaptics()
    val context = LocalContext.current
    val unlockTitle = stringResource(R.string.biometric_unlock_title)
    val unlockSubtitle = stringResource(R.string.biometric_unlock_subtitle)
    val cancelLabel = stringResource(R.string.action_cancel)

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var createWithParentId by remember { mutableStateOf<String?>(null) }
    var folderToEdit by remember { mutableStateOf<Folder?>(null) }
    var folderToDelete by remember { mutableStateOf<Folder?>(null) }
    var showTagsManagerSheet by remember { mutableStateOf(false) }
    var tagToRename by remember { mutableStateOf<Tag?>(null) }

    val inDetail = state.activeFolderId != null || state.showUnfiledDetail
    BackHandler(enabled = inDetail) {
        viewModel.navigateUpInFolders()
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        containerColor = SiloTheme.colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (inDetail) {
                    IconButton(onClick = { viewModel.navigateUpInFolders() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = SiloTheme.colors.textPrimary
                        )
                    }
                    val activeTitle = if (state.showUnfiledDetail) {
                        stringResource(R.string.folders_unfiled)
                    } else {
                        state.breadcrumb.lastOrNull()?.name ?: stringResource(R.string.folders_title)
                    }
                    Text(
                        text = activeTitle,
                        style = SiloTheme.typography.screenTitle,
                        color = SiloTheme.colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.activeFolderId != null) {
                        IconButton(
                            onClick = {
                                createWithParentId = state.activeFolderId
                                showCreateFolderDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = stringResource(R.string.folders_new),
                                tint = SiloTheme.colors.accent
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.folders_title),
                        style = SiloTheme.typography.screenTitle,
                        color = SiloTheme.colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showTagsManagerSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Tag,
                            contentDescription = stringResource(R.string.tags_manage),
                            tint = SiloTheme.colors.textSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            createWithParentId = null
                            showCreateFolderDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = stringResource(R.string.folders_new),
                            tint = SiloTheme.colors.accent
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (inDetail) {
                Button(
                    onClick = {
                        tick()
                        viewModel.createNoteInActiveFolder(onOpenNote)
                    },
                    modifier = Modifier.padding(bottom = 76.dp),
                    shape = SiloTheme.radius.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SiloTheme.colors.accent,
                        contentColor = SiloTheme.colors.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(SiloTheme.spacing.sm))
                    Text(stringResource(R.string.home_new_note), style = SiloTheme.typography.labelMedium)
                }
            }
        }
    ) { innerPadding ->
        if (!inDetail) {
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
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                // Unfiled quick bucket
                item(key = "__unfiled_row__") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SiloTheme.radius.md)
                            .clickable { viewModel.openUnfiled() },
                        shape = SiloTheme.radius.md,
                        color = SiloTheme.colors.surface1,
                        border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(SiloTheme.spacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOff,
                                contentDescription = null,
                                tint = SiloTheme.colors.textSecondary,
                                modifier = Modifier.size(SiloTheme.iconSizes.lg)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.folders_unfiled),
                                    style = SiloTheme.typography.heading3,
                                    color = SiloTheme.colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.folders_note_count, state.unfiledCount),
                                    style = SiloTheme.typography.caption,
                                    color = SiloTheme.colors.textMuted
                                )
                            }
                        }
                    }
                }

                // Tags summary strip
                if (state.tags.isNotEmpty()) {
                    item(key = "__tags_overview__") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(SiloTheme.radius.md)
                                .clickable { showTagsManagerSheet = true },
                            shape = SiloTheme.radius.md,
                            color = SiloTheme.colors.surface1,
                            border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(SiloTheme.spacing.lg),
                                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.tags_title),
                                        style = SiloTheme.typography.labelMedium,
                                        color = SiloTheme.colors.textSecondary
                                    )
                                    Text(
                                        text = stringResource(R.string.tags_manage),
                                        style = SiloTheme.typography.labelSmall,
                                        color = SiloTheme.colors.accent
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                                ) {
                                    state.tags.forEach { tag ->
                                        Surface(
                                            shape = SiloTheme.radius.pill,
                                            color = SiloTheme.colors.accentContainer
                                        ) {
                                            Text(
                                                text = "#${tag.name} (${tag.noteCount})",
                                                style = SiloTheme.typography.labelSmall,
                                                color = SiloTheme.colors.onAccentContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.folderTree.isEmpty()) {
                    item(key = "__empty_folders__") {
                        SiloEmptyState(
                            title = stringResource(R.string.empty_folders_title),
                            body = stringResource(R.string.empty_folders_body),
                            actionLabel = stringResource(R.string.folders_new),
                            onAction = {
                                createWithParentId = null
                                showCreateFolderDialog = true
                            }
                        )
                    }
                } else {
                    items(state.folderTree, key = { it.folder.id }) { node ->
                        FolderTreeRow(
                            node = node,
                            onClick = { viewModel.openFolder(node.folder.id) },
                            onEdit = { folderToEdit = node.folder },
                            onAddSubfolder = {
                                createWithParentId = node.folder.id
                                showCreateFolderDialog = true
                            },
                            onDelete = { folderToDelete = node.folder }
                        )
                    }
                }
            }
        } else {
            // Folder Detail View (Breadcrumbs + Subfolders + Contained Notes)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = SiloTheme.spacing.lg,
                    end = SiloTheme.spacing.lg,
                    top = SiloTheme.spacing.xs,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                if (state.breadcrumb.size > 1) {
                    item(key = "__breadcrumbs__") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = SiloTheme.spacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.folders_all_notes),
                                style = SiloTheme.typography.labelSmall,
                                color = SiloTheme.colors.textMuted,
                                modifier = Modifier.clickable { viewModel.closeDetailToRoot() }
                            )
                            state.breadcrumb.forEach { crumb ->
                                Text(" / ", style = SiloTheme.typography.labelSmall, color = SiloTheme.colors.textMuted)
                                Text(
                                    text = crumb.name,
                                    style = SiloTheme.typography.labelSmall,
                                    color = if (crumb.id == state.activeFolderId) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                                    modifier = Modifier.clickable { viewModel.openFolder(crumb.id) }
                                )
                            }
                        }
                    }
                }

                if (state.childFolders.isNotEmpty()) {
                    items(state.childFolders, key = { "sub_${it.folder.id}" }) { subNode ->
                        FolderTreeRow(
                            node = subNode.copy(depth = 0),
                            onClick = { viewModel.openFolder(subNode.folder.id) },
                            onEdit = { folderToEdit = subNode.folder },
                            onAddSubfolder = {
                                createWithParentId = subNode.folder.id
                                showCreateFolderDialog = true
                            },
                            onDelete = { folderToDelete = subNode.folder }
                        )
                    }
                }

                if (state.folderNotes.isEmpty() && state.childFolders.isEmpty()) {
                    item(key = "__empty_folder_notes__") {
                        SiloEmptyState(
                            title = stringResource(R.string.empty_folder_notes_title),
                            body = stringResource(R.string.empty_folder_notes_body),
                            actionLabel = stringResource(R.string.home_new_note),
                            onAction = { viewModel.createNoteInActiveFolder(onOpenNote) }
                        )
                    }
                } else {
                    items(state.folderNotes, key = { it.id }) { note ->
                        val openFolderNote: () -> Unit = {
                            if (note.isLocked) {
                                BiometricLockHelper.authenticateToUnlock(
                                    context = context,
                                    title = unlockTitle,
                                    subtitle = unlockSubtitle,
                                    cancelLabel = cancelLabel,
                                    onAuthenticated = { onOpenNote(note.id) },
                                    onError = {}
                                )
                            } else {
                                onOpenNote(note.id)
                            }
                        }
                        SiloNoteCard(
                            note = note,
                            layoutMode = NotesLayoutMode.LIST,
                            selectionMode = false,
                            isSelected = false,
                            resolveFile = viewModel::resolveAttachmentFile,
                            onClick = openFolderNote,
                            onLongClick = openFolderNote,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        FolderEditorDialog(
            existingFolder = null,
            allFolders = state.allFolders,
            initialParentId = createWithParentId,
            onConfirm = { name, parentId, colorKey, iconKey ->
                viewModel.createFolder(name, parentId, colorKey, iconKey)
                showCreateFolderDialog = false
            },
            onDismiss = { showCreateFolderDialog = false }
        )
    }

    folderToEdit?.let { editing ->
        FolderEditorDialog(
            existingFolder = editing,
            allFolders = state.allFolders,
            onConfirm = { name, parentId, colorKey, iconKey ->
                viewModel.updateFolder(editing.id, name, parentId, colorKey, iconKey)
                folderToEdit = null
            },
            onDismiss = { folderToEdit = null }
        )
    }

    folderToDelete?.let { deleting ->
        val subtree = remember(deleting, state.allFolders) {
            FolderHierarchyValidator.collectSubtreeIds(deleting.id, state.allFolders)
        }
        val otherCandidates = state.allFolders.filter { it.id !in subtree }
        DeleteFolderDialog(
            folder = deleting,
            otherFolders = otherCandidates,
            onConfirm = { strategy, targetId ->
                viewModel.deleteFolder(deleting.id, strategy, targetId)
                folderToDelete = null
            },
            onDismiss = { folderToDelete = null }
        )
    }

    if (showTagsManagerSheet) {
        var newTagText by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showTagsManagerSheet = false },
            containerColor = SiloTheme.colors.surface3,
            contentColor = SiloTheme.colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
            ) {
                Text(
                    text = stringResource(R.string.tags_manage),
                    style = SiloTheme.typography.heading3
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                ) {
                    OutlinedTextField(
                        value = newTagText,
                        onValueChange = { newTagText = it },
                        placeholder = { Text(stringResource(R.string.tags_new_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            viewModel.createTag(newTagText)
                            newTagText = ""
                        },
                        enabled = newTagText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SiloTheme.colors.accent,
                            contentColor = SiloTheme.colors.onAccent
                        )
                    ) {
                        Text(stringResource(R.string.action_create))
                    }
                }

                if (state.tags.isEmpty()) {
                    Text(
                        text = stringResource(R.string.tags_empty),
                        style = SiloTheme.typography.bodyMedium,
                        color = SiloTheme.colors.textSecondary
                    )
                } else {
                    state.tags.forEach { tag ->
                        Surface(
                            shape = SiloTheme.radius.sm,
                            color = SiloTheme.colors.surface2,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SiloTheme.spacing.md, vertical = SiloTheme.spacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${tag.name}",
                                    style = SiloTheme.typography.bodyLarge,
                                    color = SiloTheme.colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(R.string.folders_note_count, tag.noteCount),
                                    style = SiloTheme.typography.labelSmall,
                                    color = SiloTheme.colors.textMuted
                                )
                                IconButton(onClick = { tagToRename = tag }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.tags_rename),
                                        tint = SiloTheme.colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteTag(tag.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.tags_delete),
                                        tint = SiloTheme.colors.danger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(SiloTheme.spacing.md))
            }
        }
    }

    tagToRename?.let { target ->
        var updatedName by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { tagToRename = null },
            containerColor = SiloTheme.colors.surface3,
            title = { Text(stringResource(R.string.tags_rename)) },
            text = {
                OutlinedTextField(
                    value = updatedName,
                    onValueChange = { updatedName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameTag(target.id, updatedName, target.colorKey)
                        tagToRename = null
                    },
                    enabled = updatedName.isNotBlank()
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { tagToRename = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun FolderTreeRow(
    node: FolderNode,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onAddSubfolder: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isDark = SiloTheme.mode.isDark
    val swatch = AccentSwatch.fromKey(node.folder.colorKey).resolve(isDark)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (node.depth * 18).dp)
            .siloPressableScale(pressedScale = 0.985f)
            .clip(SiloTheme.radius.md)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.md,
        color = SiloTheme.colors.surface1,
        border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
        ) {
            Icon(
                imageVector = SiloIcons.forFolder(node.folder.iconKey),
                contentDescription = null,
                tint = swatch,
                modifier = Modifier.size(SiloTheme.iconSizes.lg)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.folder.name,
                    style = SiloTheme.typography.heading3,
                    color = SiloTheme.colors.textPrimary
                )
                val meta = buildString {
                    append(stringResource(R.string.folders_note_count, node.noteCount))
                    if (node.subfolderCount > 0) {
                        append("  ·  ")
                        append(stringResource(R.string.folders_subfolders_count, node.subfolderCount))
                    }
                }
                Text(
                    text = meta,
                    style = SiloTheme.typography.caption,
                    color = SiloTheme.colors.textMuted
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                        tint = SiloTheme.colors.textMuted
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.folders_edit)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.folders_new)) },
                        leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                        onClick = {
                            menuExpanded = false
                            onAddSubfolder()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = SiloTheme.colors.danger
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.DeleteOutline, null, tint = SiloTheme.colors.danger)
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
