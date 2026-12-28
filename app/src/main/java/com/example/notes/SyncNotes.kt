package com.example.notes

import android.content.Context
import android.webkit.JavascriptInterface
import androidx.room.withTransaction
import com.example.notes.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Used only by the bundled account view. No vault, file access or deletion API. */
class SyncNotes(context: Context) {
    private val database = NoteDatabase.getDatabase(context.applicationContext)
    private val dao = database.noteDao()
    private val palette = linkedMapOf(
        "lemon" to 0xFFFFEB91.toInt(), "mint" to 0xFFCBF1DE.toInt(),
        "lilac" to 0xFFE0D0FF.toInt(), "pink" to 0xFFFFD2DF.toInt(),
        "blue" to 0xFFC9E7FF.toInt(), "peach" to 0xFFFFD9B9.toInt()
    )

    private suspend fun snapshot(): JSONArray {
        val result = JSONArray()
        val links = dao.syncLinks().associateBy { it.noteId }
        for ((note,tags) in dao.syncText()) {
            val link = links[note.id] ?: SyncLink(note.id, UUID.randomUUID().toString()).also { dao.addSyncLink(it) }
            val color = palette.entries.find { it.value == note.color }?.key ?: "lemon"
            result.put(JSONObject()
                .put("id", link.remoteId).put("type","text")
                .put("title",note.title).put("body",note.content)
                .put("state",if (note.isArchived) "archive" else "active")
                .put("updated",note.updatedAt).put("pinned",note.isPinned)
                .put("color",color).put("media","").put("items",JSONArray())
                .put("tags",JSONArray(tags.map { it.name }.sorted())))
        }
        return result
    }

    @JavascriptInterface
    fun readNotes(): String = runCatching {
        runBlocking(Dispatchers.IO) { database.withTransaction { snapshot().toString() } }
    }.getOrDefault("null")

    @JavascriptInterface
    fun applyNotes(payload: String, expected: String): Boolean = runCatching {
        val writes = JSONArray(payload)
        runBlocking(Dispatchers.IO) {
            database.withTransaction {
                // Re-read in the same transaction, including locks changed during the request.
                check(snapshot().toString() == JSONArray(expected).toString())
                val links = dao.syncLinks().associateBy { it.remoteId }
                val eligible = dao.syncText().associateBy { it.note.id }
                for (i in 0 until writes.length()) {
                    val row = writes.getJSONObject(i)
                    val key = row.getString("id")
                    require(UUID.fromString(key).toString() == key && row.getString("type") == "text")
                    require(row.getString("state") in listOf("active","archive"))
                    require(row.getString("media").isEmpty() && row.getJSONArray("items").length() == 0)
                    val link = links[key]
                    val old = if (link == null) null else eligible[link.noteId]?.note ?: continue
                    val color = palette.getValue(row.getString("color"))
                    val note = (old ?: NoteEntity(title = "", content = "", color = color)).copy(
                        title = row.getString("title"), content = row.getString("body"),
                        color = if (old != null && old.color !in palette.values && row.getString("color") == "lemon") old.color else color,
                        isArchived = row.getString("state") == "archive", isPinned = row.getBoolean("pinned"),
                        updatedAt = row.getLong("updated")
                    )
                    val id = if (old != null) {
                        check(dao.updateNote(note) == 1)
                        note.id
                    } else {
                        dao.insertNote(note).also { dao.addSyncLink(SyncLink(it, key)) }
                    }
                    dao.clearNoteTags(id)
                    val tags = row.getJSONArray("tags")
                    for (j in 0 until tags.length()) {
                        val name = tags.getString(j)
                        dao.insertTag(TagEntity(name, color))
                        dao.insertNoteTagCrossRef(NoteTagCrossRef(id, name))
                    }
                }
            }
        }
        true
    }.getOrDefault(false)
}
