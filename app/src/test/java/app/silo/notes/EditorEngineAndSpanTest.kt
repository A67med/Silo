package app.silo.notes

import app.silo.notes.core.BidiTextUtils
import app.silo.notes.core.DetectedDirection
import app.silo.notes.core.FolderHierarchyValidator
import app.silo.notes.data.repositories.toDomain
import app.silo.notes.data.repositories.toEntity
import app.silo.notes.domain.model.BlockPayload
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.Folder
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.InlineSpanOps
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.domain.model.NoteBlock
import app.silo.notes.ui.editor.EditableBlockState
import app.silo.notes.ui.editor.EditorDocumentSnapshot
import app.silo.notes.ui.editor.EditorStateReducer
import app.silo.notes.ui.editor.EditorUndoHistory
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorEngineAndSpanTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `block entity serialization preserves versioned payload, inline spans, and checklist state`() {
        val original = NoteBlock(
            id = "b-1",
            noteId = "n-1",
            type = BlockType.CHECKLIST,
            position = 2,
            text = "Ship Silo offline engine",
            spans = listOf(
                InlineSpan(0, 4, InlineStyle.BOLD),
                InlineSpan(5, 9, InlineStyle.ITALIC)
            ),
            isChecked = true
        )

        val entity = original.toEntity(json, updatedAtOverride = 1234L)
        assertTrue(entity.payloadJson.contains("\"schemaVersion\":${BlockPayload.CURRENT_SCHEMA_VERSION}"))

        val roundTripped = entity.toDomain(json)
        assertEquals(original.id, roundTripped.id)
        assertEquals(BlockType.CHECKLIST, roundTripped.type)
        assertEquals("Ship Silo offline engine", roundTripped.text)
        assertTrue(roundTripped.isChecked)
        assertEquals(original.spans, roundTripped.spans)
    }

    @Test
    fun `enter inside heading splits text and inline spans and creates body block below`() {
        val startDoc = EditorDocumentSnapshot(
            title = "Architecture",
            blocks = listOf(
                EditableBlockState(
                    id = "h1",
                    type = BlockType.HEADING_1,
                    text = "HelloWorld",
                    spans = listOf(InlineSpan(2, 8, InlineStyle.BOLD)) // "lloWor"
                )
            ),
            focusedBlockId = "h1",
            selectionStart = 5,
            selectionEnd = 5
        )

        val outcome = EditorStateReducer.applyTextChange(
            snapshot = startDoc,
            blockId = "h1",
            newText = "Hello\nWorld",
            newSelStart = 6,
            newSelEnd = 6,
            autoContinueLists = true,
            idGenerator = { "b2" }
        )

        assertTrue(outcome.isStructural)
        assertEquals(2, outcome.snapshot.blocks.size)

        val first = outcome.snapshot.blocks[0]
        val second = outcome.snapshot.blocks[1]
        assertEquals(BlockType.HEADING_1, first.type)
        assertEquals("Hello", first.text)
        assertEquals(listOf(InlineSpan(2, 5, InlineStyle.BOLD)), first.spans)

        assertEquals(BlockType.BODY, second.type)
        assertEquals("World", second.text)
        assertEquals(listOf(InlineSpan(0, 3, InlineStyle.BOLD)), second.spans)
        assertEquals("b2", outcome.snapshot.focusedBlockId)
        assertEquals(0, outcome.snapshot.selectionStart)
    }

    @Test
    fun `enter on non-empty checklist continues checklist and enter on empty checklist exits to body`() {
        val initial = EditorDocumentSnapshot(
            blocks = listOf(
                EditableBlockState(id = "c1", type = BlockType.CHECKLIST, text = "First task", isChecked = true)
            ),
            focusedBlockId = "c1"
        )

        val continued = EditorStateReducer.applyTextChange(
            snapshot = initial,
            blockId = "c1",
            newText = "First task\n",
            newSelStart = 11,
            newSelEnd = 11,
            autoContinueLists = true,
            idGenerator = { "c2" }
        )

        assertEquals(2, continued.snapshot.blocks.size)
        val second = continued.snapshot.blocks[1]
        assertEquals(BlockType.CHECKLIST, second.type)
        assertFalse(second.isChecked)
        assertEquals("", second.text)

        // Pressing Enter again on empty checklist item converts it cleanly to BODY
        val exited = EditorStateReducer.applyTextChange(
            snapshot = continued.snapshot,
            blockId = "c2",
            newText = "\n",
            newSelStart = 1,
            newSelEnd = 1,
            autoContinueLists = true
        )
        assertEquals(2, exited.snapshot.blocks.size)
        assertEquals(BlockType.BODY, exited.snapshot.blocks[1].type)
    }

    @Test
    fun `backspace at start converts special block to body then merges into previous block`() {
        val doc = EditorDocumentSnapshot(
            blocks = listOf(
                EditableBlockState(
                    id = "b1",
                    type = BlockType.BODY,
                    text = "Alpha ",
                    spans = listOf(InlineSpan(0, 5, InlineStyle.BOLD))
                ),
                EditableBlockState(
                    id = "b2",
                    type = BlockType.QUOTE,
                    text = "Beta",
                    spans = listOf(InlineSpan(0, 4, InlineStyle.ITALIC))
                )
            ),
            focusedBlockId = "b2",
            selectionStart = 0,
            selectionEnd = 0
        )

        // First Backspace converts QUOTE -> BODY without losing content
        val step1 = EditorStateReducer.handleBackspaceAtBlockStart(doc, "b2")
        assertTrue(step1.isStructural)
        assertEquals(2, step1.snapshot.blocks.size)
        assertEquals(BlockType.BODY, step1.snapshot.blocks[1].type)
        assertEquals("Beta", step1.snapshot.blocks[1].text)

        // Second Backspace merges BODY into preceding BODY block and preserves both inline spans
        val step2 = EditorStateReducer.handleBackspaceAtBlockStart(step1.snapshot, "b2")
        assertTrue(step2.isStructural)
        assertEquals(1, step2.snapshot.blocks.size)
        val merged = step2.snapshot.blocks[0]
        assertEquals("Alpha Beta", merged.text)
        assertEquals(6, step2.snapshot.selectionStart)
        assertTrue(merged.spans.contains(InlineSpan(0, 5, InlineStyle.BOLD)))
        assertTrue(merged.spans.contains(InlineSpan(6, 10, InlineStyle.ITALIC)))
    }

    @Test
    fun `block reordering, type conversion, inline style toggle, and deletion behave deterministically`() {
        var doc = EditorDocumentSnapshot(
            blocks = listOf(
                EditableBlockState(id = "1", type = BlockType.BODY, text = "One"),
                EditableBlockState(id = "2", type = BlockType.BODY, text = "Two"),
                EditableBlockState(id = "3", type = BlockType.BODY, text = "Three")
            ),
            focusedBlockId = "3",
            selectionStart = 0,
            selectionEnd = 5
        )

        doc = EditorStateReducer.toggleInlineStyle(doc, InlineStyle.CODE)
        assertEquals(listOf(InlineSpan(0, 5, InlineStyle.CODE)), doc.blocks[2].spans)

        doc = EditorStateReducer.moveBlock(doc, "3", delta = -1)
        assertEquals(listOf("1", "3", "2"), doc.blocks.map { it.id })

        doc = EditorStateReducer.changeBlockType(doc, "3", BlockType.HEADING_2)
        assertEquals(BlockType.HEADING_2, doc.blocks[1].type)
        assertEquals("3", doc.focusedBlockId)

        // Deleting all blocks leaves one clean empty BODY block so canvas stays editable
        doc = EditorStateReducer.deleteBlock(doc, "1")
        doc = EditorStateReducer.deleteBlock(doc, "3")
        doc = EditorStateReducer.deleteBlock(doc, "2", idGenerator = { "fresh" })
        assertEquals(1, doc.blocks.size)
        assertEquals("fresh", doc.blocks.single().id)
        assertEquals(BlockType.BODY, doc.blocks.single().type)
    }

    @Test
    fun `undo history coalesces rapid typing and separates structural checkpoints`() {
        val history = EditorUndoHistory(maxDepth = 20, coalesceWindowMillis = 600L)
        val s0 = EditorDocumentSnapshot(
            blocks = listOf(EditableBlockState(id = "b1", type = BlockType.BODY, text = ""))
        )
        val s1 = s0.copy(blocks = listOf(s0.blocks[0].copy(text = "H")))
        val s2 = s0.copy(blocks = listOf(s0.blocks[0].copy(text = "He")))
        val s3 = EditorStateReducer.changeBlockType(s2, "b1", BlockType.HEADING_1)

        history.recordBeforeMutation(s0, isStructural = false, activeBlockId = "b1", nowMillis = 1000L)
        history.recordBeforeMutation(s1, isStructural = false, activeBlockId = "b1", nowMillis = 1200L)
        history.recordBeforeMutation(s2, isStructural = true, activeBlockId = "b1", nowMillis = 1300L)

        val undoStructural = history.undo(s3)
        assertNotNull(undoStructural)
        assertEquals(BlockType.BODY, undoStructural!!.blocks[0].type)
        assertEquals("He", undoStructural.blocks[0].text)

        val undoCoalescedTyping = history.undo(undoStructural)
        assertNotNull(undoCoalescedTyping)
        assertEquals("", undoCoalescedTyping!!.blocks[0].text)
        assertNull(history.undo(undoCoalescedTyping))

        val redone = history.redo(undoCoalescedTyping)
        assertEquals("He", redone?.blocks?.first()?.text)
    }

    @Test
    fun `folder hierarchy validator prevents direct and transitive cycles`() {
        val folders = listOf(
            Folder(id = "root", name = "Work", parentId = null),
            Folder(id = "child", name = "Projects", parentId = "root"),
            Folder(id = "leaf", name = "Silo", parentId = "child"),
            Folder(id = "other", name = "Personal", parentId = null)
        )
        val parentMap = folders.associate { it.id to it.parentId }

        assertFalse(FolderHierarchyValidator.canAssignParent("root", "root", parentMap))
        assertFalse(FolderHierarchyValidator.canAssignParent("root", "child", parentMap))
        assertFalse(FolderHierarchyValidator.canAssignParent("root", "leaf", parentMap))
        assertTrue(FolderHierarchyValidator.canAssignParent("child", "other", parentMap))
        assertTrue(FolderHierarchyValidator.canAssignParent("leaf", null, parentMap))

        val tree = FolderHierarchyValidator.buildFlattenedTree(folders, mapOf("leaf" to 4))
        val depths = tree.associate { it.folder.id to it.depth }
        assertEquals(0, depths["root"])
        assertEquals(1, depths["child"])
        assertEquals(2, depths["leaf"])
    }

    @Test
    fun `bidi detector identifies Arabic RTL and English LTR blocks independently`() {
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection("مرحباً بك في سايلو"))
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection("  123 أفكار مرتبة"))
        assertEquals(DetectedDirection.LTR, BidiTextUtils.detectDirection("Quiet offline notes"))
        assertEquals(DetectedDirection.NEUTRAL, BidiTextUtils.detectDirection("2026 - 12 - 25"))
    }

    @Test
    fun `inline span toggle adds and cleanly removes overlapping styles`() {
        var spans = InlineSpanOps.toggleStyle(emptyList(), 12, 2, 10, InlineStyle.BOLD)
        assertEquals(listOf(InlineSpan(2, 10, InlineStyle.BOLD)), spans)

        // Toggling BOLD inside [4, 8) punches out the middle cleanly
        spans = InlineSpanOps.toggleStyle(spans, 12, 4, 8, InlineStyle.BOLD)
        assertEquals(
            listOf(
                InlineSpan(2, 4, InlineStyle.BOLD),
                InlineSpan(8, 10, InlineStyle.BOLD)
            ),
            spans
        )
    }
}
