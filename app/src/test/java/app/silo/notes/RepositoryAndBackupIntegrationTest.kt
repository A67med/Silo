package app.silo.notes

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.silo.notes.data.database.SiloDatabase
import app.silo.notes.data.local.AttachmentStorageManager
import app.silo.notes.data.local.BackupAndExportManager
import app.silo.notes.data.local.BackupRestoreMode
import app.silo.notes.data.local.SessionDraftStore
import app.silo.notes.data.repositories.SiloNotesRepository
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.FolderDeleteStrategy
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.InlineStyle
import app.silo.notes.domain.model.NoteBlock
import app.silo.notes.domain.model.NotesViewFilter
import app.silo.notes.domain.model.SearchStatusFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryAndBackupIntegrationTest {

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

    @Test
    fun `create, edit, reopen note and synchronize FTS search across English, Arabic, tags, and folders`() = runBlocking {
        val folder = repository.createFolder("Engineering", null, "sage", "code").getOrThrow()
        val noteId = repository.createNote(folderId = folder.id, initialTitle = "Silo Storage Spec")

        val blocks = listOf(
            NoteBlock(
                id = "b1",
                noteId = noteId,
                type = BlockType.HEADING_1,
                position = 0,
                text = "Normalized Room Blocks"
            ),
            NoteBlock(
                id = "b2",
                noteId = noteId,
                type = BlockType.BODY,
                position = 1,
                text = "ملاحظات عربية سريعة بدون إنترنت",
                spans = listOf(InlineSpan(0, 7, InlineStyle.BOLD))
            ),
            NoteBlock(
                id = "b3",
                noteId = noteId,
                type = BlockType.CHECKLIST,
                position = 2,
                text = "Verify FTS4 index sync",
                isChecked = true
            )
        )
        repository.saveNoteGraph(noteId, "Silo Storage Spec", blocks)

        val tag = repository.createOrGetTag("localfirst")
        repository.setNoteTags(noteId, listOf(tag.id))

        val reopened = repository.getNoteDetail(noteId)
        assertNotNull(reopened)
        assertEquals("Silo Storage Spec", reopened!!.note.title)
        assertEquals("Engineering", reopened.note.folderName)
        assertEquals(listOf("localfirst"), reopened.note.tags.map { it.name })
        assertEquals(3, reopened.blocks.size)
        assertTrue(reopened.blocks[2].isChecked)

        // Search by English block body
        val englishHits = repository.searchNotes("Normalized")
        assertEquals(listOf(noteId), englishHits.map { it.note.id })

        // Search by Arabic block body
        val arabicHits = repository.searchNotes("عربية")
        assertEquals(listOf(noteId), arabicHits.map { it.note.id })

        // Search by Tag name
        val tagHits = repository.searchNotes("localfirst")
        assertEquals(listOf(noteId), tagHits.map { it.note.id })

        // Rename folder and verify FTS index updates automatically
        repository.updateFolder(folder.id, "Core Systems", null, "slate", "code").getOrThrow()
        val folderHits = repository.searchNotes("Core Systems")
        assertEquals(listOf(noteId), folderHits.map { it.note.id })
    }

    @Test
    fun `nested folders reject cycles and folder deletion safely relocates notes without data loss`() = runBlocking {
        val parent = repository.createFolder("Parent", null, "sage", "folder").getOrThrow()
        val child = repository.createFolder("Child", parent.id, "ochre", "journal").getOrThrow()

        // Attempt to create cycle Parent -> Child -> Parent must fail
        val cycleAttempt = repository.updateFolder(parent.id, "Parent", child.id, "sage", "folder")
        assertTrue(cycleAttempt.isFailure)

        val noteId = repository.createNote(folderId = child.id, initialTitle = "Preserved Note")

        // Delete Child with MOVE_TO_PARENT strategy -> note moves safely to Parent
        repository.deleteFolder(child.id, FolderDeleteStrategy.MOVE_TO_PARENT).getOrThrow()
        val movedNote = repository.getNoteDetail(noteId)
        assertNotNull(movedNote)
        assertEquals(parent.id, movedNote!!.note.folderId)
    }

    @Test
    fun `trash, restore, and permanent deletion maintain active list and search status boundaries`() = runBlocking {
        val noteId = repository.createNote(initialTitle = "Ephemeral Draft")
        repository.saveNoteGraph(
            noteId,
            "Ephemeral Draft",
            listOf(NoteBlock(id = "b1", noteId = noteId, type = BlockType.BODY, position = 0, text = "Quarantine keyword"))
        )

        repository.moveToTrash(listOf(noteId))
        assertTrue(repository.observeNotes(NotesViewFilter.ALL).first().none { it.id == noteId })
        assertEquals(1, repository.observeNotes(NotesViewFilter.TRASH).first().count { it.id == noteId })
        assertTrue(repository.searchNotes("Quarantine", statusFilter = SearchStatusFilter.ACTIVE).isEmpty())
        assertEquals(1, repository.searchNotes("Quarantine", statusFilter = SearchStatusFilter.TRASHED).size)

        repository.restoreFromTrash(listOf(noteId))
        assertEquals(1, repository.observeNotes(NotesViewFilter.ALL).first().count { it.id == noteId })

        repository.deletePermanently(listOf(noteId))
        assertNull(repository.getNoteDetail(noteId))
        assertTrue(repository.searchNotes("Quarantine", statusFilter = SearchStatusFilter.ALL).isEmpty())
    }

    @Test
    fun `image import persists local copy and orphan cleanup respects remaining block references`() = runBlocking {
        val srcImage = File(context.cacheDir, "sample_source.png")
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        FileOutputStream(srcImage).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        val imported = repository.importImage(Uri.fromFile(srcImage)).getOrThrow()
        val storedFile = repository.resolveAttachmentFilePath(imported.relativePath)
        assertTrue(storedFile.exists())

        val note1 = repository.createNote(initialTitle = "Note With Image 1")
        val note2 = repository.createNote(initialTitle = "Note Sharing Same Image")

        repository.saveNoteGraph(
            note1,
            "Note With Image 1",
            listOf(NoteBlock(id = "img1", noteId = note1, type = BlockType.IMAGE, position = 0, text = "Diagram", attachmentId = imported.id))
        )
        repository.saveNoteGraph(
            note2,
            "Note Sharing Same Image",
            listOf(NoteBlock(id = "img2", noteId = note2, type = BlockType.IMAGE, position = 0, text = "Shared", attachmentId = imported.id))
        )

        // Deleting note1 must NOT delete the image file because note2 still references it
        repository.deletePermanently(listOf(note1))
        assertTrue(storedFile.exists())

        // Deleting note2 removes the last reference, so orphan cleanup removes the physical file
        repository.deletePermanently(listOf(note2))
        assertFalse(storedFile.exists())
    }

    @Test
    fun `markdown export and validated local backup and restore preserve full graph and reject tampered archives`() = runBlocking {
        val folder = repository.createFolder("Research", null, "plum", "bookmark").getOrThrow()
        val tag = repository.createOrGetTag("architecture")
        val noteId = repository.createNote(folderId = folder.id, initialTitle = "Backup Verification")
        repository.saveNoteGraph(
            noteId = noteId,
            title = "Backup Verification",
            blocks = listOf(
                NoteBlock(
                    id = "b1",
                    noteId = noteId,
                    type = BlockType.BODY,
                    position = 0,
                    text = "Offline ownership matters",
                    spans = listOf(InlineSpan(0, 7, InlineStyle.BOLD))
                ),
                NoteBlock(
                    id = "b2",
                    noteId = noteId,
                    type = BlockType.CHECKLIST,
                    position = 1,
                    text = "Checksum verified",
                    isChecked = true
                )
            )
        )
        repository.setNoteTags(noteId, listOf(tag.id))

        val detail = repository.getNoteDetail(noteId)!!
        val md = backupManager.renderMarkdown(detail)
        assertTrue(md.contains("# Backup Verification"))
        assertTrue(md.contains("**Offline** ownership matters"))
        assertTrue(md.contains("- [x] Checksum verified"))

        // Create full backup archive
        val backupFile = File(context.cacheDir, "verified_backup.zip")
        val backupUri = Uri.fromFile(backupFile)
        val manifest = backupManager.createFullBackup(backupUri).getOrThrow()
        assertEquals(1, manifest.notesCount)
        assertEquals(1, manifest.foldersCount)
        assertEquals(1, manifest.tagsCount)

        val validation = backupManager.validateBackup(backupUri)
        assertTrue(validation.isSuccess)

        // Wipe database and restore via REPLACE
        repository.deletePermanently(listOf(noteId))
        assertNull(repository.getNoteDetail(noteId))

        backupManager.restoreBackup(backupUri, BackupRestoreMode.REPLACE).getOrThrow()
        val restored = repository.getNoteDetail(noteId)
        assertNotNull(restored)
        assertEquals("Backup Verification", restored!!.note.title)
        assertEquals("Research", restored.note.folderName)
        assertEquals(1, repository.searchNotes("Checksum").size)

        // Tampered backup archive must fail validation without touching restored data
        val corruptZip = File(context.cacheDir, "corrupt_backup.zip")
        ZipOutputStream(FileOutputStream(corruptZip)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write("""{"archiveType":"silo_local_backup","formatVersion":1,"appVersion":"1.0.0","createdAt":1,"databaseSha256":"deadbeef","notesCount":1,"foldersCount":0,"tagsCount":0,"attachmentsCount":0}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("database.json"))
            zos.write("""{"formatVersion":1,"folders":[],"tags":[],"attachments":[],"notes":[],"blocks":[],"noteTags":[]}""".toByteArray())
            zos.closeEntry()
        }

        val corruptResult = backupManager.validateBackup(Uri.fromFile(corruptZip))
        assertTrue(corruptResult.isFailure)
        assertNotNull(repository.getNoteDetail(noteId))
    }

    @Test
    fun `session draft store recovers newer unfinished draft and ignores stale drafts`() = runBlocking {
        val block = NoteBlock(id = "d1", noteId = "n100", type = BlockType.BODY, position = 0, text = "Recovered unsaved line")
        draftStore.writeDraft("n100", "Draft Title", listOf(block))

        val recovered = draftStore.readDraftIfNewer("n100", committedUpdatedAt = 0L)
        assertNotNull(recovered)
        assertEquals("Draft Title", recovered!!.first)
        assertEquals("Recovered unsaved line", recovered.second.single().text)

        val stale = draftStore.readDraftIfNewer("n100", committedUpdatedAt = Long.MAX_VALUE)
        assertNull(stale)
    }
}
