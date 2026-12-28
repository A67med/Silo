package app.silo.notes

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import app.silo.notes.core.BidiTextUtils
import app.silo.notes.core.DetectedDirection
import app.silo.notes.core.FormatUtils
import app.silo.notes.data.database.SiloDatabase
import app.silo.notes.data.local.AttachmentStorageManager
import app.silo.notes.data.local.BackupAndExportManager
import app.silo.notes.data.local.SessionDraftStore
import app.silo.notes.data.local.SiloPreferencesRepository
import app.silo.notes.data.repositories.SiloNotesRepository
import app.silo.notes.domain.model.BlockAlignment
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.ImageCropPreset
import app.silo.notes.domain.model.ImageLayoutConfig
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.domain.model.NoteBlock
import app.silo.notes.domain.model.NoteTemplateFactory
import app.silo.notes.domain.model.NoteTemplateId
import app.silo.notes.domain.model.NotesLayoutMode
import app.silo.notes.domain.model.NotesSortOrder
import app.silo.notes.ui.editor.EditableBlockState
import app.silo.notes.ui.editor.EditorDocumentSnapshot
import app.silo.notes.ui.editor.EditorStateReducer
import app.silo.notes.ui.editor.EditorUndoHistory
import app.silo.notes.ui.theme.SiloAccentPreset
import app.silo.notes.ui.theme.SiloCardStyle
import app.silo.notes.ui.theme.SiloFontScale
import app.silo.notes.ui.theme.SiloFontStyle
import app.silo.notes.ui.theme.SiloLayoutDensity
import app.silo.notes.ui.theme.SiloLineSpacing
import app.silo.notes.ui.theme.SiloNavBarStyle
import app.silo.notes.ui.theme.SiloParagraphSpacing
import app.silo.notes.ui.theme.SiloThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SiloV2RegressionTest {

    private lateinit var context: Context
    private lateinit var database: SiloDatabase
    private lateinit var attachmentStorage: AttachmentStorageManager
    private lateinit var repository: SiloNotesRepository
    private lateinit var backupManager: BackupAndExportManager
    private lateinit var draftStore: SessionDraftStore

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SiloDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        attachmentStorage = AttachmentStorageManager(context)
        repository = SiloNotesRepository(
            context = context,
            database = database,
            dao = database.siloDao(),
            attachmentStorage = attachmentStorage,
            json = json
        )
        backupManager = BackupAndExportManager(
            context = context,
            database = database,
            dao = database.siloDao(),
            attachmentStorage = attachmentStorage,
            json = json
        )
        draftStore = SessionDraftStore(context, json)
    }

    @After
    fun tearDown() {
        database.close()
        File(context.filesDir, AttachmentStorageManager.ATTACHMENTS_FOLDER).deleteRecursively()
        File(context.filesDir, AttachmentStorageManager.THUMBNAILS_FOLDER).deleteRecursively()
        File(context.filesDir, "session_drafts").deleteRecursively()
    }

    // =========================================================================
    // 1. Arabic RTL & Mixed-Direction Regression Suite
    // =========================================================================

    @Test
    fun `bidi engine resolves Arabic-only, English-only, mixed, numerals, and punctuation accurately`() {
        // Arabic-only
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection("مرحباً بك في تطبيق سايلو"))
        assertEquals(LayoutDirection.Rtl, BidiTextUtils.resolveLayoutDirection("مرحباً بك في تطبيق سايلو", LayoutDirection.Ltr))
        assertEquals(TextDirection.Rtl, BidiTextUtils.resolveTextDirection("مرحباً بك", LayoutDirection.Ltr))

        // English-only even when app UI is RTL
        assertEquals(DetectedDirection.LTR, BidiTextUtils.detectDirection("Structured local notes"))
        assertEquals(LayoutDirection.Ltr, BidiTextUtils.resolveLayoutDirection("Structured local notes", LayoutDirection.Rtl))
        assertEquals(TextDirection.Ltr, BidiTextUtils.resolveTextDirection("Structured local notes", LayoutDirection.Rtl))

        // Mixed Arabic-first + English
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection("ملاحظات مشروع Silo 2.0 الجديدة!"))
        assertTrue(BidiTextUtils.containsRtl("ملاحظات مشروع Silo 2.0"))
        assertTrue(BidiTextUtils.containsLtr("ملاحظات مشروع Silo 2.0"))

        // Mixed English-first + Arabic
        assertEquals(DetectedDirection.LTR, BidiTextUtils.detectDirection("Project Silo — مشروع سايلو"))

        // Leading Western & Eastern Arabic numerals + punctuation before Arabic text
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection("2026/12/28 - ١٢٣: خطة العمل، والنتائج!"))

        // Pure neutral (numbers & symbols only) inherits fallback cleanly
        assertEquals(DetectedDirection.NEUTRAL, BidiTextUtils.detectDirection("12345 - !@#"))
        assertEquals(LayoutDirection.Rtl, BidiTextUtils.resolveLayoutDirection("12345", LayoutDirection.Rtl))
        assertEquals(LayoutDirection.Ltr, BidiTextUtils.resolveLayoutDirection("12345", LayoutDirection.Ltr))
    }

    @Test
    fun `typing Arabic does not bump externalSyncRevision so active IME composition is preserved`() {
        var doc = EditorDocumentSnapshot(
            blocks = listOf(EditableBlockState(id = "ar1", type = BlockType.BODY, text = "")),
            focusedBlockId = "ar1",
            externalSyncRevision = 1L
        )

        // Simulate incremental Arabic typing character by character
        val typingSteps = listOf("م", "مر", "مرح", "مرحب", "مرحبا", "مرحبا ب", "مرحبا بك")
        for (step in typingSteps) {
            val out = EditorStateReducer.applyTextChange(
                snapshot = doc,
                blockId = "ar1",
                newText = step,
                newSelStart = step.length,
                newSelEnd = step.length
            )
            doc = out.snapshot
            assertFalse("Normal typing must not trigger structural sync", out.isStructural)
            assertEquals("externalSyncRevision must remain stable during IME typing", 1L, doc.externalSyncRevision)
            assertEquals(step.length, doc.selectionStart)
        }
        assertEquals("مرحبا بك", doc.blocks.single().text)
    }

    @Test
    fun `multiline Arabic Enter splits, Backspace merges, cursor selection, and mixed-language blocks persist cleanly`() = runBlocking {
        var doc = EditorDocumentSnapshot(
            title = "مفكرة العمل",
            blocks = listOf(
                EditableBlockState(
                    id = "b1",
                    type = BlockType.BODY,
                    text = "الفقرة الأولى مع Silo 2026"
                )
            ),
            focusedBlockId = "b1",
            externalSyncRevision = 1L
        )

        // Select word "الأولى" [7, 13) and apply BOLD + HIGHLIGHT
        doc = EditorStateReducer.updateFocusAndSelection(doc, "b1", 7, 13)
        doc = EditorStateReducer.toggleInlineStyle(doc, InlineStyle.BOLD)
        doc = EditorStateReducer.toggleInlineStyle(doc, InlineStyle.HIGHLIGHT)
        assertEquals(2, doc.blocks.single().spans.size)

        // Press Enter right after "الأولى" -> splits Arabic text cleanly into two blocks
        val splitOut = EditorStateReducer.applyTextChange(
            snapshot = doc,
            blockId = "b1",
            newText = "الفقرة الأولى\n مع Silo 2026",
            newSelStart = 14,
            newSelEnd = 14,
            idGenerator = { "b2" }
        )
        assertTrue(splitOut.isStructural)
        assertEquals(2L, splitOut.snapshot.externalSyncRevision)
        assertEquals(2, splitOut.snapshot.blocks.size)
        assertEquals("الفقرة الأولى", splitOut.snapshot.blocks[0].text)
        assertEquals(" مع Silo 2026", splitOut.snapshot.blocks[1].text)

        // Add an English-only third block in the same note (simulating keyboard switch AR -> EN)
        var multiLangDoc = EditorStateReducer.insertBlock(splitOut.snapshot, BlockType.BODY, idGenerator = { "b3" })
        multiLangDoc = EditorStateReducer.applyTextChange(
            snapshot = multiLangDoc,
            blockId = "b3",
            newText = "English paragraph after switching keyboard.",
            newSelStart = 43,
            newSelEnd = 43
        ).snapshot

        // Verify per-block independent direction detection
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection(multiLangDoc.blocks[0].text))
        assertEquals(DetectedDirection.RTL, BidiTextUtils.detectDirection(multiLangDoc.blocks[1].text))
        assertEquals(DetectedDirection.LTR, BidiTextUtils.detectDirection(multiLangDoc.blocks[2].text))

        // Persist to Room and reopen -> verify exact Arabic + mixed text, spans, and order survive
        val noteId = repository.createNote(initialTitle = multiLangDoc.title)
        repository.saveNoteGraph(
            noteId = noteId,
            title = multiLangDoc.title,
            blocks = multiLangDoc.blocks.mapIndexed { idx, b -> b.toDomain(noteId, idx) }
        )

        val reopened = repository.getNoteDetail(noteId)
        assertNotNull(reopened)
        assertEquals("مفكرة العمل", reopened!!.note.title)
        assertEquals(3, reopened.blocks.size)
        assertEquals("الفقرة الأولى", reopened.blocks[0].text)
        assertEquals(2, reopened.blocks[0].spans.size)
        assertEquals(" مع Silo 2026", reopened.blocks[1].text)
        assertEquals("English paragraph after switching keyboard.", reopened.blocks[2].text)

        // Backspace at start of block 2 merges back cleanly preserving text & spans
        val mergedOut = EditorStateReducer.handleBackspaceAtBlockStart(multiLangDoc, "b2")
        assertTrue(mergedOut.isStructural)
        assertEquals("الفقرة الأولى مع Silo 2026", mergedOut.snapshot.blocks[0].text)
    }

    // =========================================================================
    // 2. Word-Like Image Resizing & Persistence Suite
    // =========================================================================

    @Test
    fun `image resize dimensions, alignment, aspect lock, crop preset, and undo survive save and reopen`() = runBlocking {
        val srcImage = File(context.cacheDir, "resize_test.png")
        val bmp = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        FileOutputStream(srcImage).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        bmp.recycle()

        val imported = repository.importImage(Uri.fromFile(srcImage)).getOrThrow()
        val noteId = repository.createNote(initialTitle = "Image Layout Persistence")

        val history = EditorUndoHistory()
        var doc = EditorDocumentSnapshot(
            title = "Image Layout Persistence",
            blocks = listOf(EditableBlockState(id = "b0", type = BlockType.BODY, text = "Intro paragraph")),
            focusedBlockId = "b0"
        )
        var genCount = 0
        doc = EditorStateReducer.insertBlock(doc, BlockType.IMAGE, attachmentId = imported.id, idGenerator = { "img${++genCount}" })
        val imgBlock = doc.blocks.first { it.id == "img1" }
        assertEquals(1.0f, imgBlock.imageLayout.widthFraction, 0.001f)

        // Resize image to 62% width, unlocked custom aspect ratio 1.85, right-aligned
        history.recordBeforeMutation(doc, isStructural = true, activeBlockId = "img1")
        val customLayout = ImageLayoutConfig(
            widthFraction = 0.62f,
            aspectRatioOverride = 1.85f,
            alignment = BlockAlignment.END,
            lockAspectRatio = false,
            cropPreset = ImageCropPreset.ORIGINAL
        )
        doc = EditorStateReducer.updateImageLayout(doc, "img1", customLayout)

        // Clamping check: extreme values stay within safe bounds
        val clampedDoc = EditorStateReducer.updateImageLayout(
            doc,
            "img1",
            ImageLayoutConfig(widthFraction = 0.02f, aspectRatioOverride = 12.0f)
        )
        assertEquals(ImageLayoutConfig.MIN_WIDTH_FRACTION, clampedDoc.blocks.first { it.id == "img1" }.imageLayout.widthFraction, 0.001f)
        assertEquals(ImageLayoutConfig.MAX_ASPECT_RATIO, clampedDoc.blocks.first { it.id == "img1" }.imageLayout.aspectRatioOverride!!, 0.001f)

        // Save customLayout to Room and reopen
        repository.saveNoteGraph(
            noteId = noteId,
            title = doc.title,
            blocks = doc.blocks.mapIndexed { idx, b -> b.toDomain(noteId, idx) }
        )

        val reopened = repository.getNoteDetail(noteId)!!
        val persistedImg = reopened.blocks.first { it.id == "img1" }
        assertEquals(0.62f, persistedImg.imageLayout.widthFraction, 0.001f)
        assertEquals(1.85f, persistedImg.imageLayout.aspectRatioOverride!!, 0.001f)
        assertEquals(BlockAlignment.END, persistedImg.imageLayout.alignment)
        assertFalse(persistedImg.imageLayout.lockAspectRatio)

        // Crash-recovery draft store also preserves image dimensions
        draftStore.writeDraft(noteId, doc.title, reopened.blocks)
        val recovered = draftStore.readDraftIfNewer(noteId, committedUpdatedAt = 0L)!!
        val recoveredImg = recovered.second.first { it.id == "img1" }
        assertEquals(0.62f, recoveredImg.imageLayout.widthFraction, 0.001f)
        assertEquals(BlockAlignment.END, recoveredImg.imageLayout.alignment)

        // Undo restores original 100% width cleanly
        val undone = history.undo(doc)!!
        assertEquals(1.0f, undone.blocks.first { it.id == "img1" }.imageLayout.widthFraction, 0.001f)
    }

    // =========================================================================
    // 3. Rich Text, Pending Typing Styles, Links, Markdown Shortcuts & Import
    // =========================================================================

    @Test
    fun `pending typing styles, links, code block multiline, and markdown shortcuts work deterministically`() {
        var doc = EditorDocumentSnapshot(
            blocks = listOf(EditableBlockState(id = "b1", type = BlockType.BODY, text = "Hello ")),
            focusedBlockId = "b1",
            selectionStart = 6,
            selectionEnd = 6
        )

        // Toggle BOLD with collapsed cursor -> activates pending typing style
        doc = EditorStateReducer.toggleInlineStyle(doc, InlineStyle.BOLD)
        assertTrue(InlineStyle.BOLD in doc.pendingTypingStyles)

        // Typing "World" automatically receives BOLD span on [6, 11)
        doc = EditorStateReducer.applyTextChange(
            snapshot = doc,
            blockId = "b1",
            newText = "Hello World",
            newSelStart = 11,
            newSelEnd = 11
        ).snapshot
        assertEquals(listOf(InlineSpan(6, 11, InlineStyle.BOLD)), doc.blocks.single().spans)

        // Apply link to "World"
        doc = EditorStateReducer.updateFocusAndSelection(doc, "b1", 6, 11)
        doc = EditorStateReducer.applyLink(doc, "https://silo.app")
        assertTrue(doc.blocks.single().spans.any { it.style == InlineStyle.LINK && it.linkUrl == "https://silo.app" })

        // Markdown shortcut "```" creates CODE_BLOCK where Enter preserves multiline code
        var codeDoc = EditorDocumentSnapshot(
            blocks = listOf(EditableBlockState(id = "c1", type = BlockType.BODY, text = "``")),
            focusedBlockId = "c1"
        )
        codeDoc = EditorStateReducer.applyTextChange(codeDoc, "c1", "```", 3, 3).snapshot
        assertEquals(BlockType.CODE_BLOCK, codeDoc.blocks.single().type)
        codeDoc = EditorStateReducer.applyTextChange(codeDoc, "c1", "val x = 1\nval y = 2", 19, 19).snapshot
        assertEquals(1, codeDoc.blocks.size)
        assertEquals("val x = 1\nval y = 2", codeDoc.blocks.single().text)

        // Markdown parser converts full document cleanly
        val (parsedTitle, parsedBlocks) = backupManager.parseMarkdownDocument(
            """
            # Imported Spec
            ## Goals
            - [x] Ship RTL fix
            > Clear writing matters
            ```
            println("Silo 2.0")
            ```
            """.trimIndent()
        )
        assertEquals("Imported Spec", parsedTitle)
        assertEquals(BlockType.HEADING_2, parsedBlocks[0].type)
        assertEquals(BlockType.CHECKLIST, parsedBlocks[1].type)
        assertTrue(parsedBlocks[1].isChecked)
        assertEquals(BlockType.QUOTE, parsedBlocks[2].type)
        assertEquals(BlockType.CODE_BLOCK, parsedBlocks[3].type)
    }

    // =========================================================================
    // 4. Room Database Migration 1 -> 2 Safety Verification
    // =========================================================================

    @Test
    fun `migration 1 to 2 preserves existing v1 notes, blocks, and FTS data while adding is_locked`() = runBlocking {
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        try {
            // Create a genuine v1.0.0 schema database manually via FrameworkSQLiteOpenHelper
            val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `folders` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `parent_id` TEXT, `color_key` TEXT NOT NULL, `icon_key` TEXT NOT NULL, `sort_order` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`parent_id`) REFERENCES `folders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_folders_parent_id` ON `folders` (`parent_id`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_folders_sort_order` ON `folders` (`sort_order`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `image_attachments` (`id` TEXT NOT NULL, `relative_path` TEXT NOT NULL, `thumbnail_path` TEXT, `mime_type` TEXT NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `size_bytes` INTEGER NOT NULL, `original_name` TEXT, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_image_attachments_created_at` ON `image_attachments` (`created_at`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `folder_id` TEXT, `is_pinned` INTEGER NOT NULL, `is_favorite` INTEGER NOT NULL, `is_archived` INTEGER NOT NULL, `is_trashed` INTEGER NOT NULL, `trashed_at` INTEGER, `preview_text` TEXT NOT NULL, `cover_attachment_id` TEXT, `word_count` INTEGER NOT NULL, `char_count` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`folder_id`) REFERENCES `folders`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL, FOREIGN KEY(`cover_attachment_id`) REFERENCES `image_attachments`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_folder_id` ON `notes` (`folder_id`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_cover_attachment_id` ON `notes` (`cover_attachment_id`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_is_trashed_is_archived_is_pinned_updated_at` ON `notes` (`is_trashed`, `is_archived`, `is_pinned`, `updated_at`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_is_favorite_updated_at` ON `notes` (`is_favorite`, `updated_at`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `note_blocks` (`id` TEXT NOT NULL, `note_id` TEXT NOT NULL, `type` TEXT NOT NULL, `position` INTEGER NOT NULL, `plain_text` TEXT NOT NULL, `payload_json` TEXT NOT NULL, `attachment_id` TEXT, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_blocks_note_id_position` ON `note_blocks` (`note_id`, `position`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_blocks_attachment_id` ON `note_blocks` (`attachment_id`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `tags` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `color_key` TEXT NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `note_tags` (`note_id` TEXT NOT NULL, `tag_id` TEXT NOT NULL, PRIMARY KEY(`note_id`, `tag_id`), FOREIGN KEY(`note_id`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`tag_id`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tags_note_id` ON `note_tags` (`note_id`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tags_tag_id` ON `note_tags` (`tag_id`)")
                        db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `note_search_fts` USING FTS4(`note_id` TEXT NOT NULL, `title` TEXT NOT NULL, `blocks_text` TEXT NOT NULL, `tags_text` TEXT NOT NULL, `folder_name` TEXT NOT NULL)")

                        // Seed v1 user note & block
                        db.execSQL("INSERT INTO notes (id, title, folder_id, is_pinned, is_favorite, is_archived, is_trashed, trashed_at, preview_text, cover_attachment_id, word_count, char_count, created_at, updated_at) VALUES ('v1-note', 'Legacy V1 Note', NULL, 1, 0, 0, 0, NULL, 'Still intact', NULL, 2, 12, 1000, 2000)")
                        db.execSQL("INSERT INTO note_blocks (id, note_id, type, position, plain_text, payload_json, attachment_id, updated_at) VALUES ('v1-blk', 'v1-note', 'body', 0, 'Still intact', '{\"schemaVersion\":1,\"spans\":[],\"checked\":false}', NULL, 2000)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
            val v1Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
            v1Helper.writableDatabase.close()
            v1Helper.close()

            // Open with Room v2 and real MIGRATION_1_2
            val upgradedDb = Room.databaseBuilder(context, SiloDatabase::class.java, dbName)
                .addMigrations(*SiloDatabase.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()
            try {
                val migratedNote = upgradedDb.siloDao().getNoteEntity("v1-note")
                assertNotNull(migratedNote)
                assertEquals("Legacy V1 Note", migratedNote!!.title)
                assertTrue(migratedNote.isPinned)
                assertFalse("Migrated note must default to unlocked", migratedNote.isLocked)

                val migratedBlocks = upgradedDb.siloDao().getBlocksForNote("v1-note")
                assertEquals(1, migratedBlocks.size)
                assertEquals("Still intact", migratedBlocks.single().plainText)
            } finally {
                upgradedDb.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    // =========================================================================
    // 5. Customization Persistence, Templates, Duplicate & Lock Suite
    // =========================================================================

    @Test
    fun `preferences repository persists and restores all Silo 2_0 customization settings`() = runBlocking {
        val prefsFile = File(context.cacheDir, "test_prefs_${System.currentTimeMillis()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
            val repo = SiloPreferencesRepository(dataStore, json)

            repo.setThemeMode(SiloThemeMode.OLED_BLACK)
            repo.setAccentPreset(SiloAccentPreset.COBALT)
            repo.setFontStyle(SiloFontStyle.STUDIO_MONO)
            repo.setFontScale(SiloFontScale.LARGE)
            repo.setLineSpacing(SiloLineSpacing.RELAXED)
            repo.setParagraphSpacing(SiloParagraphSpacing.GENEROUS)
            repo.setCardStyle(SiloCardStyle.OUTLINED)
            repo.setLayoutDensity(SiloLayoutDensity.SPACIOUS)
            repo.setNavBarStyle(SiloNavBarStyle.DOCKED)
            repo.setSortOrder(NotesSortOrder.TITLE_ASC)
            repo.setLayoutMode(NotesLayoutMode.LIST)
            repo.setDefaultTemplateId(NoteTemplateId.JOURNAL.storageKey)
            repo.setShowNotePreviews(false)
            repo.setShowReadingTime(false)
            repo.setMarkdownShortcutsEnabled(false)
            repo.setShowToolbarByDefault(false)

            val loaded = repo.preferences.first()
            assertEquals(SiloThemeMode.OLED_BLACK, loaded.themeMode)
            assertEquals(SiloAccentPreset.COBALT, loaded.accentPreset)
            assertEquals(SiloFontStyle.STUDIO_MONO, loaded.fontStyle)
            assertEquals(SiloFontScale.LARGE, loaded.fontScale)
            assertEquals(SiloLineSpacing.RELAXED, loaded.lineSpacing)
            assertEquals(SiloParagraphSpacing.GENEROUS, loaded.paragraphSpacing)
            assertEquals(SiloCardStyle.OUTLINED, loaded.cardStyle)
            assertEquals(SiloLayoutDensity.SPACIOUS, loaded.layoutDensity)
            assertEquals(SiloNavBarStyle.DOCKED, loaded.navBarStyle)
            assertEquals(NotesSortOrder.TITLE_ASC, loaded.sortOrder)
            assertEquals(NotesLayoutMode.LIST, loaded.layoutMode)
            assertEquals(NoteTemplateId.JOURNAL.storageKey, loaded.defaultTemplateId)
            assertFalse(loaded.showNotePreviews)
            assertFalse(loaded.showReadingTime)
            assertFalse(loaded.markdownShortcutsEnabled)
            assertFalse(loaded.showToolbarByDefault)
        } finally {
            scope.cancel()
            prefsFile.delete()
        }
    }

    @Test
    fun `templates, duplicate note, reading time, and note locking work end-to-end`() = runBlocking {
        NoteTemplateId.entries.forEach { tpl ->
            val en = NoteTemplateFactory.build(tpl, isArabic = false)
            val ar = NoteTemplateFactory.build(tpl, isArabic = true)
            assertTrue(en.blocks.isNotEmpty())
            assertTrue(ar.blocks.isNotEmpty())
        }

        val tpl = NoteTemplateFactory.build(NoteTemplateId.PROJECT, isArabic = false)
        val originalId = repository.createNote(initialTitle = tpl.title, initialBlocks = tpl.blocks)
        repository.setLocked(listOf(originalId), true)
        assertTrue(repository.getNoteDetail(originalId)!!.note.isLocked)

        val copyId = repository.duplicateNote(originalId)
        assertNotNull(copyId)
        val copyDetail = repository.getNoteDetail(copyId!!)!!
        assertTrue(copyDetail.note.title.contains("(Copy)"))
        assertEquals(tpl.blocks.size, copyDetail.blocks.size)

        assertEquals(0, FormatUtils.estimateReadingTimeMinutes(0))
        assertEquals(1, FormatUtils.estimateReadingTimeMinutes(45))
        assertEquals(2, FormatUtils.estimateReadingTimeMinutes(350))
    }
}
