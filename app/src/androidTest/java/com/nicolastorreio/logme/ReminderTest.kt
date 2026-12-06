package com.nicolastorreio.logme

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.nicolastorreio.logme.reminder.ReminderScheduler
import com.nicolastorreio.logme.reminder.ReminderWorker
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The reminder of a notebook: scheduled as a daily job, and its notification says nothing about the notebook. */
@RunWith(AndroidJUnit4::class)
class ReminderTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val scheduler = ReminderScheduler(context)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val notebookId = 4242L

    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After
    fun cleanUp() {
        scheduler.cancelAll()
        notificationManager.cancelAll()
    }

    private fun reminderJobs() = WorkManager.getInstance(context).getWorkInfosForUniqueWork("reminder-$notebookId").get()

    @Test
    fun aReminderIsOneDailyJobThatCancelRemoves() {
        scheduler.schedule(notebookId, minutesAfterMidnight = 20 * 60)
        scheduler.schedule(notebookId, minutesAfterMidnight = 21 * 60)
        assertEquals(listOf(WorkInfo.State.ENQUEUED), reminderJobs().filter { !it.state.isFinished }.map { it.state })

        scheduler.cancel(notebookId)
        assertTrue(reminderJobs().all { it.state.isFinished })
    }

    @Test
    fun theNotificationOpensTheAppAndNamesNothing() = runTest {
        val worker = TestListenableWorkerBuilder<ReminderWorker>(context)
            .setInputData(workDataOf(ReminderWorker.KEY_NOTEBOOK_ID to notebookId))
            .build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())

        val posted = notificationManager.activeNotifications.single { it.id == notebookId.toInt() }.notification
        assertEquals("logme", posted.extras.getCharSequence("android.title").toString())
        assertEquals("Time to fill in your notebook.", posted.extras.getCharSequence("android.text").toString())
        assertFalse(posted.contentIntent == null)
    }
}
