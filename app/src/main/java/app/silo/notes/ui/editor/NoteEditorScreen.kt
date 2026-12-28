@file:Suppress("DEPRECATION")

package app.silo.notes.ui.editor

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silo.notes.R
import app.silo.notes.core.BidiTextUtils
import app.silo.notes.core.FormatUtils
import app.silo.notes.domain.model.BlockAlignment
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.ImageAttachment
import app.silo.notes.domain.model.ImageLayoutConfig
import app.silo.notes.ui.components.ConfirmDestructiveDialog
import app.silo.notes.ui.components.MoveToFolderSheet
import app.silo.notes.ui.components.NoteTagsSheet
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloStatusPulseDot
import app.silo.notes.ui.theme.SiloTheme
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    onNavigateBack: () -> Unit,
    onOpenNote: (String) -> Unit = {},
    viewModel: NoteEditorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val folders by viewModel.allFolders.collectAsStateWithLifecycle()
    val tags by viewModel.allTags.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val tick = rememberSiloHaptics()
    val reducedMotion = LocalSiloReducedMotion.current

    var showFolderSheet by rememberSaveable { mutableStateOf(false) }
    var showTagsSheet by rememberSaveable { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showOutlineSheet by rememberSaveable { mutableStateOf(false) }
    var showLinkDialog by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showPermanentDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingReplaceImageBlockId by remember { mutableStateOf<String?>(null) }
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
        if (state.isFocusMode) {
            viewModel.toggleFocusMode()
        } else {
            viewModel.flushPendingSave()
            onNavigateBack()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                EditorUiEvent.NavigateBack -> onNavigateBack()
                is EditorUiEvent.OpenNote -> onOpenNote(event.noteId)
                is EditorUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    LaunchedEffect(state.isReadingMode) {
        if (state.isReadingMode) {
            keyboardController?.hide()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val replaceTarget = pendingReplaceImageBlockId
        pendingReplaceImageBlockId = null
        if (uri != null) {
            viewModel.onImportImage(uri, replaceBlockId = replaceTarget)
        }
    }

    val exportSuccessLabel = stringResource(R.string.export_success)
    val lockedLabel = stringResource(R.string.editor_note_locked_msg)
    val unlockedLabel = stringResource(R.string.editor_note_unlocked_msg)
    val codeCopiedLabel = stringResource(R.string.editor_code_copied)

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
    val effectiveReadOnly = state.isTrashed || state.isReadingMode

    Scaffold(
        containerColor = SiloTheme.colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EditorTopBar(
                saveStatus = state.saveStatus,
                showWordCount = prefs.showWordCount,
                showReadingTime = prefs.showReadingTime,
                wordCount = state.wordCount,
                readingTimeMinutes = state.readingTimeMinutes,
                isPinned = state.isPinned,
                isFavorite = state.isFavorite,
                isArchived = state.isArchived,
                isTrashed = state.isTrashed,
                isLocked = state.isLocked,
                isReadingMode = state.isReadingMode,
                isFocusMode = state.isFocusMode,
                showMoreMenu = showMoreMenu,
                onShowMoreMenuChange = { showMoreMenu = it },
                onBack = {
                    viewModel.flushPendingSave()
                    onNavigateBack()
                },
                onToggleReadingMode = { tick(); viewModel.toggleReadingMode() },
                onToggleFocusMode = { tick(); viewModel.toggleFocusMode() },
                onTogglePin = { tick(); viewModel.togglePinned() },
                onToggleFavorite = { tick(); viewModel.toggleFavorite() },
                onToggleLock = {
                    tick()
                    viewModel.toggleLocked(if (state.isLocked) unlockedLabel else lockedLabel)
                },
                onOpenOutline = { showOutlineSheet = true },
                onDuplicateNote = { tick(); viewModel.duplicateCurrentNote() },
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
            AnimatedVisibility(
                visible = !effectiveReadOnly && prefs.showToolbarByDefault,
                enter = expandVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeOut()
            ) {
                EditorFormattingToolbar(
                    focusedBlockType = focusedBlock?.type,
                    focusedAlignment = focusedBlock?.alignment ?: BlockAlignment.START,
                    activeStyles = state.activeInlineStyles,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onUndo = viewModel::onUndo,
                    onRedo = viewModel::onRedo,
                    onChangeBlockType = viewModel::onChangeBlockType,
                    onChangeAlignment = viewModel::onChangeBlockAlignment,
                    onToggleInlineStyle = viewModel::onToggleInlineStyle,
                    onInsertLinkClick = { showLinkDialog = true },
                    onInsertBlock = viewModel::onInsertBlock,
                    onPickImage = {
                        pendingReplaceImageBlockId = null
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
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = SiloTheme.spacing.xl,
                end = SiloTheme.spacing.xl,
                top = SiloTheme.spacing.sm,
                bottom = 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.paragraphSpacing.blockGap)
        ) {
            // Compact Metadata Strip (collapses cleanly in Distraction-Free Focus Mode)
            item(key = "__header_meta__") {
                AnimatedVisibility(
                    visible = !state.isFocusMode,
                    enter = expandVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeIn(),
                    exit = shrinkVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeOut()
                ) {
                    EditorMetadataHeader(
                        folderName = state.folderName,
                        folderColorKey = state.folderColorKey,
                        tags = state.assignedTags,
                        updatedAt = state.updatedAt,
                        isLocked = state.isLocked,
                        onClickFolder = { showFolderSheet = true },
                        onClickAddTag = { showTagsSheet = true }
                    )
                }
            }

            // Editable Bidi-Safe Note Title
            item(key = "__header_title__") {
                EditorTitleField(
                    title = state.document.title,
                    externalSyncRevision = state.document.externalSyncRevision,
                    readOnly = effectiveReadOnly,
                    autoFocus = state.document.title.isEmpty() && state.document.focusedBlockId == null && !effectiveReadOnly,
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
                    externalSyncRevision = state.document.externalSyncRevision,
                    numberedOrdinal = numberedOrdinals[block.id] ?: 1,
                    attachment = block.attachmentId?.let { state.attachments[it] },
                    resolveFile = viewModel::resolveAttachmentFile,
                    readOnly = effectiveReadOnly,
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
                    onImageLayoutCommitted = { layout ->
                        viewModel.onUpdateImageLayout(block.id, layout)
                    },
                    onReplaceImage = {
                        pendingReplaceImageBlockId = block.id
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDeleteBlock = {
                        tick()
                        viewModel.onDeleteBlock(block.id)
                    },
                    onOpenFullscreenImage = { file, caption ->
                        fullscreenImageState = file to caption
                    },
                    onCopyCode = { code ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Code", code))
                        coroutineScope.launch { snackbarHostState.showSnackbar(codeCopiedLabel) }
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

    if (showOutlineSheet) {
        DocumentOutlineAndStatsSheet(
            state = state,
            onJumpToBlockIndex = { blockIdx ->
                showOutlineSheet = false
                coroutineScope.launch {
                    // +2 accounts for __header_meta__ and __header_title__
                    listState.animateScrollToItem((blockIdx + 2).coerceAtLeast(0))
                }
            },
            onDismiss = { showOutlineSheet = false }
        )
    }

    if (showLinkDialog) {
        InsertLinkDialog(
            hasSelection = state.document.selectionStart != state.document.selectionEnd,
            onConfirm = { url, label ->
                viewModel.onApplyLink(url, label)
                showLinkDialog = false
            },
            onDismiss = { showLinkDialog = false }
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
                    .navigationBarsPadding()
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
    showReadingTime: Boolean,
    wordCount: Int,
    readingTimeMinutes: Int,
    isPinned: Boolean,
    isFavorite: Boolean,
    isArchived: Boolean,
    isTrashed: Boolean,
    isLocked: Boolean,
    isReadingMode: Boolean,
    isFocusMode: Boolean,
    showMoreMenu: Boolean,
    onShowMoreMenuChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onToggleReadingMode: () -> Unit,
    onToggleFocusMode: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleLock: () -> Unit,
    onOpenOutline: () -> Unit,
    onDuplicateNote: () -> Unit,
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

        // Animated Save Status + Compact Metrics
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(SiloTheme.radius.sm)
                .clickable(onClick = onOpenOutline)
                .padding(horizontal = SiloTheme.spacing.xs, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (saveStatus != EditorSaveStatus.LOADING) {
                SiloStatusPulseDot(
                    isPulsing = saveStatus == EditorSaveStatus.SAVING,
                    activeColor = SiloTheme.colors.accent,
                    settledColor = SiloTheme.colors.textMuted.copy(alpha = 0.65f)
                )
            }
            val statusLabel = when (saveStatus) {
                EditorSaveStatus.LOADING -> ""
                EditorSaveStatus.SAVING -> stringResource(R.string.editor_status_saving)
                EditorSaveStatus.SAVED -> stringResource(R.string.editor_status_saved)
            }
            val metaSummary = buildString {
                append(statusLabel)
                if (!isFocusMode && showWordCount) {
                    if (isNotEmpty()) append(" · ")
                    append(stringResource(R.string.editor_word_count, wordCount))
                }
                if (!isFocusMode && showReadingTime && readingTimeMinutes > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(stringResource(R.string.editor_read_time_short, readingTimeMinutes))
                }
            }
            Text(
                text = metaSummary,
                style = SiloTheme.typography.labelSmall,
                color = SiloTheme.colors.textMuted,
                maxLines = 1
            )
        }

        if (!isTrashed) {
            // Focus / Distraction-Free toggle
            IconButton(onClick = onToggleFocusMode) {
                Icon(
                    imageVector = if (isFocusMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    contentDescription = stringResource(R.string.editor_focus_mode),
                    tint = if (isFocusMode) SiloTheme.colors.accent else SiloTheme.colors.textSecondary
                )
            }

            // Reading / Editing toggle
            IconButton(onClick = onToggleReadingMode) {
                Icon(
                    imageVector = if (isReadingMode) Icons.Outlined.Edit else Icons.Outlined.AutoStories,
                    contentDescription = stringResource(
                        if (isReadingMode) R.string.editor_mode_edit else R.string.editor_mode_read
                    ),
                    tint = if (isReadingMode) SiloTheme.colors.accent else SiloTheme.colors.textSecondary
                )
            }

            if (!isFocusMode) {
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
                        text = { Text(stringResource(R.string.editor_outline_info)) },
                        leadingIcon = { Icon(Icons.Outlined.Info, null) },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onOpenOutline()
                        }
                    )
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
                        text = {
                            Text(
                                stringResource(
                                    if (isLocked) R.string.action_unlock_note else R.string.action_lock_note
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(if (isLocked) Icons.Outlined.LockOpen else Icons.Filled.Lock, null)
                        },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onToggleLock()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_duplicate)) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = {
                            onShowMoreMenuChange(false)
                            onDuplicateNote()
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
    isLocked: Boolean,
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

            if (isLocked) {
                Surface(
                    shape = SiloTheme.radius.pill,
                    color = SiloTheme.colors.accentContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = SiloTheme.colors.accent,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = stringResource(R.string.editor_locked_badge),
                            style = SiloTheme.typography.labelSmall,
                            color = SiloTheme.colors.onAccentContainer
                        )
                    }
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

/**
 * Bidi-safe editable title field using synchronous [TextFieldValue] with revision-gated external
 * sync so Arabic IME composing spans and cursor positions are never disrupted during fast typing.
 */
@Composable
private fun EditorTitleField(
    title: String,
    externalSyncRevision: Long,
    readOnly: Boolean,
    autoFocus: Boolean,
    onTitleChange: (String) -> Unit,
    onFocused: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val appLayoutDir = LocalLayoutDirection.current

    var tfv by remember {
        mutableStateOf(TextFieldValue(text = title, selection = TextRange(title.length)))
    }
    var lastSyncedRevision by remember { mutableLongStateOf(externalSyncRevision) }

    if (lastSyncedRevision != externalSyncRevision) {
        lastSyncedRevision = externalSyncRevision
        if (tfv.text != title) {
            tfv = TextFieldValue(text = title, selection = TextRange(title.length))
        }
    }

    LaunchedEffect(autoFocus, readOnly) {
        if (autoFocus && !readOnly) {
            val ignored = runCatching { focusRequester.requestFocus() }
            ignored.getOrNull()
        }
    }

    val resolvedLayoutDir = remember(tfv.text, appLayoutDir) {
        BidiTextUtils.resolveLayoutDirection(tfv.text, appLayoutDir)
    }
    val resolvedTextDir = remember(tfv.text, resolvedLayoutDir) {
        BidiTextUtils.resolveTextDirection(tfv.text, resolvedLayoutDir)
    }

    CompositionLocalProvider(LocalLayoutDirection provides resolvedLayoutDir) {
        BasicTextField(
            value = tfv,
            onValueChange = { incoming ->
                val sanitized = incoming.text.replace("\n", " ")
                val next = if (sanitized != incoming.text) {
                    incoming.copy(text = sanitized, selection = TextRange(incoming.selection.start.coerceAtMost(sanitized.length)))
                } else {
                    incoming
                }
                tfv = next
                onTitleChange(next.text)
            },
            readOnly = readOnly,
            textStyle = SiloTheme.typography.noteTitle.copy(
                color = SiloTheme.colors.textPrimary,
                textDirection = resolvedTextDir,
                textAlign = TextAlign.Start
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
                    if (tfv.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.editor_title_placeholder),
                            style = SiloTheme.typography.noteTitle.copy(
                                textDirection = resolvedTextDir,
                                textAlign = TextAlign.Start
                            ),
                            color = SiloTheme.colors.textMuted,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

@Composable
private fun EditorBlockRow(
    block: EditableBlockState,
    isFocused: Boolean,
    requestedSelStart: Int,
    requestedSelEnd: Int,
    focusRequestToken: Long,
    externalSyncRevision: Long,
    numberedOrdinal: Int,
    attachment: ImageAttachment?,
    resolveFile: (String) -> File,
    readOnly: Boolean,
    onTextAndSelectionChanged: (String, Int, Int) -> Unit,
    onFocusAndSelectionChanged: (Int, Int) -> Unit,
    onBackspaceAtStart: () -> Boolean,
    onToggleChecklist: () -> Unit,
    onImageLayoutCommitted: (ImageLayoutConfig) -> Unit,
    onReplaceImage: () -> Unit,
    onDeleteBlock: () -> Unit,
    onOpenFullscreenImage: (File, String) -> Unit,
    onCopyCode: (String) -> Unit,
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
                    color = if (isFocused && !readOnly) SiloTheme.colors.accent else SiloTheme.colors.borderStrong,
                    thickness = if (isFocused && !readOnly) 2.dp else 1.dp
                )
            }
        }

        BlockType.IMAGE -> {
            ResizableImageBlock(
                block = block,
                isSelected = isFocused,
                externalSyncRevision = externalSyncRevision,
                attachment = attachment,
                resolveFile = resolveFile,
                readOnly = readOnly,
                onSelect = { onFocusAndSelectionChanged(0, 0) },
                onImageLayoutCommitted = onImageLayoutCommitted,
                onCaptionChanged = onTextAndSelectionChanged,
                onReplaceImage = onReplaceImage,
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
                externalSyncRevision = externalSyncRevision,
                numberedOrdinal = numberedOrdinal,
                readOnly = readOnly,
                onTextAndSelectionChanged = onTextAndSelectionChanged,
                onFocusAndSelectionChanged = onFocusAndSelectionChanged,
                onBackspaceAtStart = onBackspaceAtStart,
                onToggleChecklist = onToggleChecklist,
                onCopyCode = onCopyCode,
                modifier = modifier
            )
        }
    }
}

/**
 * Core textual block editor with native Android/Compose UAX #9 bidirectional support:
 * 1. Computes live paragraph direction from `tfv.text` (never lagging ViewModel state).
 * 2. Provides per-block [LocalLayoutDirection] so Arabic RTL blocks align bullets, checklists,
 *    quote bars, and start-alignment naturally on the RIGHT edge, while LTR blocks stay on LEFT.
 * 3. NEVER uses `IntrinsicSize.Min` on a Row containing `BasicTextField` (prevents Compose RTL
 *    cursor/measurement glitches).
 * 4. Synchronizes external text changes strictly on `externalSyncRevision` bumps so active
 *    Arabic/English IME composition spans and cursor offsets are never overwritten mid-typing.
 */
@Composable
private fun TextualBlockItem(
    block: EditableBlockState,
    isFocused: Boolean,
    requestedSelStart: Int,
    requestedSelEnd: Int,
    focusRequestToken: Long,
    externalSyncRevision: Long,
    numberedOrdinal: Int,
    readOnly: Boolean,
    onTextAndSelectionChanged: (String, Int, Int) -> Unit,
    onFocusAndSelectionChanged: (Int, Int) -> Unit,
    onBackspaceAtStart: () -> Boolean,
    onToggleChecklist: () -> Unit,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val appLayoutDir = LocalLayoutDirection.current
    val reducedMotion = LocalSiloReducedMotion.current

    var tfv by remember(block.id) {
        mutableStateOf(
            TextFieldValue(
                text = block.text,
                selection = TextRange(block.text.length)
            )
        )
    }
    var lastSyncedRevision by remember(block.id) { mutableLongStateOf(externalSyncRevision) }

    // Sync ONLY on external structural changes (load, undo/redo, split, merge, markdown shortcut, link insert)
    if (lastSyncedRevision != externalSyncRevision) {
        lastSyncedRevision = externalSyncRevision
        if (tfv.text != block.text) {
            val safeStart = (if (isFocused) requestedSelStart else block.text.length).coerceIn(0, block.text.length)
            val safeEnd = (if (isFocused) requestedSelEnd else block.text.length).coerceIn(0, block.text.length)
            tfv = TextFieldValue(
                text = block.text,
                selection = TextRange(safeStart, safeEnd)
            )
        }
    }

    LaunchedEffect(isFocused, focusRequestToken, readOnly) {
        if (isFocused && !readOnly && focusRequestToken > 0L) {
            val s = requestedSelStart.coerceIn(0, tfv.text.length)
            val e = requestedSelEnd.coerceIn(0, tfv.text.length)
            if (tfv.selection.start != s || tfv.selection.end != e) {
                tfv = tfv.copy(selection = TextRange(s, e))
            }
            val ignored = runCatching { focusRequester.requestFocus() }
            ignored.getOrNull()
        }
    }

    val baseStyle = when (block.type) {
        BlockType.HEADING_1 -> SiloTheme.typography.heading1
        BlockType.HEADING_2 -> SiloTheme.typography.heading2
        BlockType.HEADING_3 -> SiloTheme.typography.heading3
        BlockType.CAPTION -> SiloTheme.typography.caption
        BlockType.QUOTE -> SiloTheme.typography.quote
        BlockType.CODE_BLOCK -> SiloTheme.typography.inlineCode
        else -> SiloTheme.typography.bodyLarge
    }

    val textColor by animateColorAsState(
        targetValue = when {
            block.type == BlockType.CHECKLIST && block.isChecked -> SiloTheme.colors.textMuted
            block.type == BlockType.CAPTION -> SiloTheme.colors.textSecondary
            else -> SiloTheme.colors.textPrimary
        },
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "BlockTextColor"
    )

    val resolvedBlockLayoutDir = remember(tfv.text, block.type, appLayoutDir) {
        if (block.type == BlockType.CODE_BLOCK) {
            LayoutDirection.Ltr
        } else {
            BidiTextUtils.resolveLayoutDirection(tfv.text, appLayoutDir)
        }
    }
    val resolvedTextDir = remember(tfv.text, block.type, resolvedBlockLayoutDir) {
        if (block.type == BlockType.CODE_BLOCK) {
            androidx.compose.ui.text.style.TextDirection.Ltr
        } else {
            BidiTextUtils.resolveTextDirection(tfv.text, resolvedBlockLayoutDir)
        }
    }
    val resolvedTextAlign = when (block.alignment) {
        BlockAlignment.START -> TextAlign.Start
        BlockAlignment.CENTER -> TextAlign.Center
        BlockAlignment.END -> TextAlign.End
    }

    val placeholderText = stringResource(
        when (block.type) {
            BlockType.HEADING_1 -> R.string.editor_heading1_placeholder
            BlockType.HEADING_2 -> R.string.editor_heading2_placeholder
            BlockType.HEADING_3 -> R.string.editor_heading3_placeholder
            BlockType.CAPTION -> R.string.editor_caption_placeholder
            BlockType.CHECKLIST -> R.string.editor_checklist_placeholder
            BlockType.BULLET_LIST, BlockType.NUMBERED_LIST -> R.string.editor_list_placeholder
            BlockType.QUOTE -> R.string.editor_quote_placeholder
            BlockType.CALLOUT -> R.string.editor_callout_placeholder
            BlockType.CODE_BLOCK -> R.string.editor_code_placeholder
            else -> R.string.editor_body_placeholder
        }
    )

    val codeBackgroundColor = SiloTheme.colors.codeBackground
    val accentColor = SiloTheme.colors.accent
    val highlightFill = SiloTheme.colors.highlightFill
    val visualTransformation = remember(
        block.spans,
        block.isChecked,
        block.type,
        codeBackgroundColor,
        accentColor,
        highlightFill
    ) {
        BlockSpanVisualTransformation(
            spans = if (block.type == BlockType.CODE_BLOCK) emptyList() else block.spans,
            codeBackground = codeBackgroundColor,
            codeTextColor = accentColor,
            highlightBackground = highlightFill,
            linkColor = accentColor,
            strikethroughAll = block.type == BlockType.CHECKLIST && block.isChecked
        )
    }

    val topPadding = when (block.type) {
        BlockType.HEADING_1 -> 12.dp
        BlockType.HEADING_2 -> 8.dp
        BlockType.HEADING_3 -> 4.dp
        else -> 2.dp
    }

    val quoteBarColor = SiloTheme.colors.quoteBar

    CompositionLocalProvider(LocalLayoutDirection provides resolvedBlockLayoutDir) {
        val textFieldContent: @Composable (Modifier) -> Unit = { fieldModifier ->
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
                    textDirection = resolvedTextDir,
                    textAlign = resolvedTextAlign
                ),
                cursorBrush = SolidColor(SiloTheme.colors.accent),
                visualTransformation = visualTransformation,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (block.type == BlockType.CODE_BLOCK) {
                        KeyboardCapitalization.None
                    } else {
                        KeyboardCapitalization.Sentences
                    }
                ),
                modifier = fieldModifier
                    .testTag("editor_block_field_${block.id}")
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onFocusAndSelectionChanged(tfv.selection.start, tfv.selection.end)
                        }
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        if (
                            !readOnly &&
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
                        if (tfv.text.isEmpty() && !readOnly && (isFocused || block.type != BlockType.BODY)) {
                            Text(
                                text = placeholderText,
                                style = baseStyle.copy(
                                    textDirection = resolvedTextDir,
                                    textAlign = resolvedTextAlign
                                ),
                                color = SiloTheme.colors.textMuted,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }

        when (block.type) {
            BlockType.CODE_BLOCK -> {
                Surface(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(vertical = SiloTheme.spacing.xs),
                    shape = SiloTheme.radius.md,
                    color = SiloTheme.colors.codeBackground,
                    border = BorderStroke(
                        1.dp,
                        if (isFocused && !readOnly) SiloTheme.colors.accent.copy(alpha = 0.6f)
                        else SiloTheme.colors.borderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SiloTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.block_code_block),
                                style = SiloTheme.typography.labelSmall,
                                color = SiloTheme.colors.accent
                            )
                            if (tfv.text.isNotBlank()) {
                                Surface(
                                    modifier = Modifier
                                        .clip(SiloTheme.radius.pill)
                                        .clickable { onCopyCode(tfv.text) },
                                    shape = SiloTheme.radius.pill,
                                    color = SiloTheme.colors.surface2
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = stringResource(R.string.action_copy),
                                            tint = SiloTheme.colors.textSecondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.action_copy),
                                            style = SiloTheme.typography.labelSmall,
                                            color = SiloTheme.colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                        textFieldContent(Modifier.fillMaxWidth())
                    }
                }
            }

            BlockType.CALLOUT -> {
                Surface(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(vertical = SiloTheme.spacing.xs),
                    shape = SiloTheme.radius.md,
                    color = SiloTheme.colors.calloutBackground,
                    border = BorderStroke(
                        1.dp,
                        if (isFocused && !readOnly) SiloTheme.colors.accent.copy(alpha = 0.7f)
                        else SiloTheme.colors.accent.copy(alpha = 0.28f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SiloTheme.spacing.md),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            tint = SiloTheme.colors.accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(19.dp)
                        )
                        textFieldContent(Modifier.weight(1f))
                    }
                }
            }

            BlockType.QUOTE -> {
                // Draw quote bar directly on the start edge using drawBehind (NO IntrinsicSize.Min!)
                Box(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(top = topPadding, bottom = 2.dp)
                        .drawBehind {
                            val barWidth = 3.dp.toPx()
                            val x = if (layoutDirection == LayoutDirection.Rtl) {
                                size.width - barWidth
                            } else {
                                0f
                            }
                            drawRoundRect(
                                color = quoteBarColor,
                                topLeft = Offset(x, 2.dp.toPx()),
                                size = Size(barWidth, (size.height - 4.dp.toPx()).coerceAtLeast(12f)),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                        .padding(start = 14.dp)
                ) {
                    textFieldContent(Modifier.fillMaxWidth())
                }
            }

            else -> {
                Row(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(top = topPadding, bottom = 2.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    when (block.type) {
                        BlockType.CHECKLIST -> {
                            val checkScale by animateFloatAsState(
                                targetValue = if (block.isChecked) 1.06f else 1f,
                                animationSpec = SiloMotion.snappySpring(reducedMotion),
                                label = "CheckScale"
                            )
                            Icon(
                                imageVector = if (block.isChecked) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = stringResource(R.string.block_checklist),
                                tint = if (block.isChecked) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                                modifier = Modifier
                                    .padding(top = 3.dp, end = 10.dp)
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = checkScale
                                        scaleY = checkScale
                                    }
                                    .clickable(onClick = onToggleChecklist)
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

                        else -> Unit
                    }

                    textFieldContent(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentOutlineAndStatsSheet(
    state: NoteEditorUiState,
    onJumpToBlockIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val headings = remember(state.document.blocks) {
        state.document.blocks.mapIndexedNotNull { idx, block ->
            if (block.type == BlockType.HEADING_1 ||
                block.type == BlockType.HEADING_2 ||
                block.type == BlockType.HEADING_3
            ) {
                if (block.text.isNotBlank()) Triple(idx, block.type, block.text) else null
            } else null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = stringResource(R.string.editor_outline_info),
                style = SiloTheme.typography.heading3
            )

            // Stats metrics grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                StatTile(
                    label = stringResource(R.string.stat_words),
                    value = FormatUtils.formatCount(state.wordCount),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(R.string.stat_characters),
                    value = FormatUtils.formatCount(state.charCount),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(R.string.stat_read_time),
                    value = stringResource(R.string.editor_read_time_short, state.readingTimeMinutes.coerceAtLeast(1)),
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.stat_created_at, FormatUtils.formatFullDateTime(state.createdAt)),
                    style = SiloTheme.typography.caption,
                    color = SiloTheme.colors.textSecondary
                )
                Text(
                    text = stringResource(R.string.stat_updated_at, FormatUtils.formatFullDateTime(state.updatedAt)),
                    style = SiloTheme.typography.caption,
                    color = SiloTheme.colors.textSecondary
                )
            }

            if (headings.isNotEmpty()) {
                HorizontalDivider(color = SiloTheme.colors.borderSubtle)
                Text(
                    text = stringResource(R.string.editor_document_outline),
                    style = SiloTheme.typography.labelMedium,
                    color = SiloTheme.colors.textSecondary
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    headings.forEach { (idx, type, headingText) ->
                        val indent = when (type) {
                            BlockType.HEADING_1 -> 0.dp
                            BlockType.HEADING_2 -> 14.dp
                            else -> 28.dp
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = indent)
                                .clip(SiloTheme.radius.sm)
                                .clickable { onJumpToBlockIndex(idx) },
                            shape = SiloTheme.radius.sm,
                            color = SiloTheme.colors.surface2
                        ) {
                            Text(
                                text = headingText,
                                style = SiloTheme.typography.bodyMedium,
                                color = SiloTheme.colors.textPrimary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(SiloTheme.spacing.md))
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = SiloTheme.radius.md,
        color = SiloTheme.colors.surface2,
        border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(SiloTheme.spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = SiloTheme.typography.heading3,
                color = SiloTheme.colors.accent
            )
            Text(
                text = label,
                style = SiloTheme.typography.labelSmall,
                color = SiloTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun InsertLinkDialog(
    hasSelection: Boolean,
    onConfirm: (url: String, label: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SiloTheme.colors.surface3,
        title = {
            Text(
                text = stringResource(R.string.format_link),
                style = SiloTheme.typography.heading3
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.link_url_label)) },
                    placeholder = { Text("https://") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!hasSelection) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(stringResource(R.string.link_text_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(url, label.ifBlank { null }) },
                enabled = url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiloTheme.colors.accent,
                    contentColor = SiloTheme.colors.onAccent
                )
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
