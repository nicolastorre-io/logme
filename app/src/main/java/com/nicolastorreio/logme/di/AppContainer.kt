package com.nicolastorreio.logme.di

import android.content.Context
import com.nicolastorreio.logme.data.AppPreferences
import com.nicolastorreio.logme.data.db.LogmeDatabase
import com.nicolastorreio.logme.data.repository.NotationRepository
import com.nicolastorreio.logme.data.repository.NotebookRepository
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.reminder.ReminderScheduler
import com.nicolastorreio.logme.security.KeyVault
import com.nicolastorreio.logme.security.SessionManager
import java.io.File

/** What lives as long as the app process, locked or not. Built by hand in LogmeApp (no DI framework). */
class AppContainer(context: Context) {
    val vault = KeyVault(File(context.noBackupFilesDir, "vault.bin"))
    val preferences = AppPreferences(context)
    val reminderScheduler = ReminderScheduler(context)
    val session = SessionManager(
        context = context,
        vault = vault,
        onReset = {
            reminderScheduler.cancelAll()
            preferences.clear()
        },
    )
}

/** What exists only while the app is unlocked: the open database and its repositories. */
class DataContainer(private val database: LogmeDatabase, private val sqlcipherKey: ByteArray) {
    val notebookRepository = NotebookRepository(database.notebookDao())
    val variableRepository = VariableRepository(database.variableDao(), database.notationDao(), notebookRepository.hiddenRevealed)
    val notationRepository = NotationRepository(database.notationDao(), variableRepository)

    fun close() {
        database.close()
        sqlcipherKey.fill(0)
    }
}
