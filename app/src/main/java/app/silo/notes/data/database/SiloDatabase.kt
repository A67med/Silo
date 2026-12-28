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
    version = 2,
    exportSchema = true
)
abstract class SiloDatabase : RoomDatabase() {
    abstract fun siloDao(): SiloDao

    companion object {
        const val DATABASE_NAME = "silo_notes.db"

        /**
         * Non-destructive migration from v1.0.0 (schema v1) to v2.0.0 (schema v2):
         * Adds the `is_locked` privacy flag to `notes` while preserving all user notes,
         * blocks, attachments, folders, tags, and FTS search index rows intact.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN is_locked INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Explicit non-destructive migration registry. Every schema revision appends a verified
         * [Migration] here; destructive fallback is never enabled.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2
        )
    }
}
