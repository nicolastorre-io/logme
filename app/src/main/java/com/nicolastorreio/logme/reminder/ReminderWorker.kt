package com.nicolastorreio.logme.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.nicolastorreio.logme.MainActivity
import com.nicolastorreio.logme.R

/**
 * Posts the daily reminder of one notebook. The text is the same for every notebook: the database is
 * locked when this runs, and a notebook name must not show on the lock screen anyway.
 */
class ReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val notebookId = inputData.getLong(KEY_NOTEBOOK_ID, -1)
        val context = applicationContext
        val notifications = NotificationManagerCompat.from(context)
        if (notebookId < 0 || !notifications.areNotificationsEnabled()) return Result.success()

        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val openApp = PendingIntent.getActivity(
            context,
            notebookId.toInt(),
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_NOTEBOOK_ID, notebookId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_edit)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(context.getString(R.string.reminder_text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        try {
            notifications.notify(notebookId.toInt(), notification)
        } catch (e: SecurityException) {
            // The notification permission was withdrawn between the check and the post.
        }
        return Result.success()
    }

    companion object {
        const val KEY_NOTEBOOK_ID = "notebook_id"
        private const val CHANNEL_ID = "reminders"
    }
}
