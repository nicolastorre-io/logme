package com.nicolastorreio.logme.reminder

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * One daily WorkManager job per notebook that has a reminder. WorkManager keeps its jobs across
 * reboots by itself, so reminders work while the database is locked; only the notebook id is given
 * to it, never a name.
 */
class ReminderScheduler(private val context: Context) {

    /** (Re)schedules the reminder of a notebook at [minutesAfterMidnight], every day. */
    fun schedule(notebookId: Long, minutesAfterMidnight: Int, now: LocalDateTime = LocalDateTime.now()) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntilNext(minutesAfterMidnight, now).toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_NOTEBOOK_ID to notebookId))
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(workName(notebookId), ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    fun cancel(notebookId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(notebookId))
    }

    fun cancelAll() {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
    }

    private fun workName(notebookId: Long) = "reminder-$notebookId"

    companion object {
        private const val TAG = "reminder"

        /** Time left until the next occurrence of that time of day (tomorrow when it has passed today). */
        fun delayUntilNext(minutesAfterMidnight: Int, now: LocalDateTime): Duration {
            val time = LocalTime.of(minutesAfterMidnight / 60, minutesAfterMidnight % 60)
            val today = now.toLocalDate().atTime(time)
            val next = if (today.isAfter(now)) today else today.plusDays(1)
            return Duration.between(now, next)
        }
    }
}
