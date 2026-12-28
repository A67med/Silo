package app.silo.notes.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import app.silo.notes.R
import app.silo.notes.domain.model.BlockType
import app.silo.notes.ui.theme.FolderIconKey

object SiloIcons {
    fun forFolder(key: String?): ImageVector = when (FolderIconKey.fromKey(key)) {
        FolderIconKey.FOLDER -> Icons.Outlined.Folder
        FolderIconKey.ARCHIVE_BOX -> Icons.Outlined.Inventory2
        FolderIconKey.BOOKMARK -> Icons.Outlined.BookmarkBorder
        FolderIconKey.BRIEFCASE -> Icons.Outlined.WorkOutline
        FolderIconKey.CODE -> Icons.Outlined.Code
        FolderIconKey.COMPASS -> Icons.Outlined.Explore
        FolderIconKey.JOURNAL -> Icons.AutoMirrored.Outlined.MenuBook
        FolderIconKey.LEAF -> Icons.Outlined.Spa
    }

    fun forBlockType(type: BlockType): ImageVector = when (type) {
        BlockType.HEADING_1,
        BlockType.HEADING_2,
        BlockType.HEADING_3 -> Icons.Outlined.Title
        BlockType.BODY -> Icons.AutoMirrored.Outlined.Notes
        BlockType.CAPTION -> Icons.Outlined.TextFields
        BlockType.CHECKLIST -> Icons.Outlined.CheckBox
        BlockType.BULLET_LIST -> Icons.AutoMirrored.Outlined.FormatListBulleted
        BlockType.NUMBERED_LIST -> Icons.Outlined.FormatListNumbered
        BlockType.QUOTE -> Icons.Outlined.FormatQuote
        BlockType.CALLOUT -> Icons.Outlined.Lightbulb
        BlockType.CODE_BLOCK -> Icons.Outlined.Terminal
        BlockType.DIVIDER -> Icons.Outlined.HorizontalRule
        BlockType.IMAGE -> Icons.Outlined.Image
    }

    fun labelResForBlockType(type: BlockType): Int = when (type) {
        BlockType.BODY -> R.string.block_body
        BlockType.HEADING_1 -> R.string.block_h1
        BlockType.HEADING_2 -> R.string.block_h2
        BlockType.HEADING_3 -> R.string.block_h3
        BlockType.CAPTION -> R.string.block_caption
        BlockType.CHECKLIST -> R.string.block_checklist
        BlockType.BULLET_LIST -> R.string.block_bullet
        BlockType.NUMBERED_LIST -> R.string.block_numbered
        BlockType.QUOTE -> R.string.block_quote
        BlockType.CALLOUT -> R.string.block_callout
        BlockType.CODE_BLOCK -> R.string.block_code_block
        BlockType.DIVIDER -> R.string.block_divider
        BlockType.IMAGE -> R.string.block_image
    }
}
