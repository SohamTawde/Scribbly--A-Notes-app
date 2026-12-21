package com.example.notes.ui.main

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.notes.data.NoteRepositoryImpl
import com.example.notes.data.local.*
import com.example.notes.ui.components.processImageWithMlKit
import com.example.notes.ui.screens.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class MainScreenTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun vaultSearchTagsAndTasks() {
        val db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        try {
            runBlocking {
                val repo = NoteRepositoryImpl(db.noteDao(), db.todoDao())
                repo.addTag(TagEntity("Trip", 1))
                val note = NoteEntity(title="Weekend", content="train tickets", color=1)
                val id = repo.saveNote(note,listOf("Trip"))
                assertEquals(id,repo.searchNotes("tickets","Trip").first().single().note.id)
                repo.saveNote(note.copy(id=id,isLocked=true), listOf("Trip"))
                assertTrue(repo.searchNotes("tickets").first().isEmpty())
                assertTrue(repo.getNotes().first().isEmpty())
                assertNotEquals(note.title,db.noteDao().getNoteById(id)!!.note.title)
                assertEquals(note.content,repo.getLockedNotes().first().single().note.content)
                repo.saveNote(repo.getNoteById(id)!!.note.copy(isLocked=false),listOf("Trip"))
                assertEquals(note.title,repo.getNotes().first().single().note.title)
                val task = TodoEntity(title="Train",latitude=51.5,longitude=-0.12)
                val taskId = repo.saveTodo(task)
                assertEquals(taskId,repo.getActiveTodosWithLocation().single().id)
                repo.updateTodoCompletion(taskId,true)
                assertTrue(repo.getActiveTodosWithLocation().isEmpty())
            }
        } finally { db.close() }
    }

    @Test fun scheduledReminder() {
        // Use a separate app ID so the test never inserts tasks in a real library.
        org.junit.Assume.assumeTrue(context.packageName.endsWith(".qa"))
        val app = context.applicationContext as com.example.notes.NotesApplication
        val notifications = app.getSystemService(android.app.NotificationManager::class.java)
        org.junit.Assume.assumeTrue(notifications.areNotificationsEnabled())
        runBlocking {
            val task = TodoEntity(title="Scribbly reminder test",dueDate=System.currentTimeMillis()+2500)
            val saved = task.copy(id=app.repository.saveTodo(task))
            try {
                com.example.notes.data.sendNotification(app,saved.id,saved.title,"Test station")
                kotlinx.coroutines.withTimeout(5000) {
                    while (notifications.activeNotifications.none { it.tag=="task-"+saved.id })
                        kotlinx.coroutines.delay(100)
                }
                com.example.notes.data.TaskReminder.cancel(app,saved.id)
                kotlinx.coroutines.withTimeout(5000) {
                    while (notifications.activeNotifications.any { it.tag=="task-"+saved.id })
                        kotlinx.coroutines.delay(100)
                }
                com.example.notes.data.TaskReminder.schedule(app,saved.copy(dueDate=System.currentTimeMillis()+3500))
                kotlinx.coroutines.withTimeout(90000) {
                    while (notifications.activeNotifications.none { it.tag=="task-"+saved.id })
                        kotlinx.coroutines.delay(500)
                }
            } finally {
                com.example.notes.data.TaskReminder.cancel(app,saved.id)
                app.repository.deleteTodo(saved)
            }
        }
    }

    @Test fun writingTools() {
        assertEquals("Xylophone rehearsal", generateSmartTitle("- [x] Xylophone rehearsal"))
        assertEquals("Hello.", polishTextForClarity(" hello "))
        assertEquals("- [X] done\n- [ ] next", convertTextToBullets("- [X] done\nnext"))
        assertEquals(3,summarizeText("First sentence. Second sentence. Third sentence. Fourth sentence.").lines().size)
    }

    @Test fun cameraUriAndOcr() {
        val (uri,file) = createCameraImageUri(context)
        try {
            val bitmap = Bitmap.createBitmap(900,230,Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            Canvas(bitmap).drawText("Home at the end",50f,140f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=80f })
            context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG,98,it) }
            val ready = CountDownLatch(1)
            var result = ""
            processImageWithMlKit(context,uri) { result=it; ready.countDown() }
            assertTrue(ready.await(25,TimeUnit.SECONDS))
            assertEquals("Home at the end", result)
            val original = file.readBytes()
            VaultMedia.protect(file.absolutePath)
            assertFalse(file.readBytes().contentEquals(original))
        } finally { file.delete() }
    }
}
