package app.silo.notes.data.local

import android.content.Context
import app.silo.notes.domain.model.BlockPayload
import app.silo.notes.domain.model.BlockType
import app.silo.notes.domain.model.InlineSpan
import app.silo.notes.domain.model.NoteBlock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class DraftBlockRecord(
    val id: String,
    val typeKey: String,
    val position: Int,
    val text: String,
    val spans: List<InlineSpan> = emptyList(),
    val isChecked: Boolean = false,
    val attachmentId: String? = null
)

@Serializable
data class SessionDraftPayload(
    val schemaVersion: Int = BlockPayload.CURRENT_SCHEMA_VERSION,
    val noteId: String,
    val title: String,
    val savedAt: Long,
    val blocks: List<DraftBlockRecord>
)

/**
 * Lightweight crash-recovery journal written atomically to app-private storage whenever an edit
 * occurs, and cleared once the Room transaction commits. Protects unfinished editing sessions
 * against sudden OS process termination without overwriting newer committed data.
 */
@Singleton
class SessionDraftStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val draftsDir: File
        get() = File(context.filesDir, "session_drafts").apply { mkdirs() }

    private fun draftFile(noteId: String): File =
        File(draftsDir, "$noteId.json")

    suspend fun writeDraft(noteId: String, title: String, blocks: List<NoteBlock>) =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = SessionDraftPayload(
                    noteId = noteId,
                    title = title,
                    savedAt = System.currentTimeMillis(),
                    blocks = blocks.mapIndexed { idx, block ->
                        DraftBlockRecord(
                            id = block.id,
                            typeKey = block.type.storageKey,
                            position = idx,
                            text = block.text,
                            spans = block.spans,
                            isChecked = block.isChecked,
                            attachmentId = block.attachmentId
                        )
                    }
                )
                val target = draftFile(noteId)
                val tmp = File(draftsDir, "$noteId.tmp")
                tmp.writeText(json.encodeToString(payload))
                if (!tmp.renameTo(target)) {
                    target.writeText(json.encodeToString(payload))
                    tmp.delete()
                }
            }
        }

    suspend fun readDraftIfNewer(noteId: String, committedUpdatedAt: Long): Pair<String, List<NoteBlock>>? =
        withContext(Dispatchers.IO) {
            val file = draftFile(noteId)
            if (!file.exists()) return@withContext null
            runCatching {
                val payload = json.decodeFromString<SessionDraftPayload>(file.readText())
                if (payload.savedAt > committedUpdatedAt) {
                    val blocks = payload.blocks.mapIndexed { idx, rec ->
                        NoteBlock(
                            id = rec.id,
                            noteId = noteId,
                            type = BlockType.fromStorageKey(rec.typeKey),
                            position = idx,
                            text = rec.text,
                            spans = rec.spans,
                            isChecked = rec.isChecked,
                            attachmentId = rec.attachmentId,
                            updatedAt = payload.savedAt
                        )
                    }
                    payload.title to blocks
                } else {
                    file.delete()
                    null
                }
            }.getOrNull()
        }

    suspend fun clearDraft(noteId: String) = withContext(Dispatchers.IO) {
        runCatching { draftFile(noteId).delete() }
        Unit
    }
}
