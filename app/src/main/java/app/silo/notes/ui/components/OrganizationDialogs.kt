package app.silo.notes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.core.FolderHierarchyValidator
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.FolderDeleteStrategy
import app.silo.notes.domain.model.Tag
import app.silo.notes.ui.theme.AccentSwatch
import app.silo.notes.ui.theme.FolderIconKey
import app.silo.notes.ui.theme.SiloTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToFolderSheet(
    folders: List<Folder>,
    selectedFolderId: String?,
    onSelectFolder: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val tree = remember(folders) {
        FolderHierarchyValidator.buildFlattenedTree(folders, emptyMap())
    }
    val isDark = SiloTheme.mode.isDark

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SiloTheme.colors.surface3,
        contentColor = SiloTheme.colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = SiloTheme.spacing.lg, vertical = SiloTheme.spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.action_move_folder),
                style = SiloTheme.typography.heading3,
                color = SiloTheme.colors.textPrimary,
                modifier = Modifier.padding(bottom = SiloTheme.spacing.md)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
            ) {
                item(key = "__unfiled__") {
                    FolderPickerRow(
                        label = stringResource(R.string.editor_no_folder),
                        icon = Icons.Outlined.FolderOff,
                        tint = SiloTheme.colors.textSecondary,
                        depth = 0,
                        isSelected = selectedFolderId == null,
                        onClick = {
                            onSelectFolder(null)
                            onDismiss()
                        }
                    )
                }

                items(tree, key = { it.folder.id }) { node ->
                    val swatch = AccentSwatch.fromKey(node.folder.colorKey).resolve(isDark)
                    FolderPickerRow(
                        label = node.folder.name,
                        icon = SiloIcons.forFolder(node.folder.iconKey),
                        tint = swatch,
                        depth = node.depth,
                        isSelected = selectedFolderId == node.folder.id,
                        onClick = {
                            onSelectFolder(node.folder.id)
                            onDismiss()
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(SiloTheme.spacing.md))
        }
    }
}

@Composable
private fun FolderPickerRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    depth: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SiloTheme.radius.sm)
            .clickable(onClick = onClick),
        color = if (isSelected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface2,
        shape = SiloTheme.radius.sm
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = SiloTheme.spacing.md + (depth * 18).dp,
                    end = SiloTheme.spacing.md,
                    top = SiloTheme.spacing.md,
                    bottom = SiloTheme.spacing.md
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(SiloTheme.iconSizes.md)
            )
            Text(
                text = label,
                style = SiloTheme.typography.bodyLarge,
                color = SiloTheme.colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = SiloTheme.colors.accent,
                    modifier = Modifier.size(SiloTheme.iconSizes.sm)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteTagsSheet(
    allTags: List<Tag>,
    assignedTagIds: Set<String>,
    onToggleTag: (String) -> Unit,
    onCreateTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newTagName by remember { mutableStateOf("") }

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
                text = stringResource(R.string.tags_manage),
                style = SiloTheme.typography.heading3,
                color = SiloTheme.colors.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
            ) {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    placeholder = { Text(stringResource(R.string.tags_new_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val trimmed = newTagName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateTag(trimmed)
                            newTagName = ""
                        }
                    },
                    enabled = newTagName.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.tags_create),
                        tint = if (newTagName.isNotBlank()) SiloTheme.colors.accent else SiloTheme.colors.textMuted
                    )
                }
            }

            if (allTags.isEmpty()) {
                Text(
                    text = stringResource(R.string.tags_empty),
                    style = SiloTheme.typography.bodyMedium,
                    color = SiloTheme.colors.textSecondary
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    allTags.forEach { tag ->
                        val selected = tag.id in assignedTagIds
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleTag(tag.id) },
                            label = { Text("#${tag.name}") },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                {
                                    Icon(
                                        imageVector = Icons.Outlined.Tag,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(SiloTheme.spacing.sm))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderEditorDialog(
    existingFolder: Folder?,
    allFolders: List<Folder>,
    initialParentId: String? = null,
    onConfirm: (name: String, parentId: String?, colorKey: String, iconKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(existingFolder) { mutableStateOf(existingFolder?.name.orEmpty()) }
    var parentId by remember(existingFolder, initialParentId) {
        mutableStateOf(existingFolder?.parentId ?: initialParentId)
    }
    var colorKey by remember(existingFolder) { mutableStateOf(existingFolder?.colorKey ?: AccentSwatch.SAGE.key) }
    var iconKey by remember(existingFolder) { mutableStateOf(existingFolder?.iconKey ?: FolderIconKey.FOLDER.key) }

    val parentMap = remember(allFolders) { allFolders.associate { it.id to it.parentId } }
    val validParents = remember(allFolders, existingFolder, parentMap) {
        allFolders.filter { candidate ->
            existingFolder == null || FolderHierarchyValidator.canAssignParent(
                folderId = existingFolder.id,
                candidateParentId = candidate.id,
                parentByFolderId = parentMap
            )
        }
    }
    val isDark = SiloTheme.mode.isDark

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SiloTheme.colors.surface3,
        title = {
            Text(
                text = stringResource(if (existingFolder == null) R.string.folders_new else R.string.folders_edit),
                style = SiloTheme.typography.heading3
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.md)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.folders_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Parent folder selection
                Text(
                    text = stringResource(R.string.folders_parent_label),
                    style = SiloTheme.typography.labelMedium,
                    color = SiloTheme.colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                ) {
                    FilterChip(
                        selected = parentId == null,
                        onClick = { parentId = null },
                        label = { Text(stringResource(R.string.folders_parent_none)) }
                    )
                    validParents.forEach { candidate ->
                        FilterChip(
                            selected = parentId == candidate.id,
                            onClick = { parentId = candidate.id },
                            label = { Text(candidate.name) }
                        )
                    }
                }

                // Accent swatches
                Text(
                    text = stringResource(R.string.folders_color_label),
                    style = SiloTheme.typography.labelMedium,
                    color = SiloTheme.colors.textSecondary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AccentSwatch.entries.forEach { swatch ->
                        val resolved = swatch.resolve(isDark)
                        val selected = colorKey == swatch.key
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(resolved)
                                .then(
                                    if (selected) Modifier.border(2.dp, SiloTheme.colors.textPrimary, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorKey = swatch.key },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = SiloTheme.colors.background,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Folder icon presets
                Text(
                    text = stringResource(R.string.folders_icon_label),
                    style = SiloTheme.typography.labelMedium,
                    color = SiloTheme.colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)
                ) {
                    FolderIconKey.entries.forEach { preset ->
                        val selected = iconKey == preset.key
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(SiloTheme.radius.sm)
                                .clickable { iconKey = preset.key },
                            shape = SiloTheme.radius.sm,
                            color = if (selected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface2,
                            border = BorderStroke(
                                1.dp,
                                if (selected) SiloTheme.colors.accent else SiloTheme.colors.borderSubtle
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = SiloIcons.forFolder(preset.key),
                                    contentDescription = preset.key,
                                    tint = AccentSwatch.fromKey(colorKey).resolve(isDark),
                                    modifier = Modifier.size(SiloTheme.iconSizes.md)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), parentId, colorKey, iconKey) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiloTheme.colors.accent,
                    contentColor = SiloTheme.colors.onAccent
                )
            ) {
                Text(stringResource(if (existingFolder == null) R.string.action_create else R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun DeleteFolderDialog(
    folder: Folder,
    otherFolders: List<Folder>,
    onConfirm: (strategy: FolderDeleteStrategy, targetFolderId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val hasParent = folder.parentId != null
    var strategy by remember(hasParent) {
        mutableStateOf(
            if (hasParent) FolderDeleteStrategy.MOVE_TO_PARENT
            else FolderDeleteStrategy.MOVE_TO_UNFILED
        )
    }
    var targetFolderId by remember(otherFolders) {
        mutableStateOf(otherFolders.firstOrNull()?.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SiloTheme.colors.surface3,
        title = {
            Text(
                text = stringResource(R.string.folders_delete_title, folder.name),
                style = SiloTheme.typography.heading3
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm)) {
                Text(
                    text = stringResource(R.string.folders_delete_body),
                    style = SiloTheme.typography.bodyMedium,
                    color = SiloTheme.colors.textSecondary
                )

                if (hasParent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { strategy = FolderDeleteStrategy.MOVE_TO_PARENT }
                    ) {
                        RadioButton(
                            selected = strategy == FolderDeleteStrategy.MOVE_TO_PARENT,
                            onClick = { strategy = FolderDeleteStrategy.MOVE_TO_PARENT }
                        )
                        Text(stringResource(R.string.folders_delete_move_parent))
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { strategy = FolderDeleteStrategy.MOVE_TO_UNFILED }
                ) {
                    RadioButton(
                        selected = strategy == FolderDeleteStrategy.MOVE_TO_UNFILED,
                        onClick = { strategy = FolderDeleteStrategy.MOVE_TO_UNFILED }
                    )
                    Text(stringResource(R.string.folders_delete_move_unfiled))
                }

                if (otherFolders.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { strategy = FolderDeleteStrategy.MOVE_TO_FOLDER }
                    ) {
                        RadioButton(
                            selected = strategy == FolderDeleteStrategy.MOVE_TO_FOLDER,
                            onClick = { strategy = FolderDeleteStrategy.MOVE_TO_FOLDER }
                        )
                        Text(stringResource(R.string.folders_delete_move_other))
                    }

                    if (strategy == FolderDeleteStrategy.MOVE_TO_FOLDER) {
                        Column(
                            modifier = Modifier.padding(start = SiloTheme.spacing.xl),
                            verticalArrangement = Arrangement.spacedBy(SiloTheme.spacing.xs)
                        ) {
                            otherFolders.take(6).forEach { candidate ->
                                FilterChip(
                                    selected = targetFolderId == candidate.id,
                                    onClick = { targetFolderId = candidate.id },
                                    label = { Text(candidate.name) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(strategy, targetFolderId) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiloTheme.colors.danger,
                    contentColor = SiloTheme.colors.onDanger
                )
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SiloTheme.colors.surface3,
        title = {
            Text(text = title, style = SiloTheme.typography.heading3)
        },
        text = {
            Text(
                text = body,
                style = SiloTheme.typography.bodyMedium,
                color = SiloTheme.colors.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiloTheme.colors.danger,
                    contentColor = SiloTheme.colors.onDanger
                )
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
