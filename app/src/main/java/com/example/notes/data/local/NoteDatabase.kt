package com.example.notes.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [NoteEntity::class, TagEntity::class, NoteTagCrossRef::class, TodoEntity::class, SyncLink::class], version = 5, exportSchema = false)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun todoDao(): TodoDao

    companion object {
        @Volatile
        private var INSTANCE: NoteDatabase? = null

        fun getDatabase(context: Context): NoteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NoteDatabase::class.java,
                    "notes_database"
                )
                .addCallback(DatabaseCallback())
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
                INSTANCE = instance
                instance
            }
        }

        /** Adds the page-skin column without wiping existing notes. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN skin INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Room wraps the upgrade in a transaction. A failed encryption aborts it.
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val names = VaultFields.columns
                var last = Long.MIN_VALUE
                while (true) {
                    val row = db.query("SELECT id, ${names.joinToString()} FROM notes " +
                        "WHERE isLocked = 1 AND id > ? ORDER BY id LIMIT 1", arrayOf(last)).use { c ->
                        if (!c.moveToFirst()) null else {
                            last = c.getLong(0)
                            names.mapIndexed { i, name ->
                                c.getString(i + 1)?.let {
                                    if (i >= 2) VaultMedia.protect(it)
                                    VaultFields.seal(name, it)
                                }
                            }
                        }
                    } ?: break
                    db.execSQL("UPDATE notes SET ${names.joinToString { "$it = ?" }} WHERE id = ?",
                        row.toTypedArray<Any?>() + last)
                }
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE sync_links (noteId INTEGER NOT NULL PRIMARY KEY, remoteId TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX index_sync_links_remoteId ON sync_links(remoteId)")
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                // Insert some default tags with beautiful colors (ARGB hex mapped to int)
                // Work: -1512723 (0xFFE8EAED)
                // Personal: -2642181 (0xFFD7AEFB)
                // Ideas: -72457 (0xFFFEEFC3)
                // Important: -881790 (0xFFF28B82)
                db.execSQL("INSERT OR IGNORE INTO tags (name, color) VALUES ('Work', -1512723)")
                db.execSQL("INSERT OR IGNORE INTO tags (name, color) VALUES ('Personal', -2642181)")
                db.execSQL("INSERT OR IGNORE INTO tags (name, color) VALUES ('Ideas', -72457)")
                db.execSQL("INSERT OR IGNORE INTO tags (name, color) VALUES ('Important', -881790)")
            }
        }
    }
}
