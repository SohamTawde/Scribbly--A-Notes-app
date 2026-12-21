package com.example.notes.data

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.notes.NotesApplication
import com.example.notes.data.local.TodoEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class TaskReminder : BroadcastReceiver() {
    companion object {
        private fun alarm(context: Context, id: Long, flag: Int) = PendingIntent.getBroadcast(
            context, 0, Intent(context, TaskReminder::class.java).apply {
                data = Uri.parse("scribbly://task/$id")
            }, flag or PendingIntent.FLAG_IMMUTABLE
        )

        fun cancel(context: Context, id: Long) {
            alarm(context,id,PendingIntent.FLAG_NO_CREATE)?.let {
                context.getSystemService(AlarmManager::class.java).cancel(it)
                it.cancel()
            }
            context.getSystemService(NotificationManager::class.java).cancel("task-$id",0)
        }

        fun schedule(context: Context, todo: TodoEntity) {
            cancel(context,todo.id)
            val due = todo.dueDate ?: return
            if (todo.isCompleted || due <= System.currentTimeMillis()) return
            // Inexact delivery works without special exact-alarm access.
            context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, due, alarm(context,todo.id,PendingIntent.FLAG_UPDATE_CURRENT)!!
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as NotesApplication
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    val now = System.currentTimeMillis()
                    app.repository.getTodos().first().filterNot { it.isCompleted }.forEach {
                        if ((it.dueDate ?: 0) > now) schedule(app,it)
                        if (it.latitude != null && it.longitude != null) GeofenceHelper(app).addGeofence(it)
                    }
                } else {
                    val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return@launch
                    val task = app.repository.getTodoById(id) ?: return@launch
                    if (!task.isCompleted && (task.dueDate ?: Long.MAX_VALUE) <= System.currentTimeMillis())
                        sendNotification(app,id,task.title)
                }
            } finally { pending.finish() }
        }
    }
}
