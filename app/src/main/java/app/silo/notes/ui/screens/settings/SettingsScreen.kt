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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.ui.components.MoveToFolderSheet
import app.silo.notes.ui.components.SiloLogoMark
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.screens.home.SiloFilterPill
import app.silo.notes.ui.theme.MidnightSlateColors
import app.silo.notes.ui.theme.NordicMistLightColors
import app.silo.notes.ui.theme.ObsidianDarkColors
import app.silo.notes.ui.theme.OledBlackColors
import app.silo.notes.ui.theme.SepiaParchmentColors
import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloFontScale
import app.silo.notes.ui.theme.SiloFontStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloLineSpacing
import app.silo.notes.ui.theme.SiloNavBarStyle
import app.silo.notes.ui.theme.SiloParagraphSpacing
import app.silo.notes.ui.theme.SiloTheme
import app.silo.notes.ui.theme.SiloThemeMode
import app.silo.notes.ui.theme.WarmPaperLightColors
import app.silo.notes.ui.theme.siloPressableScale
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

    val prefs = state.preferences
    val isDark = SiloTheme.mode.isDark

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
                bottom = 136.dp
            ),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.lg)
        ) {
            // 1. Live Style Preview Card
            item(key = "__live_preview__") {
                LiveAppearancePreviewCard()
            }

            // 2. Appearance & Theme Studio
            item(key = "__appearance__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_appearance)) {
                    SettingsSubheader(stringResource(R.string.settings_theme))
                    val themeTiles = listOf(
                        Triple(SiloThemeMode.OBSIDIAN_DARK, R.string.theme_obsidian, ObsidianDarkColors),
                        Triple(SiloThemeMode.OLED_BLACK, R.string.theme_oled, OledBlackColors),
                        Triple(SiloThemeMode.WARM_PAPER_LIGHT, R.string.theme_warm_paper, WarmPaperLightColors),
                        Triple(SiloThemeMode.NORDIC_MIST_LIGHT, R.string.theme_nordic_mist, NordicMistLightColors),
                        Triple(SiloThemeMode.MIDNIGHT_SLATE, R.string.theme_midnight_slate, MidnightSlateColors),
                        Triple(SiloThemeMode.SEPIA_PARCHMENT, R.string.theme_sepia, SepiaParchmentColors)
                    )
                    themeTiles.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                        ) {
                            row.forEach { (mode, labelRes, palette) ->
                                ThemePreviewTile(
                                    label = stringResource(labelRes),
                                    bg = palette.background,
                                    surface = palette.surface2,
                                    accent = prefs.accentPreset.resolveAccent(mode.isDark),
                                    textOnBg = palette.textPrimary,
                                    selected = prefs.themeMode == mode,
                                    onClick = { tick(); viewModel.setThemeMode(mode) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    SettingsSubheader(stringResource(R.string.settings_accent_color))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SiloAccentPreset.entries.forEach { preset ->
                            val swatch = preset.resolveAccent(isDark)
                            val selected = prefs.accentPreset == preset
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .siloPressableScale(pressedScale = 0.90f)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .then(
                                        if (selected) Modifier.border(2.5.dp, SiloTheme.colors.textPrimary, CircleShape)
                                        else Modifier.border(1.dp, SiloTheme.colors.borderStrong, CircleShape)
                                    )
                                    .clickable { tick(); viewModel.setAccentPreset(preset) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = preset.key,
                                        tint = preset.resolveOnAccent(isDark),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = SiloTheme.colors.borderSubtle)

                    SettingsSubheader(stringResource(R.string.settings_language))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloFilterPill(
                            label = stringResource(R.string.lang_system),
                            selected = prefs.language == AppLanguage.SYSTEM,
                            onClick = { tick(); viewModel.setLanguage(AppLanguage.SYSTEM) }
                        )
                        SiloFilterPill(
                            label = stringResource(R.string.lang_english),
                            selected = prefs.language == AppLanguage.ENGLISH,
                            onClick = { tick(); viewModel.setLanguage(AppLanguage.ENGLISH) }
                        )
                        SiloFilterPill(
                            label = stringResource(R.string.lang_arabic),
                            selected = prefs.language == AppLanguage.ARABIC,
                            onClick = { tick(); viewModel.setLanguage(AppLanguage.ARABIC) }
                        )
                    }
                }
            }

            // 3. Typography & Reading Experience
            item(key = "__typography__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_typography)) {
                    SettingsSubheader(stringResource(R.string.settings_font_style))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloFontStyle.entries.forEach { style ->
                            val labelRes = when (style) {
                                SiloFontStyle.EDITORIAL -> R.string.font_editorial
                                SiloFontStyle.MODERN_SANS -> R.string.font_sans
                                SiloFontStyle.CLASSIC_SERIF -> R.string.font_serif
                                SiloFontStyle.STUDIO_MONO -> R.string.font_mono
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.fontStyle == style,
                                onClick = { tick(); viewModel.setFontStyle(style) }
                            )
                        }
                    }

                    SettingsSubheader(stringResource(R.string.settings_font_size))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloFontScale.entries.forEach { scale ->
                            val labelRes = when (scale) {
                                SiloFontScale.SMALL -> R.string.size_small
                                SiloFontScale.DEFAULT -> R.string.size_default
                                SiloFontScale.LARGE -> R.string.size_large
                                SiloFontScale.EXTRA_LARGE -> R.string.size_xl
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.fontScale == scale,
                                onClick = { tick(); viewModel.setFontScale(scale) }
                            )
                        }
                    }

                    SettingsSubheader(stringResource(R.string.settings_line_spacing))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloLineSpacing.entries.forEach { spacing ->
                            val labelRes = when (spacing) {
                                SiloLineSpacing.COMPACT -> R.string.density_compact
                                SiloLineSpacing.COMFORTABLE -> R.string.density_comfortable
                                SiloLineSpacing.RELAXED -> R.string.density_relaxed
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.lineSpacing == spacing,
                                onClick = { tick(); viewModel.setLineSpacing(spacing) }
                            )
                        }
                    }

                    SettingsSubheader(stringResource(R.string.settings_paragraph_spacing))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloParagraphSpacing.entries.forEach { spacing ->
                            val labelRes = when (spacing) {
                                SiloParagraphSpacing.TIGHT -> R.string.spacing_tight
                                SiloParagraphSpacing.BALANCED -> R.string.spacing_balanced
                                SiloParagraphSpacing.GENEROUS -> R.string.spacing_generous
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.paragraphSpacing == spacing,
                                onClick = { tick(); viewModel.setParagraphSpacing(spacing) }
                            )
                        }
                    }
                }
            }

            // 4. Layout, Cards & Navigation
            item(key = "__layout__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_layout)) {
                    SettingsSubheader(stringResource(R.string.settings_default_layout))
                    Row(horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)) {
                        SiloFilterPill(
                            label = stringResource(R.string.layout_grid),
                            selected = prefs.layoutMode == NotesLayoutMode.MASONRY,
                            onClick = { tick(); viewModel.setLayoutMode(NotesLayoutMode.MASONRY) }
                        )
                        SiloFilterPill(
                            label = stringResource(R.string.layout_list),
                            selected = prefs.layoutMode == NotesLayoutMode.LIST,
                            onClick = { tick(); viewModel.setLayoutMode(NotesLayoutMode.LIST) }
                        )
                    }

                    SettingsSubheader(stringResource(R.string.settings_card_style))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloCardStyle.entries.forEach { style ->
                            val labelRes = when (style) {
                                SiloCardStyle.ELEVATED -> R.string.card_style_elevated
                                SiloCardStyle.OUTLINED -> R.string.card_style_outlined
                                SiloCardStyle.MINIMAL -> R.string.card_style_minimal
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.cardStyle == style,
                                onClick = { tick(); viewModel.setCardStyle(style) }
                            )
                        }
                    }

                    SettingsSubheader(stringResource(R.string.settings_layout_density))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloLayoutDensity.entries.forEach { d ->
                            val labelRes = when (d) {
                                SiloLayoutDensity.COMPACT -> R.string.density_compact
                                SiloLayoutDensity.COMFORTABLE -> R.string.density_comfortable
                                SiloLayoutDensity.SPACIOUS -> R.string.density_spacious
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.layoutDensity == d,
                                onClick = { tick(); viewModel.setLayoutDensity(d) }
                            )
                        }
                    }

                    SettingsSubheader(stringResource(R.string.settings_nav_style))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        SiloNavBarStyle.entries.forEach { navStyle ->
                            val labelRes = when (navStyle) {
                                SiloNavBarStyle.FLOATING_PILL -> R.string.nav_style_floating
                                SiloNavBarStyle.DOCKED -> R.string.nav_style_docked
                                SiloNavBarStyle.COMPACT -> R.string.nav_style_compact
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = prefs.navBarStyle == navStyle,
                                onClick = { tick(); viewModel.setNavBarStyle(navStyle) }
                            )
                        }
                    }

                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_show_previews),
                        checked = prefs.showNotePreviews,
                        onCheckedChange = { tick(); viewModel.setShowNotePreviews(it) }
                    )
                }
            }

            // 5. Writing & Editor Preferences
            item(key = "__workspace__") {
                SettingsGroupCard(title = stringResource(R.string.settings_section_workspace)) {
                    val defaultFolderName = state.folders
                        .firstOrNull { it.id == prefs.defaultFolderId }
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

                    SettingsSubheader(stringResource(R.string.settings_default_template))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                    ) {
                        val activeTemplate = NoteTemplateId.fromKey(prefs.defaultTemplateId)
                        NoteTemplateId.entries.forEach { tpl ->
                            val labelRes = when (tpl) {
                                NoteTemplateId.BLANK -> R.string.template_blank
                                NoteTemplateId.MEETING -> R.string.template_meeting
                                NoteTemplateId.JOURNAL -> R.string.template_journal
                                NoteTemplateId.PROJECT -> R.string.template_project
                                NoteTemplateId.STUDY -> R.string.template_study
                                NoteTemplateId.CHECKLIST -> R.string.template_checklist
                            }
                            SiloFilterPill(
                                label = stringResource(labelRes),
                                selected = activeTemplate == tpl,
                                onClick = { tick(); viewModel.setDefaultTemplate(tpl) }
                            )
                        }
                    }

                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_show_word_count),
                        checked = prefs.showWordCount,
                        onCheckedChange = { tick(); viewModel.setShowWordCount(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_show_reading_time),
                        checked = prefs.showReadingTime,
                        onCheckedChange = { tick(); viewModel.setShowReadingTime(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_auto_continue_lists),
                        checked = prefs.autoContinueLists,
                        onCheckedChange = { tick(); viewModel.setAutoContinueLists(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_markdown_shortcuts),
                        checked = prefs.markdownShortcutsEnabled,
                        onCheckedChange = { tick(); viewModel.setMarkdownShortcutsEnabled(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_show_toolbar),
                        checked = prefs.showToolbarByDefault,
                        onCheckedChange = { tick(); viewModel.setShowToolbarByDefault(it) }
                    )
                    SettingsSwitchRow(
                        label = stringResource(R.string.settings_haptics),
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = { viewModel.setHapticsEnabled(it) }
                    )
                }
            }

            // 6. Local Backup & Data Ownership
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

            // 7. Storage & Trash Management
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

            // 8. About Silo 2.0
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
                            SiloLogoMark(size = 38.dp)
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
            selectedFolderId = prefs.defaultFolderId,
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
private fun LiveAppearancePreviewCard() {
    Surface(
        shape = SiloTheme.radius.lg,
        color = SiloTheme.colors.surface1,
        border = BorderStroke(1.dp, SiloTheme.colors.accent.copy(alpha = 0.35f)),
        shadowElevation = if (SiloTheme.cardStyle == SiloCardStyle.ELEVATED) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(SiloTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SiloTheme.colors.accent)
                )
                Text(
                    text = stringResource(R.string.settings_live_preview),
                    style = SiloTheme.typography.labelSmall,
                    color = SiloTheme.colors.accent
                )
            }
            Text(
                text = stringResource(R.string.settings_preview_title),
                style = SiloTheme.typography.heading2,
                color = SiloTheme.colors.textPrimary
            )
            Text(
                text = stringResource(R.string.settings_preview_body),
                style = SiloTheme.typography.bodyLarge,
                color = SiloTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun SettingsSubheader(text: String) {
    Text(
        text = text,
        style = SiloTheme.typography.labelMedium,
        color = SiloTheme.colors.textSecondary
    )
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
    textOnBg: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .siloPressableScale(pressedScale = 0.96f)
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
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Box(
                    modifier = Modifier
                        .size(width = 26.dp, height = 9.dp)
                        .clip(CircleShape)
                        .background(surface)
                        .border(0.5.dp, accent.copy(alpha = 0.45f), CircleShape)
                )
            }
            Text(
                text = label,
                style = SiloTheme.typography.labelSmall,
                color = textOnBg,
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
            .siloPressableScale()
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
