package app.silo.notes.ui.editor

import app.silo.notes.domain.model.BlockType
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
    val attachmentId: String? = null
) {
    fun toDomain(noteId: String, position: Int): NoteBlock = NoteBlock(
        id = id,
        noteId = noteId,
        type = type,
        position = position,
        text = text,
        spans = InlineSpanOps.normalize(spans, text.length),
        isChecked = isChecked,
        attachmentId = attachmentId
    )

    companion object {
        fun fromDomain(block: NoteBlock): EditableBlockState = EditableBlockState(
            id = block.id,
            type = block.type,
            text = block.text,
            spans = InlineSpanOps.normalize(block.spans, block.text.length),
            isChecked = block.isChecked,
            attachmentId = block.attachmentId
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
    val focusRequestToken: Long = 0L
) {
    val focusedBlock: EditableBlockState?
        get() = focusedBlockId?.let { id -> blocks.firstOrNull { it.id == id } }
}

data class MutationOutcome(
    val snapshot: EditorDocumentSnapshot,
    val isStructural: Boolean
)

/**
 * Pure, deterministic state reducer for Silo's block-based editor.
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
        return snapshot.copy(
            focusedBlockId = blockId,
            selectionStart = selStart.coerceIn(0, maxLen),
            selectionEnd = selEnd.coerceIn(0, maxLen)
        )
    }

    /**
     * Handles text edits, Enter splits, empty-list exits, and multi-line clipboard pastes inside [blockId].
     */
    fun applyTextChange(
        snapshot: EditorDocumentSnapshot,
        blockId: String,
        newText: String,
        newSelStart: Int,
        newSelEnd: Int,
        autoContinueLists: Boolean = true,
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

        if (!newText.contains('\n')) {
            val updatedSpans = InlineSpanOps.adjustForTextEdit(current.spans, current.text, newText)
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
            // Pressing Enter on an empty list item or quote exits back to Body
            if (current.text.isEmpty() && (current.type.isListLike || current.type == BlockType.QUOTE)) {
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
                        focusRequestToken = snapshot.focusRequestToken + 1
                    ),
                    isStructural = true
                )
            }

            val splitOffset = segments[0].length
            val adjustedSpans = InlineSpanOps.adjustForTextEdit(current.spans, current.text, normalizedNewlines)
            val beforeSpans = adjustedSpans.mapNotNull { span ->
                if (span.start < splitOffset) {
                    InlineSpan(span.start, minOf(span.end, splitOffset), span.style)
                } else null
            }
            val afterSpans = adjustedSpans.mapNotNull { span ->
                if (span.end > splitOffset + 1) {
                    InlineSpan(
                        start = maxOf(0, span.start - (splitOffset + 1)),
                        end = span.end - (splitOffset + 1),
                        style = span.style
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
                isChecked = false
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
                    focusRequestToken = snapshot.focusRequestToken + 1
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
            val parsed = parsePastedLine(rawLine, fallbackType = if (current.type.isListLike && autoContinueLists) current.type else BlockType.BODY, idGenerator = idGenerator)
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
                focusRequestToken = snapshot.focusRequestToken + 1
            ),
            isStructural = true
        )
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
                    focusRequestToken = snapshot.focusRequestToken + 1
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
                    focusRequestToken = snapshot.focusRequestToken + 1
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
                    focusRequestToken = snapshot.focusRequestToken + 1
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
                    focusRequestToken = snapshot.focusRequestToken + 1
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
                focusTargetId = trailingBody.id
            } else {
                focusTargetId = nextBlock.id
            }
        }

        return snapshot.copy(
            blocks = updated,
            focusedBlockId = focusTargetId,
            selectionStart = 0,
            selectionEnd = 0,
            focusRequestToken = snapshot.focusRequestToken + 1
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
                focusRequestToken = snapshot.focusRequestToken + 1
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
            focusRequestToken = snapshot.focusRequestToken + 1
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
        return target.copy(focusRequestToken = current.focusRequestToken + 1)
    }

    fun redo(current: EditorDocumentSnapshot): EditorDocumentSnapshot? {
        if (redoStack.isEmpty()) return null
        val target = redoStack.removeLast()
        if (undoStack.size >= maxDepth) undoStack.removeFirst()
        undoStack.addLast(current)
        lastCoalescedBlockId = null
        return target.copy(focusRequestToken = current.focusRequestToken + 1)
    }
}
