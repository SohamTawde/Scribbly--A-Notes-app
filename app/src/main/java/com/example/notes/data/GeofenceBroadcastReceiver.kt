package com.example.notes.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.notes.MainActivity
import com.example.notes.NotesApplication
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GeofenceBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return
        if (geofencingEvent.hasError()) {
            Log.e("GeofenceReceiver", "GeofencingEvent error code: ${geofencingEvent.errorCode}")
            return
        }

        val geofenceTransition = geofencingEvent.geofenceTransition
        if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {
            val triggeringGeofences = geofencingEvent.triggeringGeofences ?: return

            // Use goAsync to process database query asynchronously in BroadcastReceiver
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? NotesApplication
                    val repository = app?.repository

                    for (geofence in triggeringGeofences) {
                        val todoId = geofence.requestId.toLongOrNull() ?: continue
                        val todo = repository?.getTodoById(todoId)
                        if (todo != null && !todo.isCompleted) {
                            sendNotification(context, todo.id, todo.title, todo.locationName ?: "your set location")
                        }
                    }
                } catch (e: Exception) {
                    Log.e("GeofenceReceiver", "Error retrieving todo or sending notification", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

}

internal fun sendNotification(context: Context, id: Long, title: String, location: String? = null) {
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
        != android.content.pm.PackageManager.PERMISSION_GRANTED) return
    val channelId = if (location == null) "task_due" else "todo_geofence_channel"
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            if (location == null) "Task reminders" else "Location reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = if (location == null) "Tasks that are due" else "Nearby tasks"
        }
        notificationManager.createNotificationChannel(channel)
    }

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(if (location == null) "Task due" else "Task nearby")
        .setContentText(if (location == null) title else "$title · $location")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()

    notificationManager.notify("task-$id", 0, notification)
}
