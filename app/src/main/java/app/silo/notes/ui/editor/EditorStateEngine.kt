package app.silo.notes.ui.editor

import app.silo.notes.domain.model.BlockAlignment
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.ImageLayoutConfig
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.InlineSpanOps
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.domain.model.NoteBlock
import java.util.UUID

data class EditableBlockState(
    val id: String,
    val type: BlockType,
    val text: String = "",
    val spans: List<InlineSpan> = emptyList(),
    val isChecked: Boolean = false,
    val attachmentId: String? = null,
    val alignment: BlockAlignment = BlockAlignment.START,
    val imageLayout: ImageLayoutConfig = ImageLayoutConfig()
) {
    fun toDomain(noteId: String, position: Int): NoteBlock = NoteBlock(
        id = id,
        noteId = noteId,
        type = type,
        position = position,
        text = text,
        spans = InlineSpanOps.normalize(spans, text.length),
        isChecked = isChecked,
        attachmentId = attachmentId,
        alignment = alignment,
        imageLayout = imageLayout.normalized()
    )

    companion object {
        fun fromDomain(block: NoteBlock): EditableBlockState = EditableBlockState(
            id = block.id,
            type = block.type,
            text = block.text,
            spans = InlineSpanOps.normalize(block.spans, block.text.length),
            isChecked = block.isChecked,
            attachmentId = block.attachmentId,
            alignment = block.alignment,
            imageLayout = block.imageLayout.normalized()
        )
    }
}

data class EditorDocumentSnapshot(
    val title: String = "",
    val blocks: List<EditableBlockState> = listOf(
        EditableBlockState(id = UUID.randomUUID().toString(), type = BlockType.BODY)
    ),
    val focusedBlockId: String? = null,
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val focusRequestToken: Long = 0L,
    /**
     * Incremented ONLY when an external or structural change alters text/selection outside of
     * normal IME typing (e.g. undo, redo, split, merge, markdown shortcut, initial load).
     * UI text fields observe this token so active Arabic/Latin IME composition is never clobbered.
     */
    val externalSyncRevision: Long = 0L,
    val pendingTypingStyles: Set<InlineStyle> = emptySet()
) {
    val focusedBlock: EditableBlockState?
        get() = focusedBlockId?.let { id -> blocks.firstOrNull { it.id == id } }
}

data class MutationOutcome(
    val snapshot: EditorDocumentSnapshot,
    val isStructural: Boolean
)

/**
 * Pure, deterministic state reducer for Silo 2.0's rich block-based editor.
 */
object EditorStateReducer {

    fun updateTitle(snapshot: EditorDocumentSnapshot, newTitle: String): EditorDocumentSnapshot =
        snapshot.copy(title = newTitle.replace("\n", " "))

    fun updateFocusAndSelection(
        snapshot: EditorDocumentSnapshot,
        blockId: String?,
        selStart: Int,
        selEnd: Int
    ): EditorDocumentSnapshot {
        val block = blockId?.let { id -> snapshot.blocks.firstOrNull { it.id == id } }
        val maxLen = block?.text?.length ?: 0
        val movedToDifferentBlock = blockId != snapshot.focusedBlockId
        val clampedStart = selStart.coerceIn(0, maxLen)
        val clampedEnd = selEnd.coerceIn(0, maxLen)
        val nextPending = if (movedToDifferentBlock) emptySet() else snapshot.pendingTypingStyles
        return snapshot.copy(
            focusedBlockId = blockId,
            selectionStart = clampedStart,
            selectionEnd = clampedEnd,
            pendingTypingStyles = nextPending
        )
    }

    /**
     * Handles text edits, live Markdown shortcuts, Enter splits, empty-list exits, multiline code
     * blocks, and multi-line clipboard pastes inside [blockId].
     */
    fun applyTextChange(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        newText: String,
        newSelStart: Int,
        newSelEnd: Int,
        autoContinueLists: Boolean = true,
        markdownShortcutsEnabled: Boolean = true,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): MutationOutcome {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return MutationOutcome(snapshot, isStructural = false)
        val current = snapshot.blocks[index]

        // Image caption edits stay single-line inside the caption field
        if (current.type == BlockType.IMAGE) {
            val sanitized = newText.replace("\n", " ")
            val updatedBlocks = snapshot.blocks.toMutableList()
            updatedBlocks[index] = current.copy(text = sanitized, spans = emptyList())
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updatedBlocks,
                    focusedBlockId = blockId,
                    selectionStart = newSelStart.coerceIn(0, sanitized.length),
                    selectionEnd = newSelEnd.coerceIn(0, sanitized.length)
                ),
                isStructural = false
            )
        }

        // Code blocks keep newlines internally without splitting into separate blocks
        if (current.type.allowsMultilineInsideBlock) {
            val normalized = newText.replace("\r\n", "\n")
            val updatedBlocks = snapshot.blocks.toMutableList()
            updatedBlocks[index] = current.copy(text = normalized, spans = emptyList())
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updatedBlocks,
                    focusedBlockId = blockId,
                    selectionStart = newSelStart.coerceIn(0, normalized.length),
                    selectionEnd = newSelEnd.coerceIn(0, normalized.length)
                ),
                isStructural = false
            )
        }

        // Markdown live prefix shortcuts on BODY blocks (e.g., "# ", "- ", "[] ", "> ", "```")
        if (markdownShortcutsEnabled && current.type == BlockType.BODY && !newText.contains('\n')) {
            val shortcutMatch = matchMarkdownShortcut(newText)
            if (shortcutMatch != null && newText.length > current.text.length) {
                val (targetType, remainderText, checked) = shortcutMatch
                val updatedBlocks = snapshot.blocks.toMutableList()
                if (targetType == BlockType.DIVIDER) {
                    updatedBlocks[index] = current.copy(
                        type = BlockType.DIVIDER,
                        text = "",
                        spans = emptyList(),
                        isChecked = false
                    )
                    val trailingId = idGenerator()
                    updatedBlocks.add(index + 1, EditableBlockState(id = trailingId, type = BlockType.BODY))
                    return MutationOutcome(
                        snapshot = snapshot.copy(
                            blocks = updatedBlocks,
                            focusedBlockId = trailingId,
                            selectionStart = 0,
                            selectionEnd = 0,
                            focusRequestToken = snapshot.focusRequestToken + 1,
                            externalSyncRevision = snapshot.externalSyncRevision + 1,
                            pendingTypingStyles = emptySet()
                        ),
                        isStructural = true
                    )
                }
                updatedBlocks[index] = current.copy(
                    type = targetType,
                    text = remainderText,
                    spans = emptyList(),
                    isChecked = checked
                )
                return MutationOutcome(
                    snapshot = snapshot.copy(
                        blocks = updatedBlocks,
                        focusedBlockId = blockId,
                        selectionStart = remainderText.length,
                        selectionEnd = remainderText.length,
                        focusRequestToken = snapshot.focusRequestToken + 1,
                        externalSyncRevision = snapshot.externalSyncRevision + 1,
                        pendingTypingStyles = emptySet()
                    ),
                    isStructural = true
                )
            }
        }

        if (!newText.contains('\n')) {
            val updatedSpans = InlineSpanOps.adjustForTextEdit(
                spans = current.spans,
                oldText = current.text,
                newText = newText,
                pendingTypingStyles = snapshot.pendingTypingStyles
            )
            val updatedBlocks = snapshot.blocks.toMutableList()
            updatedBlocks[index] = current.copy(text = newText, spans = updatedSpans)
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updatedBlocks,
                    focusedBlockId = blockId,
                    selectionStart = newSelStart.coerceIn(0, newText.length),
                    selectionEnd = newSelEnd.coerceIn(0, newText.length)
                ),
                isStructural = false
            )
        }

        val normalizedNewlines = newText.replace("\r\n", "\n")
        val segments = normalizedNewlines.split('\n')

        // Single Enter key press
        if (segments.size == 2 && current.text.length + 1 >= normalizedNewlines.length) {
            // Pressing Enter on an empty list item, quote, or callout exits back to Body
            if (current.text.isEmpty() && (current.type.isListLike || current.type == BlockType.QUOTE || current.type == BlockType.CALLOUT)) {
                val updatedBlocks = snapshot.blocks.toMutableList()
                updatedBlocks[index] = current.copy(
                    type = BlockType.BODY,
                    text = "",
                    spans = emptyList(),
                    isChecked = false
                )
                return MutationOutcome(
                    snapshot = snapshot.copy(
                        blocks = updatedBlocks,
                        focusedBlockId = current.id,
                        selectionStart = 0,
                        selectionEnd = 0,
                        focusRequestToken = snapshot.focusRequestToken + 1,
                        externalSyncRevision = snapshot.externalSyncRevision + 1,
                        pendingTypingStyles = emptySet()
                    ),
                    isStructural = true
                )
            }

            val splitOffset = segments[0].length
            val adjustedSpans = InlineSpanOps.adjustForTextEdit(current.spans, current.text, normalizedNewlines)
            val beforeSpans = adjustedSpans.mapNotNull { span ->
                if (span.start < splitOffset) {
                    span.copy(start = span.start, end = minOf(span.end, splitOffset))
                } else null
            }
            val afterSpans = adjustedSpans.mapNotNull { span ->
                if (span.end > splitOffset + 1) {
                    span.copy(
                        start = maxOf(0, span.start - (splitOffset + 1)),
                        end = span.end - (splitOffset + 1)
                    )
                } else null
            }

            val nextType = when {
                current.type.isListLike && autoContinueLists -> current.type
                else -> BlockType.BODY
            }
            val nextId = idGenerator()
            val firstUpdated = current.copy(
                text = segments[0],
                spans = InlineSpanOps.normalize(beforeSpans, segments[0].length)
            )
            val secondCreated = EditableBlockState(
                id = nextId,
                type = nextType,
                text = segments[1],
                spans = InlineSpanOps.normalize(afterSpans, segments[1].length),
                isChecked = false,
                alignment = current.alignment
            )

            val updatedBlocks = snapshot.blocks.toMutableList()
            updatedBlocks[index] = firstUpdated
            updatedBlocks.add(index + 1, secondCreated)
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updatedBlocks,
                    focusedBlockId = nextId,
                    selectionStart = 0,
                    selectionEnd = 0,
                    focusRequestToken = snapshot.focusRequestToken + 1,
                    externalSyncRevision = snapshot.externalSyncRevision + 1,
                    pendingTypingStyles = emptySet()
                ),
                isStructural = true
            )
        }

        // Multi-line paste: convert pasted lines into structured blocks naturally
        val updatedBlocks = snapshot.blocks.toMutableList()
        val firstSegment = segments.first()
        updatedBlocks[index] = current.copy(
            text = firstSegment,
            spans = InlineSpanOps.normalize(current.spans, firstSegment.length)
        )

        var insertPos = index + 1
        var lastFocusedId = current.id
        var lastCursor = firstSegment.length

        for (i in 1 until segments.size) {
            val rawLine = segments[i]
            val parsed = parsePastedLine(
                line = rawLine,
                fallbackType = if (current.type.isListLike && autoContinueLists) current.type else BlockType.BODY,
                idGenerator = idGenerator
            )
            updatedBlocks.add(insertPos, parsed)
            insertPos++
            if (parsed.type.isTextual) {
                lastFocusedId = parsed.id
                lastCursor = parsed.text.length
            }
        }

        return MutationOutcome(
            snapshot = snapshot.copy(
                blocks = updatedBlocks,
                focusedBlockId = lastFocusedId,
                selectionStart = lastCursor,
                selectionEnd = lastCursor,
                focusRequestToken = snapshot.focusRequestToken + 1,
                externalSyncRevision = snapshot.externalSyncRevision + 1,
                pendingTypingStyles = emptySet()
            ),
            isStructural = true
        )
    }

    private fun matchMarkdownShortcut(text: String): Triple<BlockType, String, Boolean>? = when {
        text == "# " -> Triple(BlockType.HEADING_1, "", false)
        text == "## " -> Triple(BlockType.HEADING_2, "", false)
        text == "### " -> Triple(BlockType.HEADING_3, "", false)
        text == "- " || text == "* " -> Triple(BlockType.BULLET_LIST, "", false)
        text == "1. " -> Triple(BlockType.NUMBERED_LIST, "", false)
        text == "[] " || text == "[ ] " -> Triple(BlockType.CHECKLIST, "", false)
        text.equals("[x] ", ignoreCase = true) -> Triple(BlockType.CHECKLIST, "", true)
        text == "> " -> Triple(BlockType.QUOTE, "", false)
        text == "! " -> Triple(BlockType.CALLOUT, "", false)
        text == "```" -> Triple(BlockType.CODE_BLOCK, "", false)
        text == "---" -> Triple(BlockType.DIVIDER, "", false)
        else -> null
    }

    private fun parsePastedLine(
        line: String,
        fallbackType: BlockType,
        idGenerator: () -> String
    ): EditableBlockState {
        val trimmed = line.trimStart()
        return when {
            trimmed == "---" || trimmed == "***" ->
                EditableBlockState(id = idGenerator(), type = BlockType.DIVIDER)
            trimmed.startsWith("- [x] ", ignoreCase = true) ->
                EditableBlockState(id = idGenerator(), type = BlockType.CHECKLIST, text = trimmed.drop(6), isChecked = true)
            trimmed.startsWith("- [ ] ") ->
                EditableBlockState(id = idGenerator(), type = BlockType.CHECKLIST, text = trimmed.drop(6), isChecked = false)
            trimmed.startsWith("### ") ->
                EditableBlockState(id = idGenerator(), type = BlockType.HEADING_3, text = trimmed.drop(4))
            trimmed.startsWith("## ") ->
                EditableBlockState(id = idGenerator(), type = BlockType.HEADING_2, text = trimmed.drop(3))
            trimmed.startsWith("# ") ->
                EditableBlockState(id = idGenerator(), type = BlockType.HEADING_1, text = trimmed.drop(2))
            trimmed.startsWith("> ") ->
                EditableBlockState(id = idGenerator(), type = BlockType.QUOTE, text = trimmed.drop(2))
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") ->
                EditableBlockState(id = idGenerator(), type = BlockType.BULLET_LIST, text = trimmed.drop(2))
            NUMBERED_PREFIX_REGEX.containsMatchIn(trimmed) ->
                EditableBlockState(
                    id = idGenerator(),
                    type = BlockType.NUMBERED_LIST,
                    text = trimmed.replaceFirst(NUMBERED_PREFIX_REGEX, "")
                )
            else ->
                EditableBlockState(id = idGenerator(), type = fallbackType, text = line)
        }
    }

    /**
     * Handles Backspace pressed when cursor is collapsed at offset 0 of [blockId].
     */
    fun handleBackspaceAtBlockStart(
        snapshot: EditorDocumentSnapshot,
        blockId: String
    ): MutationOutcome {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return MutationOutcome(snapshot, isStructural = false)
        val current = snapshot.blocks[index]

        // Step 1: Convert special textual block back to standard BODY before merging/removing
        if (current.type.isTextual && current.type != BlockType.BODY) {
            val updated = snapshot.blocks.toMutableList()
            updated[index] = current.copy(type = BlockType.BODY, isChecked = false)
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updated,
                    focusedBlockId = current.id,
                    selectionStart = 0,
                    selectionEnd = 0,
                    focusRequestToken = snapshot.focusRequestToken + 1,
                    externalSyncRevision = snapshot.externalSyncRevision + 1
                ),
                isStructural = true
            )
        }

        if (index == 0) {
            return MutationOutcome(snapshot, isStructural = false)
        }

        val previous = snapshot.blocks[index - 1]
        val updated = snapshot.blocks.toMutableList()

        if (previous.type.isTextual && current.type.isTextual) {
            val joinOffset = previous.text.length
            val mergedText = previous.text + current.text
            val mergedSpans = InlineSpanOps.merge(
                leftSpans = previous.spans,
                leftLength = previous.text.length,
                rightSpans = current.spans,
                rightLength = current.text.length
            )
            updated[index - 1] = previous.copy(text = mergedText, spans = mergedSpans)
            updated.removeAt(index)
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updated,
                    focusedBlockId = previous.id,
                    selectionStart = joinOffset,
                    selectionEnd = joinOffset,
                    focusRequestToken = snapshot.focusRequestToken + 1,
                    externalSyncRevision = snapshot.externalSyncRevision + 1
                ),
                isStructural = true
            )
        }

        // Previous block is DIVIDER or IMAGE
        if (previous.type == BlockType.DIVIDER) {
            updated.removeAt(index - 1)
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updated,
                    focusedBlockId = current.id,
                    selectionStart = 0,
                    selectionEnd = 0,
                    focusRequestToken = snapshot.focusRequestToken + 1,
                    externalSyncRevision = snapshot.externalSyncRevision + 1
                ),
                isStructural = true
            )
        }

        if (current.text.isEmpty() && updated.size > 1) {
            updated.removeAt(index)
            return MutationOutcome(
                snapshot = snapshot.copy(
                    blocks = updated,
                    focusedBlockId = previous.id,
                    selectionStart = previous.text.length,
                    selectionEnd = previous.text.length,
                    focusRequestToken = snapshot.focusRequestToken + 1,
                    externalSyncRevision = snapshot.externalSyncRevision + 1
                ),
                isStructural = true
            )
        }

        return MutationOutcome(snapshot, isStructural = false)
    }

    fun changeBlockType(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        targetType: BlockType
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        if (!current.type.isTextual || !targetType.isTextual || current.type == targetType) {
            return snapshot
        }
        val updated = snapshot.blocks.toMutableList()
        updated[index] = current.copy(
            type = targetType,
            isChecked = if (targetType == BlockType.CHECKLIST) current.isChecked else false
        )
        return snapshot.copy(
            blocks = updated,
            focusedBlockId = blockId,
            focusRequestToken = snapshot.focusRequestToken + 1
        )
    }

    fun setBlockAlignment(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        alignment: BlockAlignment
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        val updated = snapshot.blocks.toMutableList()
        updated[index] = if (current.type == BlockType.IMAGE) {
            current.copy(imageLayout = current.imageLayout.copy(alignment = alignment).normalized())
        } else {
            current.copy(alignment = alignment)
        }
        return snapshot.copy(blocks = updated)
    }

    fun updateImageLayout(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        imageLayout: ImageLayoutConfig
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        if (current.type != BlockType.IMAGE) return snapshot
        val updated = snapshot.blocks.toMutableList()
        updated[index] = current.copy(imageLayout = imageLayout.normalized())
        return snapshot.copy(blocks = updated)
    }

    fun replaceImageAttachment(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        newAttachmentId: String
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        if (current.type != BlockType.IMAGE) return snapshot
        val updated = snapshot.blocks.toMutableList()
        updated[index] = current.copy(
            attachmentId = newAttachmentId,
            imageLayout = current.imageLayout.copy(aspectRatioOverride = null).normalized()
        )
        return snapshot.copy(blocks = updated)
    }

    fun toggleChecklist(
        snapshot: EditorDocumentSnapshot,
        blockId: String
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        if (current.type != BlockType.CHECKLIST) return snapshot
        val updated = snapshot.blocks.toMutableList()
        updated[index] = current.copy(isChecked = !current.isChecked)
        return snapshot.copy(blocks = updated)
    }

    fun toggleInlineStyle(
        snapshot: EditorDocumentSnapshot,
        style: InlineStyle
    ): EditorDocumentSnapshot {
        val blockId = snapshot.focusedBlockId ?: return snapshot
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        if (!current.type.isTextual) return snapshot

        if (snapshot.selectionStart == snapshot.selectionEnd) {
            val nextPending = if (style in snapshot.pendingTypingStyles) {
                snapshot.pendingTypingStyles - style
            } else {
                snapshot.pendingTypingStyles + style
            }
            return snapshot.copy(pendingTypingStyles = nextPending)
        }

        val newSpans = InlineSpanOps.toggleStyle(
            spans = current.spans,
            textLength = current.text.length,
            selStart = snapshot.selectionStart,
            selEnd = snapshot.selectionEnd,
            style = style
        )
        val updated = snapshot.blocks.toMutableList()
        updated[index] = current.copy(spans = newSpans)
        return snapshot.copy(blocks = updated)
    }

    fun applyLink(
        snapshot: EditorDocumentSnapshot,
        url: String,
        labelFallback: String? = null
    ): EditorDocumentSnapshot {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return snapshot
        val blockId = snapshot.focusedBlockId ?: snapshot.blocks.lastOrNull { it.type.isTextual }?.id ?: return snapshot
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val current = snapshot.blocks[index]
        if (!current.type.isTextual) return snapshot

        val updated = snapshot.blocks.toMutableList()
        if (snapshot.selectionStart != snapshot.selectionEnd) {
            val newSpans = InlineSpanOps.toggleStyle(
                spans = current.spans,
                textLength = current.text.length,
                selStart = snapshot.selectionStart,
                selEnd = snapshot.selectionEnd,
                style = InlineStyle.LINK,
                linkUrl = cleanUrl
            )
            updated[index] = current.copy(spans = newSpans)
            return snapshot.copy(blocks = updated)
        } else {
            val linkText = labelFallback?.trim()?.takeIf { it.isNotEmpty() } ?: cleanUrl
            val insertAt = snapshot.selectionStart.coerceIn(0, current.text.length)
            val newText = current.text.substring(0, insertAt) + linkText + current.text.substring(insertAt)
            val adjustedSpans = InlineSpanOps.adjustForTextEdit(current.spans, current.text, newText)
            val withLink = InlineSpanOps.normalize(
                adjustedSpans + InlineSpan(insertAt, insertAt + linkText.length, InlineStyle.LINK, linkUrl = cleanUrl),
                newText.length
            )
            updated[index] = current.copy(text = newText, spans = withLink)
            val cursor = insertAt + linkText.length
            return snapshot.copy(
                blocks = updated,
                focusedBlockId = blockId,
                selectionStart = cursor,
                selectionEnd = cursor,
                focusRequestToken = snapshot.focusRequestToken + 1,
                externalSyncRevision = snapshot.externalSyncRevision + 1
            )
        }
    }

    fun insertBlock(
        snapshot: EditorDocumentSnapshot,
        newType: BlockType,
        attachmentId: String? = null,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): EditorDocumentSnapshot {
        val updated = snapshot.blocks.toMutableList()
        val anchorIdx = snapshot.focusedBlockId
            ?.let { id -> updated.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
            ?: updated.lastIndex

        val anchor = updated.getOrNull(anchorIdx)
        val newBlockId = idGenerator()
        val newBlock = EditableBlockState(
            id = newBlockId,
            type = newType,
            attachmentId = attachmentId
        )

        val replaceInPlace = anchor != null &&
            anchor.type == BlockType.BODY &&
            anchor.text.isEmpty() &&
            anchor.attachmentId == null

        val insertedIndex = if (replaceInPlace) {
            updated[anchorIdx] = newBlock
            anchorIdx
        } else {
            val pos = (anchorIdx + 1).coerceIn(0, updated.size)
            updated.add(pos, newBlock)
            pos
        }

        // Always ensure a trailing textual block after a Divider or Image so writing flows uninterrupted
        var focusTargetId = newBlockId
        if (!newType.isTextual) {
            val nextBlock = updated.getOrNull(insertedIndex + 1)
            if (nextBlock == null || !nextBlock.type.isTextual) {
                val trailingBody = EditableBlockState(id = idGenerator(), type = BlockType.BODY)
                updated.add(insertedIndex + 1, trailingBody)
                focusTargetId = if (newType == BlockType.IMAGE) newBlockId else trailingBody.id
            } else {
                focusTargetId = if (newType == BlockType.IMAGE) newBlockId else nextBlock.id
            }
        }

        return snapshot.copy(
            blocks = updated,
            focusedBlockId = focusTargetId,
            selectionStart = 0,
            selectionEnd = 0,
            focusRequestToken = snapshot.focusRequestToken + 1,
            externalSyncRevision = snapshot.externalSyncRevision + 1,
            pendingTypingStyles = emptySet()
        )
    }

    fun moveBlock(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        delta: Int
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot
        val targetIndex = (index + delta).coerceIn(0, snapshot.blocks.lastIndex)
        if (targetIndex == index) return snapshot

        val updated = snapshot.blocks.toMutableList()
        val moving = updated.removeAt(index)
        updated.add(targetIndex, moving)
        return snapshot.copy(
            blocks = updated,
            focusedBlockId = blockId,
            focusRequestToken = snapshot.focusRequestToken + 1
        )
    }

    fun deleteBlock(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): EditorDocumentSnapshot {
        val index = snapshot.blocks.indexOfFirst { it.id == blockId }
        if (index < 0) return snapshot

        if (snapshot.blocks.size == 1) {
            val freshId = idGenerator()
            return snapshot.copy(
                blocks = listOf(EditableBlockState(id = freshId, type = BlockType.BODY)),
                focusedBlockId = freshId,
                selectionStart = 0,
                selectionEnd = 0,
                focusRequestToken = snapshot.focusRequestToken + 1,
                externalSyncRevision = snapshot.externalSyncRevision + 1
            )
        }

        val updated = snapshot.blocks.toMutableList()
        updated.removeAt(index)
        val nextFocusIndex = (index - 1).coerceAtLeast(0)
        val focusBlock = updated[nextFocusIndex]
        return snapshot.copy(
            blocks = updated,
            focusedBlockId = focusBlock.id,
            selectionStart = focusBlock.text.length,
            selectionEnd = focusBlock.text.length,
            focusRequestToken = snapshot.focusRequestToken + 1,
            externalSyncRevision = snapshot.externalSyncRevision + 1
        )
    }

    private val NUMBERED_PREFIX_REGEX = Regex("^\\d+\\.\\s+")
}

/**
 * Bounded undo/redo stack that coalesces rapid keystrokes in the same block while recording
 * structural transformations immediately.
 */
class EditorUndoHistory(
    private val maxDepth: Int = 100,
    private val coalesceWindowMillis: Long = 650L
) {
    private val undoStack = ArrayDeque<EditorDocumentSnapshot>()
    private val redoStack = ArrayDeque<EditorDocumentSnapshot>()
    private var lastPushTimeMillis: Long = 0L
    private var lastCoalescedBlockId: String? = null

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun reset() {
        undoStack.clear()
        redoStack.clear()
        lastPushTimeMillis = 0L
        lastCoalescedBlockId = null
    }

    fun recordBeforeMutation(
        previous: EditorDocumentSnapshot,
        isStructural: Boolean,
        activeBlockId: String?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        redoStack.clear()
        val shouldCoalesce = !isStructural &&
            activeBlockId != null &&
            activeBlockId == lastCoalescedBlockId &&
            (nowMillis - lastPushTimeMillis) <= coalesceWindowMillis &&
            undoStack.isNotEmpty()

        if (!shouldCoalesce) {
            if (undoStack.size >= maxDepth) {
                undoStack.removeFirst()
            }
            undoStack.addLast(previous)
        }
        lastPushTimeMillis = nowMillis
        lastCoalescedBlockId = if (isStructural) null else activeBlockId
    }

    fun undo(current: EditorDocumentSnapshot): EditorDocumentSnapshot? {
        if (undoStack.isEmpty()) return null
        val target = undoStack.removeLast()
        if (redoStack.size >= maxDepth) redoStack.removeFirst()
        redoStack.addLast(current)
        lastCoalescedBlockId = null
        return target.copy(
            focusRequestToken = current.focusRequestToken + 1,
            externalSyncRevision = current.externalSyncRevision + 1
        )
    }

    fun redo(current: EditorDocumentSnapshot): EditorDocumentSnapshot? {
        if (redoStack.isEmpty()) return null
        val target = redoStack.removeLast()
        if (undoStack.size >= maxDepth) undoStack.removeFirst()
        undoStack.addLast(current)
        lastCoalescedBlockId = null
        return target.copy(
            focusRequestToken = current.focusRequestToken + 1,
            externalSyncRevision = current.externalSyncRevision + 1
        )
    }
}
