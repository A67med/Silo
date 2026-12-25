package app.silo.notes.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.silo.notes.data.dao.SiloDao
import app.silo.notes.data.entities.FolderEntity
import app.silo.notes.data.entities.ImageAttachmentEntity
import app.silo.notes.data.entities.NoteBlockEntity
import app.silo.notes.data.entities.NoteEntity
import app.silo.notes.data.entities.NoteSearchFtsEntity
import app.silo.notes.data.entities.NoteTagCrossRef
import app.silo.notes.data.entities.TagEntity

@Database(
    entities = [
        FolderEntity::class,
        ImageAttachmentEntity::class,
        NoteEntity::class,
        NoteBlockEntity::class,
        TagEntity::class,
        NoteTagCrossRef::class,
        NoteSearchFtsEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class SiloDatabase : RoomDatabase() {
    abstract fun siloDao(): SiloDao

    companion object {
        const val DATABASE_NAME = "silo_notes.db"

        /**
         * Explicit non-destructive migration registry. Every future schema revision MUST append
         * a verified [Migration] here rather than enabling destructive fallback.
         */
        val ALL_MIGRATIONS: Array<Migration> = emptyArray()

        /**
         * Example non-destructive migration helper kept under unit test coverage to verify
         * Room migration safety invariants when evolving schema versions.
         */
        val NO_OP_1_TO_2_PREVIEW = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive placeholder verifying preservation of user notes during upgrades.
            }
        }
    }
}
