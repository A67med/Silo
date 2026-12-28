package app.silo.notes.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.silo.notes.R
import app.silo.notes.domain.model.BlockAlignment
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.ui.components.SiloIcons
import app.silo.notes.ui.components.rememberSiloHaptics
import app.silo.notes.ui.theme.LocalSiloReducedMotion
import app.silo.notes.ui.theme.SiloMotion
import app.silo.notes.ui.theme.SiloTheme

private enum class ToolbarTray {
    NONE,
    BLOCK_STYLE,
    INSERT_BLOCK
}

@Composable
fun EditorFormattingToolbar(
    focusedBlockType: BlockType?,
    focusedAlignment: BlockAlignment,
    activeStyles: Set<InlineStyle>,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onChangeBlockType: (BlockType) -> Unit,
    onChangeAlignment: (BlockAlignment) -> Unit,
    onToggleInlineStyle: (InlineStyle) -> Unit,
    onInsertLinkClick: () -> Unit,
    onInsertBlock: (BlockType) -> Unit,
    onPickImage: () -> Unit,
    onMoveBlockUp: () -> Unit,
    onMoveBlockDown: () -> Unit,
    onDeleteBlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    var openTray by remember { mutableStateOf(ToolbarTray.NONE) }
    val tick = rememberSiloHaptics()
    val reducedMotion = LocalSiloReducedMotion.current
    val canFormatText = focusedBlockType != null && focusedBlockType.isTextual

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding(),
        color = SiloTheme.colors.surface2,
        tonalElevation = SiloTheme.elevation.raised
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = SiloTheme.colors.borderSubtle, thickness = 1.dp)

            AnimatedVisibility(
                visible = openTray == ToolbarTray.BLOCK_STYLE,
                enter = expandVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = SiloTheme.spacing.md, vertical = SiloTheme.spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val textTypes = listOf(
                        BlockType.BODY,
                        BlockType.HEADING_1,
                        BlockType.HEADING_2,
                        BlockType.HEADING_3,
                        BlockType.CHECKLIST,
                        BlockType.BULLET_LIST,
                        BlockType.NUMBERED_LIST,
                        BlockType.QUOTE,
                        BlockType.CALLOUT,
                        BlockType.CODE_BLOCK,
                        BlockType.CAPTION
                    )
                    textTypes.forEach { type ->
                        val selected = focusedBlockType == type
                        BlockTrayChip(
                            label = stringResource(SiloIcons.labelResForBlockType(type)),
                            icon = SiloIcons.forBlockType(type),
                            selected = selected,
                            onClick = {
                                tick()
                                onChangeBlockType(type)
                                openTray = ToolbarTray.NONE
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = openTray == ToolbarTray.INSERT_BLOCK,
                enter = expandVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeIn(),
                exit = shrinkVertically(SiloMotion.smoothSpring(reducedMotion)) + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = SiloTheme.spacing.md, vertical = SiloTheme.spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(SiloTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val insertTypes = listOf(
                        BlockType.BODY,
                        BlockType.HEADING_1,
                        BlockType.HEADING_2,
                        BlockType.CHECKLIST,
                        BlockType.BULLET_LIST,
                        BlockType.NUMBERED_LIST,
                        BlockType.QUOTE,
                        BlockType.CALLOUT,
                        BlockType.CODE_BLOCK,
                        BlockType.DIVIDER
                    )
                    insertTypes.forEach { type ->
                        BlockTrayChip(
                            label = stringResource(SiloIcons.labelResForBlockType(type)),
                            icon = SiloIcons.forBlockType(type),
                            selected = false,
                            onClick = {
                                tick()
                                onInsertBlock(type)
                                openTray = ToolbarTray.NONE
                            }
                        )
                    }
                    BlockTrayChip(
                        label = stringResource(R.string.block_image),
                        icon = Icons.Outlined.Image,
                        selected = false,
                        onClick = {
                            tick()
                            openTray = ToolbarTray.NONE
                            onPickImage()
                        }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = SiloTheme.spacing.sm, vertical = SiloTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Undo / Redo
                IconButton(onClick = { tick(); onUndo() }, enabled = canUndo) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = stringResource(R.string.editor_undo),
                        tint = if (canUndo) SiloTheme.colors.textPrimary else SiloTheme.colors.textMuted,
                        modifier = Modifier.size(SiloTheme.iconSizes.md)
                    )
                }
                IconButton(onClick = { tick(); onRedo() }, enabled = canRedo) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Redo,
                        contentDescription = stringResource(R.string.editor_redo),
                        tint = if (canRedo) SiloTheme.colors.textPrimary else SiloTheme.colors.textMuted,
                        modifier = Modifier.size(SiloTheme.iconSizes.md)
                    )
                }

                ToolbarDivider()

                // Block type selector pill
                val currentType = focusedBlockType ?: BlockType.BODY
                Surface(
                    modifier = Modifier
                        .clip(SiloTheme.radius.pill)
                        .clickable {
                            tick()
                            openTray = if (openTray == ToolbarTray.BLOCK_STYLE) ToolbarTray.NONE else ToolbarTray.BLOCK_STYLE
                        },
                    shape = SiloTheme.radius.pill,
                    color = if (openTray == ToolbarTray.BLOCK_STYLE) SiloTheme.colors.accentContainer else SiloTheme.colors.surface3,
                    border = BorderStroke(1.dp, SiloTheme.colors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = SiloIcons.forBlockType(currentType),
                            contentDescription = null,
                            tint = SiloTheme.colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(SiloIcons.labelResForBlockType(currentType)),
                            style = SiloTheme.typography.labelMedium,
                            color = SiloTheme.colors.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Outlined.UnfoldMore,
                            contentDescription = stringResource(R.string.editor_block_style),
                            tint = SiloTheme.colors.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Insert menu + Quick Checklist + Quick Image
                ToolbarToggleButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.editor_insert_block),
                    active = openTray == ToolbarTray.INSERT_BLOCK,
                    enabled = true,
                    onClick = {
                        tick()
                        openTray = if (openTray == ToolbarTray.INSERT_BLOCK) ToolbarTray.NONE else ToolbarTray.INSERT_BLOCK
                    }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.CheckBox,
                    contentDescription = stringResource(R.string.block_checklist),
                    active = focusedBlockType == BlockType.CHECKLIST,
                    enabled = true,
                    onClick = {
                        tick()
                        if (focusedBlockType == BlockType.CHECKLIST) {
                            onChangeBlockType(BlockType.BODY)
                        } else if (focusedBlockType != null && focusedBlockType.isTextual) {
                            onChangeBlockType(BlockType.CHECKLIST)
                        } else {
                            onInsertBlock(BlockType.CHECKLIST)
                        }
                    }
                )
                IconButton(onClick = { tick(); onPickImage() }) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = stringResource(R.string.block_image),
                        tint = SiloTheme.colors.textPrimary,
                        modifier = Modifier.size(SiloTheme.iconSizes.md)
                    )
                }

                ToolbarDivider()

                // Inline styles — works BOTH on selection AND as active typing mode when collapsed!
                ToolbarToggleButton(
                    icon = Icons.Outlined.FormatBold,
                    contentDescription = stringResource(R.string.format_bold),
                    active = InlineStyle.BOLD in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onToggleInlineStyle(InlineStyle.BOLD) }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.FormatItalic,
                    contentDescription = stringResource(R.string.format_italic),
                    active = InlineStyle.ITALIC in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onToggleInlineStyle(InlineStyle.ITALIC) }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.FormatUnderlined,
                    contentDescription = stringResource(R.string.format_underline),
                    active = InlineStyle.UNDERLINE in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onToggleInlineStyle(InlineStyle.UNDERLINE) }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.FormatStrikethrough,
                    contentDescription = stringResource(R.string.format_strikethrough),
                    active = InlineStyle.STRIKETHROUGH in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onToggleInlineStyle(InlineStyle.STRIKETHROUGH) }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.BorderColor,
                    contentDescription = stringResource(R.string.format_highlight),
                    active = InlineStyle.HIGHLIGHT in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onToggleInlineStyle(InlineStyle.HIGHLIGHT) }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.Code,
                    contentDescription = stringResource(R.string.format_code),
                    active = InlineStyle.CODE in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onToggleInlineStyle(InlineStyle.CODE) }
                )
                ToolbarToggleButton(
                    icon = Icons.Outlined.Link,
                    contentDescription = stringResource(R.string.format_link),
                    active = InlineStyle.LINK in activeStyles,
                    enabled = canFormatText,
                    onClick = { tick(); onInsertLinkClick() }
                )

                ToolbarDivider()

                // Paragraph alignment cycle (Start / Center / End)
                val nextAlign = when (focusedAlignment) {
                    BlockAlignment.START -> BlockAlignment.CENTER
                    BlockAlignment.CENTER -> BlockAlignment.END
                    BlockAlignment.END -> BlockAlignment.START
                }
                val alignIcon = when (focusedAlignment) {
                    BlockAlignment.START -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                    BlockAlignment.CENTER -> Icons.Outlined.FormatAlignCenter
                    BlockAlignment.END -> Icons.AutoMirrored.Outlined.FormatAlignRight
                }
                ToolbarToggleButton(
                    icon = alignIcon,
                    contentDescription = stringResource(R.string.editor_alignment),
                    active = focusedAlignment != BlockAlignment.START,
                    enabled = focusedBlockType != null,
                    onClick = { tick(); onChangeAlignment(nextAlign) }
                )

                ToolbarDivider()

                // Block reordering & deletion
                IconButton(
                    onClick = { tick(); onMoveBlockUp() },
                    enabled = focusedBlockType != null
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = stringResource(R.string.editor_move_up),
                        tint = if (focusedBlockType != null) SiloTheme.colors.textPrimary else SiloTheme.colors.textMuted,
                        modifier = Modifier.size(SiloTheme.iconSizes.sm)
                    )
                }
                IconButton(
                    onClick = { tick(); onMoveBlockDown() },
                    enabled = focusedBlockType != null
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowDownward,
                        contentDescription = stringResource(R.string.editor_move_down),
                        tint = if (focusedBlockType != null) SiloTheme.colors.textPrimary else SiloTheme.colors.textMuted,
                        modifier = Modifier.size(SiloTheme.iconSizes.sm)
                    )
                }
                IconButton(
                    onClick = { tick(); onDeleteBlock() },
                    enabled = focusedBlockType != null
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.editor_delete_block),
                        tint = if (focusedBlockType != null) SiloTheme.colors.danger else SiloTheme.colors.textMuted,
                        modifier = Modifier.size(SiloTheme.iconSizes.sm)
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val reducedMotion = LocalSiloReducedMotion.current
    val bg by animateColorAsState(
        targetValue = if (active) SiloTheme.colors.accentContainer else SiloTheme.colors.surface2,
        animationSpec = SiloMotion.snappySpring(reducedMotion),
        label = "ToolbarBtnBg"
    )
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(SiloTheme.radius.sm)
            .clickable(enabled = enabled, onClick = onClick),
        color = bg,
        shape = SiloTheme.radius.sm
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    active -> SiloTheme.colors.accent
                    enabled -> SiloTheme.colors.textPrimary
                    else -> SiloTheme.colors.textMuted
                },
                modifier = Modifier.size(SiloTheme.iconSizes.md)
            )
        }
    }
}

@Composable
private fun BlockTrayChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(SiloTheme.radius.sm)
            .clickable(onClick = onClick),
        shape = SiloTheme.radius.sm,
        color = if (selected) SiloTheme.colors.accentContainer else SiloTheme.colors.surface3,
        border = BorderStroke(
            1.dp,
            if (selected) SiloTheme.colors.accent else SiloTheme.colors.borderSubtle
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) SiloTheme.colors.accent else SiloTheme.colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = SiloTheme.typography.labelMedium,
                color = SiloTheme.colors.textPrimary
            )
        }
    }
}

@Composable
private fun ToolbarDivider() {
    VerticalDivider(
        modifier = Modifier
            .height(22.dp)
            .padding(horizontal = 4.dp)
            .width(1.dp),
        color = SiloTheme.colors.borderSubtle
    )
}
