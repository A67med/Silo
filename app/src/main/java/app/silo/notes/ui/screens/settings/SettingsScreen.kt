package app.silo.notes.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.silo.notes.BuildConfig
import app.silo.notes.R
import app.silo.notes.core.FormatUtils
import app.silo.notes.data.local.BackupRestoreMode
import app.silo.notes.domain.model.AppLanguage
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.ui.components.MoveToFolderSheet
import app.silo.notes.ui.components.SiloLogoMark
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.screens.home.SiloFilterPill
import app.silo.notes.ui.theme.MidnightSlateColors
import app.silo.notes.ui.theme.ObsidianDarkColors
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.SiloThemeMode
import app.silo.notes.ui.theme.WarmPaperLightColors
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onOpenTrashNotes: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val tick = rememberSiloHaptics()
    var showDefaultFolderPicker by remember { mutableStateOf(false) }

    LaunchedEffect(resources) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                SettingsEvent.BackupSaved -> resources.getString(R.string.backup_success)
                is SettingsEvent.BackupRestored -> resources.getString(R.string.backup_restore_success, event.notesCount)
                is SettingsEvent.BackupError -> resources.getString(R.string.backup_invalid, event.reason)
                is SettingsEvent.OrphansCleaned -> resources.getString(R.string.settings_clean_orphans_done, event.count)
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.createBackup(uri)
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.inspectBackupForRestore(uri)
    }

    Scaffold(
        containerColor = SiloTheme.colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = SiloTheme.typography.screenTitle,
                    color = SiloTheme.colors.textPrimary
                )
            }
        }
    ) { innerPadding ->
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
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.lg)
        ) {
            // 1. Appearance Section
            item(key = "__appearance__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_appearance)) {
                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = SiloTheme.typography.labelMedium,
                        color = SiloTheme.colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                    ) {
                        ThemePreviewTile(
                            label = stringResource(R.string.theme_obsidian),
                            bg = ObsidianDarkColors.background,
                            surface = ObsidianDarkColors.surface2,
                            accent = ObsidianDarkColors.accent,
                            selected = state.preferences.themeMode == SiloThemeMode.OBSIDIAN_DARK,
                            onClick = { tick(); viewModel.setThemeMode(SiloThemeMode.OBSIDIAN_DARK) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemePreviewTile(
                            label = stringResource(R.string.theme_warm_paper),
                            bg = WarmPaperLightColors.background,
                            surface = WarmPaperLightColors.surface2,
                            accent = WarmPaperLightColors.accent,
                            selected = state.preferences.themeMode == SiloThemeMode.WARM_PAPER_LIGHT,
                            onClick = { tick(); viewModel.setThemeMode(SiloThemeMode.WARM_PAPER_LIGHT) },
                            modifier = Modifier.weight(1f)
                        )
                        ThemePreviewTile(
                            label = stringResource(R.string.theme_midnight_slate),
                            bg = MidnightSlateColors.background,
                            surface = MidnightSlateColors.surface2,
                            accent = MidnightSlateColors.accent,
                            selected = state.preferences.themeMode == SiloThemeMode.MIDNIGHT_SLATE,
                            onClick = { tick(); viewModel.setThemeMode(SiloThemeMode.MIDNIGHT_SLATE) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(SiloTheme.spacing.xs))
                    Text(
                        text = stringResource(R.string.settings_language),
                        style = SiloTheme.typography.labelMedium,
                        color = SiloTheme.colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloFilterPill(
                            label = stringResource(R.string.lang_system),
                            selected = state.preferences.language == AppLanguage.SYSTEM,
                            onClick = { tick(); viewModel.setLanguage(AppLanguage.SYSTEM) }
                        )
                        SiloFilterPill(
                            label = stringResource(R.string.lang_english),
                            selected = state.preferences.language == AppLanguage.ENGLISH,
                            onClick = { tick(); viewModel.setLanguage(AppLanguage.ENGLISH) }
                        )
                        SiloFilterPill(
                            label = stringResource(R.string.lang_arabic),
                            selected = state.preferences.language == AppLanguage.ARABIC,
                            onClick = { tick(); viewModel.setLanguage(AppLanguage.ARABIC) }
                        )
                    }

                    Spacer(modifier = Modifier.height(SiloTheme.spacing.xs))
                    Text(
                        text = stringResource(R.string.settings_default_layout),
                        style = SiloTheme.typography.labelMedium,
                        color = SiloTheme.colors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)) {
                        SiloFilterPill(
                            label = stringResource(R.string.layout_grid),
                            selected = state.preferences.layoutMode == NotesLayoutMode.MASONRY,
                            onClick = { tick(); viewModel.setLayoutMode(NotesLayoutMode.MASONRY) }
                        )
                        SiloFilterPill(
                            label = stringResource(R.string.layout_list),
                            selected = state.preferences.layoutMode == NotesLayoutMode.LIST,
                            onClick = { tick(); viewModel.setLayoutMode(NotesLayoutMode.LIST) }
                        )
                    }
                }
            }

            // 2. Workspace & Editor Preferences
            item(key = "__workspace__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_workspace)) {
                    val defaultFolderName = state.folders
                        .firstOrNull { it.id == state.preferences.defaultFolderId }
                        ?.name
                        ?: stringResource(R.string.editor_no_folder)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SiloTheme.radius.sm)
                            .clickable { showDefaultFolderPicker = true }
                            .padding(vertical = SiloTheme.spacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_default_folder),
                            style = SiloTheme.typography.bodyLarge,
                            color = SiloTheme.colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = defaultFolderName,
                            style = SiloTheme.typography.labelMedium,
                            color = SiloTheme.colors.accent
                        )
                    }

                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_show_word_count),
                        checked = state.preferences.showWordCount,
                        onCheckedChange = { tick(); viewModel.setShowWordCount(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_auto_continue_lists),
                        checked = state.preferences.autoContinueLists,
                        onCheckedChange = { tick(); viewModel.setAutoContinueLists(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_haptics),
                        checked = state.preferences.hapticsEnabled,
                        onCheckedChange = { viewModel.setHapticsEnabled(it) }
                    )
                }
            }

            // 3. Local Backup & Data Ownership
            item(key = "__backup__") {
                SettingsGroupCard(title = stringResource(R.string.backup_section_title)) {
                    SettingsActionRow(
                        icon = Icons.Outlined.Archive,
                        title = stringResource(R.string.backup_create),
                        subtitle = stringResource(R.string.backup_create_subtitle),
                        enabled = !state.isBusy,
                        onClick = {
                            val fileName = "silo-backup-${LocalDate.now()}.zip"
                            createBackupLauncher.launch(fileName)
                        }
                    )
                    SettingsActionRow(
                        icon = Icons.Outlined.Restore,
                        title = stringResource(R.string.backup_restore),
                        subtitle = stringResource(R.string.backup_restore_subtitle),
                        enabled = !state.isBusy,
                        onClick = {
                            restoreBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        }
                    )
                }
            }

            // 4. Storage & Trash Management
            item(key = "__storage__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_storage)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.settings_storage_usage),
                            style = SiloTheme.typography.bodyLarge,
                            color = SiloTheme.colors.textPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_storage_detail,
                                FormatUtils.formatBytes(state.storageStats.totalBytes),
                                state.storageStats.attachmentCount
                            ),
                            style = SiloTheme.typography.caption,
                            color = SiloTheme.colors.textSecondary
                        )
                    }

                    SettingsActionRow(
                        icon = Icons.Outlined.CleaningServices,
                        title = stringResource(R.string.settings_clean_orphans),
                        subtitle = null,
                        enabled = !state.isBusy,
                        onClick = { tick(); viewModel.cleanOrphanAttachments() }
                    )
                    SettingsActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = stringResource(R.string.settings_open_trash, state.storageStats.trashedNotesCount),
                        subtitle = null,
                        enabled = true,
                        onClick = onOpenTrashNotes
                    )
                }
            }

            // 5. About Silo
            item(key = "__about__") {
                Surface(
                    shape = SiloTheme.radius.lg,
                    color = SiloTheme.colors.surface1,
                    border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(SiloTheme.spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_section_about),
                            style = SiloTheme.typography.labelMedium,
                            color = SiloTheme.colors.textMuted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
                        ) {
                            SiloLogoMark(size = 34.dp)
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = SiloTheme.typography.brandWordmark,
                                    color = SiloTheme.colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.brand_tagline),
                                    style = SiloTheme.typography.caption,
                                    color = SiloTheme.colors.accent
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.settings_privacy_statement),
                            style = SiloTheme.typography.bodyMedium,
                            color = SiloTheme.colors.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                            style = SiloTheme.typography.labelSmall,
                            color = SiloTheme.colors.textMuted
                        )
                    }
                }
            }
        }
    }

    if (showDefaultFolderPicker) {
        MoveToFolderSheet(
            folders = state.folders,
            selectedFolderId = state.preferences.defaultFolderId,
            onSelectFolder = viewModel::setDefaultFolderId,
            onDismiss = { showDefaultFolderPicker = false }
        )
    }

    state.pendingRestorePreview?.let { preview ->
        val m = preview.manifest
        AlertDialog(
            onDismissRequest = viewModel::dismissRestorePreview,
            containerColor = SiloTheme.colors.surface3,
            title = {
                Text(
                    text = stringResource(R.string.backup_restore_dialog_title),
                    style = SiloTheme.typography.heading3
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)) {
                    Text(
                        text = stringResource(
                            R.string.backup_restore_summary,
                            m.notesCount,
                            m.foldersCount,
                            m.tagsCount,
                            m.attachmentsCount
                        ),
                        style = SiloTheme.typography.bodyMedium,
                        color = SiloTheme.colors.textSecondary
                    )
                    Button(
                        onClick = { viewModel.confirmRestore(BackupRestoreMode.MERGE) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SiloTheme.colors.accent,
                            contentColor = SiloTheme.colors.onAccent
                        )
                    ) {
                        Text(stringResource(R.string.backup_restore_merge))
                    }
                    OutlinedButton(
                        onClick = { viewModel.confirmRestore(BackupRestoreMode.REPLACE) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.backup_restore_replace),
                            color = SiloTheme.colors.danger
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestorePreview) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = SiloTheme.radius.lg,
        color = SiloTheme.colors.surface1,
        border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(SiloTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
        ) {
            Text(
                text = title,
                style = SiloTheme.typography.heading3,
                color = SiloTheme.colors.textPrimary
            )
            content()
        }
    }
}

@Composable
private fun ThemePreviewTile(
    label: String,
    bg: Color,
    surface: Color,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(SiloTheme.radius.md)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.md,
        color = bg,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) SiloTheme.colors.accent else SiloTheme.colors.borderStrong
        )
    ) {
        Column(
            modifier = Modifier.padding(SiloTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(surface)
                        .border(0.5.dp, accent.copy(alpha = 0.4f), CircleShape)
                )
            }
            Text(
                text = label,
                style = SiloTheme.typography.labelSmall,
                color = if (bg == WarmPaperLightColors.background) Color(0xFF1E1D1A) else Color(0xFFECEEF2),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloTheme.radius.sm)
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = SiloTheme.typography.bodyLarge,
            color = SiloTheme.colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String?,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloTheme.radius.sm)
            .clickable(enabled = enabled, onClick = onClick),
        shape = SiloTheme.radius.sm,
        color = SiloTheme.colors.surface2
    ) {
        Row(
            modifier = Modifier.padding(SiloTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SiloTheme.colors.accent,
                modifier = Modifier.size(SiloTheme.iconSizes.md)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = SiloTheme.typography.bodyLarge,
                    color = SiloTheme.colors.textPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = SiloTheme.typography.caption,
                        color = SiloTheme.colors.textSecondary
                    )
                }
            }
        }
    }
}
