package app.silo.notes.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silo.notes.R
import app.silo.notes.core.BidiTextUtils
import app.silo.notes.core.DetectedDirection
import app.silo.notes.core.FormatUtils
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.ImageAttachment
import app.silo.notes.ui.components.ConfirmDestructiveDialog
import app.silo.notes.ui.components.MoveToFolderSheet
import app.silo.notes.ui.components.NoteTagsSheet
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.SiloTheme
import coil3.compose.AsyncImage
import java.io.File

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    onNavigateBack: () -> Unit,
    viewModel: NoteEditorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val folders by viewModel.allFolders.collectAsStateWithLifecycle()
    val tags by viewModel.allTags.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val tick = rememberSiloHaptics()

    var showFolderSheet by rememberSaveable { mutableStateOf(false) }
    var showTagsSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showPermanentDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var fullscreenImageState by remember { mutableStateOf<Pair<File, String>?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                viewModel.flushPendingSave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flushPendingSave()
        }
    }

    BackHandler {
        viewModel.flushPendingSave()
        onNavigateBack()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                EditorUiEvent.NavigateBack -> onNavigateBack()
                is EditorUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onImportImage(uri)
        }
    }

    val exportSuccessLabel = stringResource(R.string.export_success)
    val slugTitle = remember(state.document.title) {
        state.document.title.trim()
            .ifBlank { "silo-note" }
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "-")
            .trim('-')
            .take(48)
            .ifBlank { "silo-note" }
    }

    val exportMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) viewModel.exportNote(NoteExportFormat.MARKDOWN, uri, exportSuccessLabel)
    }

    val exportTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) viewModel.exportNote(NoteExportFormat.PLAIN_TEXT, uri, exportSuccessLabel)
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportNote(NoteExportFormat.BUNDLE_ZIP, uri, exportSuccessLabel)
    }

    // Precompute sequential numbers for consecutive NUMBERED_LIST blocks
    val numberedOrdinals = remember(state.document.blocks) {
        val map = HashMap<String, Int>()
        var counter = 0
        for (block in state.document.blocks) {
            if (block.type == BlockType.NUMBERED_LIST) {
                counter++
                map[block.id] = counter
            } else {
                counter = 0
            }
        }
        map
    }

    val focusedBlock = state.document.focusedBlock
    val hasSelection = state.document.selectionStart != state.document.selectionEnd

    Scaffold(
        containerColor = SiloTheme.colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EditorTopBar(
                saveStatus = state.saveStatus,
                showWordCount = prefs.showWordCount,
                wordCount = state.wordCount,
                isPinned = state.isPinned,
                isFavorite = state.isFavorite,
                isArchived = state.isArchived,
                isTrashed = state.isTrashed,
                showMoreMenu = showMoreMenu,
                onShowMoreMenuChange = { showMoreMenu = it },
                onBack = {
                    viewModel.flushPendingSave()
                    onNavigateBack()
                },
                onTogglePin = { tick(); viewModel.togglePinned() },
                onToggleFavorite = { tick(); viewModel.toggleFavorite() },
                onOpenFolderSheet = { showFolderSheet = true },
                onOpenTagsSheet = { showTagsSheet = true },
                onOpenExportSheet = { showExportSheet = true },
                onToggleArchive = { viewModel.toggleArchived() },
                onMoveToTrash = { viewModel.moveToTrash() },
                onRestore = { viewModel.restoreFromTrash() },
                onDeletePermanently = { showPermanentDeleteConfirm = true }
            )
        },
        bottomBar = {
            if (!state.isTrashed) {
                EditorFormattingToolbar(
                    focusedBlockType = focusedBlock?.type,
                    hasTextSelection = hasSelection,
                    activeStyles = state.activeInlineStyles,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onUndo = viewModel::onUndo,
                    onRedo = viewModel::onRedo,
                    onChangeBlockType = viewModel::onChangeBlockType,
                    onToggleInlineStyle = viewModel::onToggleInlineStyle,
                    onInsertBlock = viewModel::onInsertBlock,
                    onPickImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onMoveBlockUp = { viewModel.onMoveFocusedBlock(-1) },
                    onMoveBlockDown = { viewModel.onMoveFocusedBlock(+1) },
                    onDeleteBlock = { viewModel.onDeleteBlock() }
                )
            }
        }
    ) { innerPadding ->
        if (!state.isLoaded) return@Scaffold

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = SiloTheme.spacing.xl,
                end = SiloTheme.spacing.xl,
                top = SiloTheme.spacing.sm,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
        ) {
            // Compact Metadata Strip (Folder + Tags + Edited Timestamp)
            item(key = "__header_meta__") {
                EditorMetadataHeader(
                    folderName = state.folderName,
                    folderColorKey = state.folderColorKey,
                    tags = state.assignedTags,
                    updatedAt = state.updatedAt,
                    onClickFolder = { showFolderSheet = true },
                    onClickAddTag = { showTagsSheet = true }
                )
            }

            // Editable Note Title
            item(key = "__header_title__") {
                EditorTitleField(
                    title = state.document.title,
                    readOnly = state.isTrashed,
                    autoFocus = state.document.title.isEmpty() && state.document.focusedBlockId == null,
                    onTitleChange = viewModel::onTitleChange,
                    onFocused = viewModel::onTitleFocused
                )
            }

            // Coherent Block Canvas
            itemsIndexed(
                items = state.document.blocks,
                key = { _, block -> block.id }
            ) { _, block ->
                val isFocused = state.document.focusedBlockId == block.id
                EditorBlockRow(
                    block = block,
                    isFocused = isFocused,
                    requestedSelStart = state.document.selectionStart,
                    requestedSelEnd = state.document.selectionEnd,
                    focusRequestToken = state.document.focusRequestToken,
                    numberedOrdinal = numberedOrdinals[block.id] ?: 1,
                    attachment = block.attachmentId?.let { state.attachments[it] },
                    resolveFile = viewModel::resolveAttachmentFile,
                    readOnly = state.isTrashed,
                    onTextAndSelectionChanged = { txt, s, e ->
                        viewModel.onBlockTextChanged(block.id, txt, s, e)
                    },
                    onFocusAndSelectionChanged = { s, e ->
                        viewModel.onBlockFocusAndSelection(block.id, s, e)
                    },
                    onBackspaceAtStart = {
                        viewModel.onBackspaceAtBlockStart(block.id)
                    },
                    onToggleChecklist = {
                        tick()
                        viewModel.onToggleChecklist(block.id)
                    },
                    onDeleteBlock = {
                        tick()
                        viewModel.onDeleteBlock(block.id)
                    },
                    onOpenFullscreenImage = { file, caption ->
                        fullscreenImageState = file to caption
                    },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }

    if (showFolderSheet) {
        MoveToFolderSheet(
            folders = folders,
            selectedFolderId = state.folderId,
            onSelectFolder = viewModel::assignFolder,
            onDismiss = { showFolderSheet = false }
        )
    }

    if (showTagsSheet) {
        NoteTagsSheet(
            allTags = tags,
            assignedTagIds = state.assignedTags.mapTo(HashSet()) { it.id },
            onToggleTag = viewModel::toggleTagOnNote,
            onCreateTag = { viewModel.createAndAssignTag(it) },
            onDismiss = { showTagsSheet = false }
        )
    }

    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            containerColor = SiloTheme.colors.surface3,
            contentColor = SiloTheme.colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.export_note_title),
                    style = SiloTheme.typography.heading3
                )
                ExportOptionItem(
                    label = stringResource(R.string.export_markdown),
                    onClick = {
                        showExportSheet = false
                        exportMdLauncher.launch("$slugTitle.md")
                    }
                )
                ExportOptionItem(
                    label = stringResource(R.string.export_plain_text),
                    onClick = {
                        showExportSheet = false
                        exportTxtLauncher.launch("$slugTitle.txt")
                    }
                )
                ExportOptionItem(
                    label = stringResource(R.string.export_bundle_zip),
                    onClick = {
                        showExportSheet = false
                        exportZipLauncher.launch("$slugTitle-bundle.zip")
                    }
                )
                Spacer(modifier = Modifier.height(SiloTheme.spacing.md))
            }
        }
    }

    if (showPermanentDeleteConfirm) {
        ConfirmDestructiveDialog(
            title = stringResource(R.string.confirm_permanent_delete_title),
            body = stringResource(R.string.confirm_permanent_delete_body),
            confirmLabel = stringResource(R.string.action_delete_permanently),
            onConfirm = viewModel::deletePermanently,
            onDismiss = { showPermanentDeleteConfirm = false }
        )
    }

    fullscreenImageState?.let { (file, caption) ->
        FullscreenImageViewer(
            imageFile = file,
            caption = caption,
            onDismiss = { fullscreenImageState = null }
        )
    }
}

@Composable
private fun ExportOptionItem(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloTheme.radius.sm)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.sm,
        color = SiloTheme.colors.surface2
    ) {
        Row(
            modifier = Modifier.padding(SiloTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
        ) {
            Icon(
                imageVector = Icons.Outlined.IosShare,
                contentDescription = null,
                tint = SiloTheme.colors.accent,
                modifier = Modifier.size(SiloTheme.iconSizes.md)
            )
            Text(text = label, style = SiloTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun EditorTopBar(
    saveStatus: EditorSaveStatus,
    showWordCount: Boolean,
    wordCount: Int,
    isPinned: Boolean,
    isFavorite: Boolean,
    isArchived: Boolean,
    isTrashed: Boolean,
    showMoreMenu: Boolean,
    onShowMoreMenuChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenFolderSheet: () -> Unit,
    onOpenTagsSheet: () -> Unit,
    onOpenExportSheet: () -> Unit,
    onToggleArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeletePermanently: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = SiloTheme.spacing.sm, vertical = SiloTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = SiloTheme.colors.textPrimary
            )
        }

        val statusLabel = when (saveStatus) {
            EditorSaveStatus.LOADING -> ""
            EditorSaveStatus.SAVING -> stringResource(R.string.editor_status_saving)
            EditorSaveStatus.SAVED -> stringResource(R.string.editor_status_saved)
        }
        val metaSummary = buildString {
            append(statusLabel)
            if (showWordCount) {
                if (isNotEmpty()) append("  ·  ")
                append(stringResource(R.string.editor_word_count, wordCount))
            }
        }
        Text(
            text = metaSummary,
            style = SiloTheme.typography.labelSmall,
            color = SiloTheme.colors.textMuted,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = SiloTheme.spacing.xs)
        )

        if (!isTrashed) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(
                        if (isFavorite) R.string.action_unfavorite else R.string.action_favorite
                    ),
                    tint = if (isFavorite) AccentSwatch.OCHRE.resolve(SiloTheme.mode.isDark) else SiloTheme.colors.textSecondary
                )
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = stringResource(
                        if (isPinned) R.string.action_unpin else R.string.action_pin
                    ),
                    tint = if (isPinned) SiloTheme.colors.accent else SiloTheme.colors.textSecondary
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
        }

        Box {
            IconButton(onClick = { onShowMoreMenuChange(true) }) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.action_more),
                    tint = SiloTheme.colors.textPrimary
                )
            }
            DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { onShowMoreMenuChange(false) }
            ) {
                if (!isTrashed) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_move_folder)) },
                        leadingIcon = { Icon(Icons.Outlined.Folder, null) },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onOpenFolderSheet()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_manage_tags)) },
                        leadingIcon = { Icon(Icons.Outlined.Add, null) },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onOpenTagsSheet()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_export)) },
                        leadingIcon = { Icon(Icons.Outlined.IosShare, null) },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onOpenExportSheet()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (isArchived) R.string.action_unarchive else R.string.action_archive
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                null
                            )
                        },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onToggleArchive()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_move_to_trash),
                                color = SiloTheme.colors.danger
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                null,
                                tint = SiloTheme.colors.danger
                            )
                        },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onMoveToTrash()
                        }
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_restore)) },
                        leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, null) },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onRestore()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete_permanently),
                                color = SiloTheme.colors.danger
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteForever,
                                null,
                                tint = SiloTheme.colors.danger
                            )
                        },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onDeletePermanently()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorMetadataHeader(
    folderName: String?,
    folderColorKey: String?,
    tags: List<app.silo.notes.domain.model.Tag>,
    updatedAt: Long,
    onClickFolder: () -> Unit,
    onClickAddTag: () -> Unit
) {
    val isDark = SiloTheme.mode.isDark
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = SiloTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Folder selector pill
            Surface(
                modifier = Modifier
                    .clip(SiloTheme.radius.pill)
                    .clickable(onClick = onClickFolder),
                shape = SiloTheme.radius.pill,
                color = SiloTheme.colors.surface1,
                border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dotColor = if (folderName != null) {
                        AccentSwatch.fromKey(folderColorKey).resolve(isDark)
                    } else {
                        SiloTheme.colors.textMuted
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = folderName ?: stringResource(R.string.editor_no_folder),
                        style = SiloTheme.typography.labelSmall,
                        color = SiloTheme.colors.textSecondary
                    )
                }
            }

            tags.forEach { tag ->
                Surface(
                    modifier = Modifier
                        .clip(SiloTheme.radius.pill)
                        .clickable(onClick = onClickAddTag),
                    shape = SiloTheme.radius.pill,
                    color = SiloTheme.colors.accentContainer
                ) {
                    Text(
                        text = "#${tag.name}",
                        style = SiloTheme.typography.labelSmall,
                        color = SiloTheme.colors.onAccentContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .clip(SiloTheme.radius.pill)
                    .clickable(onClick = onClickAddTag),
                shape = SiloTheme.radius.pill,
                color = SiloTheme.colors.surface1,
                border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
            ) {
                Text(
                    text = "+ " + stringResource(R.string.editor_add_tag),
                    style = SiloTheme.typography.labelSmall,
                    color = SiloTheme.colors.textMuted,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        Text(
            text = stringResource(R.string.editor_edited_at, FormatUtils.formatTimestamp(updatedAt)),
            style = SiloTheme.typography.labelSmall,
            color = SiloTheme.colors.textMuted
        )
    }
}

@Composable
private fun EditorTitleField(
    title: String,
    readOnly: Boolean,
    autoFocus: Boolean,
    onTitleChange: (String) -> Unit,
    onFocused: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus && !readOnly) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    BasicTextField(
        value = title,
        onValueChange = onTitleChange,
        readOnly = readOnly,
        textStyle = SiloTheme.typography.noteTitle.copy(
            color = SiloTheme.colors.textPrimary,
            textDirection = TextDirection.Content
        ),
        cursorBrush = SolidColor(SiloTheme.colors.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SiloTheme.spacing.xs)
            .testTag("editor_title_field")
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused() },
        decorationBox = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (title.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_title_placeholder),
                        style = SiloTheme.typography.noteTitle,
                        color = SiloTheme.colors.textMuted
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun EditorBlockRow(
    block: EditableBlockState,
    isFocused: Boolean,
    requestedSelStart: Int,
    requestedSelEnd: Int,
    focusRequestToken: Long,
    numberedOrdinal: Int,
    attachment: ImageAttachment?,
    resolveFile: (String) -> File,
    readOnly: Boolean,
    onTextAndSelectionChanged: (String, Int, Int) -> Unit,
    onFocusAndSelectionChanged: (Int, Int) -> Unit,
    onBackspaceAtStart: () -> Boolean,
    onToggleChecklist: () -> Unit,
    onDeleteBlock: () -> Unit,
    onOpenFullscreenImage: (File, String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (block.type) {
        BlockType.DIVIDER -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(enabled = !readOnly) { onFocusAndSelectionChanged(0, 0) }
                    .padding(vertical = SiloTheme.spacing.md),
                contentAlignment = Alignment.Center
            ) {
                HorizontalDivider(
                    color = if (isFocused) SiloTheme.colors.accent else SiloTheme.colors.borderStrong,
                    thickness = if (isFocused) 2.dp else 1.dp
                )
            }
        }

        BlockType.IMAGE -> {
            ImageBlockItem(
                block = block,
                attachment = attachment,
                resolveFile = resolveFile,
                readOnly = readOnly,
                onCaptionChanged = { txt, s, e -> onTextAndSelectionChanged(txt, s, e) },
                onFocused = { onFocusAndSelectionChanged(0, 0) },
                onRemoveImage = onDeleteBlock,
                onOpenFullscreen = onOpenFullscreenImage,
                modifier = modifier
            )
        }

        else -> {
            TextualBlockItem(
                block = block,
                isFocused = isFocused,
                requestedSelStart = requestedSelStart,
                requestedSelEnd = requestedSelEnd,
                focusRequestToken = focusRequestToken,
                numberedOrdinal = numberedOrdinal,
                readOnly = readOnly,
                onTextAndSelectionChanged = onTextAndSelectionChanged,
                onFocusAndSelectionChanged = onFocusAndSelectionChanged,
                onBackspaceAtStart = onBackspaceAtStart,
                onToggleChecklist = onToggleChecklist,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun TextualBlockItem(
    block: EditableBlockState,
    isFocused: Boolean,
    requestedSelStart: Int,
    requestedSelEnd: Int,
    focusRequestToken: Long,
    numberedOrdinal: Int,
    readOnly: Boolean,
    onTextAndSelectionChanged: (String, Int, Int) -> Unit,
    onFocusAndSelectionChanged: (Int, Int) -> Unit,
    onBackspaceAtStart: () -> Boolean,
    onToggleChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    var tfv by remember(block.id) {
        mutableStateOf(
            TextFieldValue(
                text = block.text,
                selection = TextRange(block.text.length)
            )
        )
    }

    // Synchronize external state updates (split, merge, undo/redo) without breaking active IME composition
    if (tfv.text != block.text) {
        val safeStart = (if (isFocused) requestedSelStart else block.text.length).coerceIn(0, block.text.length)
        val safeEnd = (if (isFocused) requestedSelEnd else block.text.length).coerceIn(0, block.text.length)
        tfv = TextFieldValue(
            text = block.text,
            selection = TextRange(safeStart, safeEnd)
        )
    }

    LaunchedEffect(isFocused, focusRequestToken) {
        if (isFocused && !readOnly) {
            val s = requestedSelStart.coerceIn(0, block.text.length)
            val e = requestedSelEnd.coerceIn(0, block.text.length)
            if (tfv.selection.start != s || tfv.selection.end != e) {
                tfv = tfv.copy(selection = TextRange(s, e))
            }
            runCatching { focusRequester.requestFocus() }
        }
    }

    val baseStyle = when (block.type) {
        BlockType.HEADING_1 -> SiloTheme.typography.heading1
        BlockType.HEADING_2 -> SiloTheme.typography.heading2
        BlockType.HEADING_3 -> SiloTheme.typography.heading3
        BlockType.CAPTION -> SiloTheme.typography.caption
        BlockType.QUOTE -> SiloTheme.typography.quote
        else -> SiloTheme.typography.bodyLarge
    }

    val textColor = when {
        block.type == BlockType.CHECKLIST && block.isChecked -> SiloTheme.colors.textMuted
        block.type == BlockType.CAPTION -> SiloTheme.colors.textSecondary
        block.type == BlockType.QUOTE -> SiloTheme.colors.textPrimary
        else -> SiloTheme.colors.textPrimary
    }

    val detectedDir = remember(block.text) { BidiTextUtils.detectDirection(block.text) }
    val placeholderText = stringResource(
        when (block.type) {
            BlockType.HEADING_1 -> R.string.editor_heading1_placeholder
            BlockType.HEADING_2 -> R.string.editor_heading2_placeholder
            BlockType.HEADING_3 -> R.string.editor_heading3_placeholder
            BlockType.CAPTION -> R.string.editor_caption_placeholder
            BlockType.CHECKLIST -> R.string.editor_checklist_placeholder
            BlockType.BULLET_LIST, BlockType.NUMBERED_LIST -> R.string.editor_list_placeholder
            BlockType.QUOTE -> R.string.editor_quote_placeholder
            else -> R.string.editor_body_placeholder
        }
    )

    val codeBackgroundColor = SiloTheme.colors.codeBackground
    val accentColor = SiloTheme.colors.accent
    val visualTransformation = remember(
        block.spans,
        block.isChecked,
        block.type,
        codeBackgroundColor,
        accentColor
    ) {
        BlockSpanVisualTransformation(
            spans = block.spans,
            codeBackground = codeBackgroundColor,
            codeTextColor = accentColor,
            strikethroughAll = block.type == BlockType.CHECKLIST && block.isChecked
        )
    }

    val topPadding = when (block.type) {
        BlockType.HEADING_1 -> 10.dp
        BlockType.HEADING_2 -> 6.dp
        BlockType.HEADING_3 -> 4.dp
        else -> 2.dp
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(top = topPadding, bottom = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        when (block.type) {
            BlockType.CHECKLIST -> {
                Icon(
                    imageVector = if (block.isChecked) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                    contentDescription = stringResource(R.string.block_checklist),
                    tint = if (block.isChecked) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                    modifier = Modifier
                        .padding(top = 3.dp, end = 10.dp)
                        .size(20.dp)
                        .clickable(enabled = !readOnly, onClick = onToggleChecklist)
                )
            }

            BlockType.BULLET_LIST -> {
                Text(
                    text = "•",
                    style = baseStyle,
                    color = SiloTheme.colors.accent,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }

            BlockType.NUMBERED_LIST -> {
                Text(
                    text = "${FormatUtils.formatCount(numberedOrdinal)}.",
                    style = baseStyle,
                    color = SiloTheme.colors.accent,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            BlockType.QUOTE -> {
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .width(3.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(SiloTheme.colors.quoteBar)
                )
            }

            else -> Unit
        }

        BasicTextField(
            value = tfv,
            onValueChange = { incoming ->
                tfv = incoming
                onTextAndSelectionChanged(
                    incoming.text,
                    incoming.selection.start,
                    incoming.selection.end
                )
            },
            readOnly = readOnly,
            textStyle = baseStyle.copy(
                color = textColor,
                textDirection = when (detectedDir) {
                    DetectedDirection.RTL -> TextDirection.Rtl
                    DetectedDirection.LTR -> TextDirection.Ltr
                    DetectedDirection.NEUTRAL -> TextDirection.Content
                }
            ),
            cursorBrush = SolidColor(SiloTheme.colors.accent),
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        onFocusAndSelectionChanged(tfv.selection.start, tfv.selection.end)
                    }
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (
                        keyEvent.type == KeyEventType.KeyDown &&
                        keyEvent.key == Key.Backspace &&
                        tfv.selection.collapsed &&
                        tfv.selection.start == 0
                    ) {
                        onBackspaceAtStart()
                    } else {
                        false
                    }
                },
            decorationBox = { innerTextField ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (tfv.text.isEmpty() && (isFocused || block.type != BlockType.BODY)) {
                        Text(
                            text = placeholderText,
                            style = baseStyle,
                            color = SiloTheme.colors.textMuted
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun ImageBlockItem(
    block: EditableBlockState,
    attachment: ImageAttachment?,
    resolveFile: (String) -> File,
    readOnly: Boolean,
    onCaptionChanged: (String, Int, Int) -> Unit,
    onFocused: () -> Unit,
    onRemoveImage: () -> Unit,
    onOpenFullscreen: (File, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val file = remember(attachment?.relativePath) {
        attachment?.relativePath?.let(resolveFile)?.takeIf { it.exists() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = SiloTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SiloTheme.radius.md,
            color = SiloTheme.colors.surface1,
            border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (file != null) {
                    AsyncImage(
                        model = file,
                        contentDescription = block.text.ifBlank { stringResource(R.string.block_image) },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 320.dp)
                            .clip(SiloTheme.radius.md)
                            .clickable {
                                onFocused()
                                onOpenFullscreen(file, block.text)
                            }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SiloTheme.spacing.xl),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BrokenImage,
                            contentDescription = null,
                            tint = SiloTheme.colors.textMuted
                        )
                        Text(
                            text = stringResource(R.string.editor_image_missing),
                            style = SiloTheme.typography.bodyMedium,
                            color = SiloTheme.colors.textSecondary
                        )
                    }
                }

                if (!readOnly) {
                    IconButton(
                        onClick = onRemoveImage,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(SiloTheme.spacing.xs)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SiloTheme.colors.scrim
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.editor_remove_image),
                                tint = SiloTheme.colors.textPrimary,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        BasicTextField(
            value = block.text,
            onValueChange = { onCaptionChanged(it, it.length, it.length) },
            readOnly = readOnly,
            singleLine = true,
            textStyle = SiloTheme.typography.caption.copy(
                color = SiloTheme.colors.textSecondary,
                textDirection = TextDirection.Content
            ),
            cursorBrush = SolidColor(SiloTheme.colors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SiloTheme.spacing.xs)
                .onFocusChanged { if (it.isFocused) onFocused() },
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (block.text.isEmpty() && !readOnly) {
                        Text(
                            text = stringResource(R.string.editor_image_caption_placeholder),
                            style = SiloTheme.typography.caption,
                            color = SiloTheme.colors.textMuted
                        )
                    }
                    inner()
                }
            }
        )
    }
}
