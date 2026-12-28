package com.example.notes.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Keep the mapping even after a note becomes private or is deleted. An older
// remote copy must never be re-imported as a new, unlocked local note.
@Entity(tableName = "sync_links", indices = [Index(value = ["remoteId"], unique = true)])
data class SyncLink(@PrimaryKey val noteId: Long, val remoteId: String)
