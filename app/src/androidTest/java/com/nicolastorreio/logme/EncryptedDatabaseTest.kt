package com.nicolastorreio.logme

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nicolastorreio.logme.data.db.LogmeDatabase
import com.nicolastorreio.logme.data.db.NotationEntity
import com.nicolastorreio.logme.data.db.NotebookEntity
import com.nicolastorreio.logme.data.db.VariableEntity
import com.nicolastorreio.logme.domain.model.VariableType
import com.nicolastorreio.logme.security.SqlCipherKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The real SQLCipher driver under Room, on a device: the file is encrypted and only the key opens it. */
@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val fileName = "encryption-test.db"
    private val marker = "SecretNotebookName"

    private fun key(seed: Int) = SqlCipherKey.fromRawKey(ByteArray(32) { (it * 7 + seed).toByte() })

    private fun databaseFiles(): List<File> {
        val main = context.getDatabasePath(fileName)
        return listOf(main, File(main.path + "-wal"), File(main.path + "-journal")).filter { it.exists() }
    }

    @Before
    @After
    fun deleteDatabase() {
        context.deleteDatabase(fileName)
    }

    private fun writeMarker() = runBlocking {
        val database = LogmeDatabase.open(context, key(1), fileName)
        database.notebookDao().insertNotebook(NotebookEntity(name = marker, reminderMinutes = null, createdAt = 0))
        database.close()
    }

    @Test
    fun dataIsReadBackWithTheSameKey() = runBlocking {
        writeMarker()

        val reopened = LogmeDatabase.open(context, key(1), fileName)
        val notebooks = reopened.notebookDao().observeNotebooks().first()
        reopened.close()

        assertEquals(listOf(marker), notebooks.map { it.name })
    }

    @Test
    fun theFileOnDiskIsNotReadable() {
        writeMarker()

        val files = databaseFiles()
        assertTrue("the database file exists", files.isNotEmpty())
        for (file in files) {
            val bytes = file.readBytes()
            val text = String(bytes, Charsets.ISO_8859_1)
            assertFalse("${file.name} is a plain SQLite file", text.startsWith("SQLite format 3"))
            assertFalse("${file.name} contains the notebook name in clear", text.contains(marker))
            assertFalse("${file.name} contains a table name in clear", text.contains("notebook_variable"))
        }
    }

    @Test
    fun aWrongKeyCannotOpenTheDatabase() {
        writeMarker()

        val wrong = LogmeDatabase.open(context, key(2), fileName)
        assertThrows(Exception::class.java) {
            runBlocking { wrong.notebookDao().observeNotebooks().first() }
        }
        try {
            wrong.close()
        } catch (e: Exception) {
            // Closing a database that never opened may fail too: not what this test is about.
        }
    }

    @Test
    fun foreignKeysProtectTheHistory() = runBlocking {
        val database = LogmeDatabase.open(context, key(1), fileName)
        val notebookId = database.notebookDao().insertNotebook(NotebookEntity(name = "Health", reminderMinutes = null, createdAt = 0))
        val variableId = database.variableDao().insertVariable(
            VariableEntity(
                name = "Weight",
                type = VariableType.FLOAT,
                multiple = false,
                unit = "kg",
                minValue = null,
                maxValue = null,
                archived = false,
                createdAt = 0,
            ),
        )
        database.notationDao().insertAll(
            listOf(NotationEntity(notebookId = notebookId, variableId = variableId, recordedAt = 1_000, valueNum = 72.5, valueText = null)),
        )

        // A variable with notations can't be deleted…
        val deleteVariable = runCatching { database.variableDao().deleteVariable(variableId) }
        assertTrue(deleteVariable.isFailure)
        assertNotNull(database.variableDao().getVariable(variableId))

        // …and deleting the notebook takes its notations with it.
        database.notebookDao().deleteNotebook(notebookId)
        assertEquals(0, database.notationDao().countForVariable(variableId))
        database.close()
    }
}
