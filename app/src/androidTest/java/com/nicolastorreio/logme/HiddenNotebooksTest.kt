package com.nicolastorreio.logme

import android.content.Context
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nicolastorreio.logme.data.db.LogmeDatabase
import com.nicolastorreio.logme.data.db.NotationEntity
import com.nicolastorreio.logme.data.repository.NotebookRepository
import com.nicolastorreio.logme.data.repository.SaveResult
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableType
import com.nicolastorreio.logme.security.SqlCipherKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The `hidden` column on the real encrypted database: what a version 1 logbook becomes, and who sees what is hidden. */
@RunWith(AndroidJUnit4::class)
class HiddenNotebooksTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val fileName = "hidden-test.db"

    private fun key() = SqlCipherKey.fromRawKey(ByteArray(32) { (it * 5 + 3).toByte() })

    @Before
    @After
    fun deleteDatabase() {
        context.deleteDatabase(fileName)
    }

    @Test
    fun aVersion1LogbookKeepsItsNotebooksAndNoneIsHidden() = runBlocking {
        System.loadLibrary("sqlcipher")
        val file = context.getDatabasePath(fileName)
        file.parentFile?.mkdirs()
        val helper = MigrationTestHelper(instrumentation, file, SQLCipherDriver(key(), null, null), LogmeDatabase::class)

        // The logbook as the first release of the app wrote it.
        val version1 = helper.createDatabase(1)
        version1.execSQL("INSERT INTO notebook (name, reminder_minutes, created_at) VALUES ('Health', 1200, 5)")
        version1.close()

        // The schema after the migrations is the one the app expects…
        helper.runMigrationsAndValidate(LATEST_VERSION, emptyList()).close()

        // …and the app opens it, with what was recorded.
        val database = LogmeDatabase.open(context, key(), fileName)
        val notebooks = database.notebookDao().observeNotebooks().first()
        database.close()

        assertEquals(listOf("Health"), notebooks.map { it.name })
        assertEquals(listOf(1200), notebooks.map { it.reminderMinutes })
        assertEquals(listOf(false), notebooks.map { it.hidden })
    }

    @Test
    fun aHiddenNotebookOnlyShowsOnceRevealed() = runBlocking {
        val database = LogmeDatabase.open(context, key(), fileName)
        val repository = NotebookRepository(database.notebookDao())
        repository.save(Notebook(name = "Health"))
        val secret = (repository.save(Notebook(name = "Secret", hidden = true)) as SaveResult.Saved).id

        assertEquals(listOf("Health"), repository.observeNotebooks().first().map { it.name })
        assertNull(repository.getNotebook(secret))

        repository.revealHidden()
        assertEquals(listOf("Health", "Secret"), repository.observeNotebooks().first().map { it.name })
        assertNotNull(repository.getNotebook(secret))

        repository.concealHidden()
        assertEquals(listOf("Health"), repository.observeNotebooks().first().map { it.name })

        // A new session (the app unlocked again) starts with the hidden notebooks hidden.
        assertEquals(listOf("Health"), NotebookRepository(database.notebookDao()).observeNotebooks().first().map { it.name })
        database.close()
    }

    @Test
    fun aVariableOnlyHiddenNotebooksUseIsHiddenWithThem() = runBlocking {
        val database = LogmeDatabase.open(context, key(), fileName)
        val notebooks = NotebookRepository(database.notebookDao())
        val variables = VariableRepository(database.variableDao(), database.notationDao(), notebooks.hiddenRevealed)
        suspend fun variable(name: String) = (variables.save(Variable(name = name, type = VariableType.TEXT)) as SaveResult.Saved).id
        suspend fun visibleNames() = variables.observeVariables().first().map { it.name }

        val both = variable("Both")
        val onlyHidden = variable("Only hidden")
        val filledInHidden = variable("Filled in hidden")
        val filledInVisible = variable("Filled in visible")
        variable("Unused")
        val health = (notebooks.save(Notebook(name = "Health", variableIds = listOf(both))) as SaveResult.Saved).id
        val secret = (
            notebooks.save(Notebook(name = "Secret", variableIds = listOf(both, onlyHidden, filledInVisible), hidden = true)) as SaveResult.Saved
            ).id
        // Notations of variables the notebook no longer follows still count as a use.
        fun notation(notebookId: Long, variableId: Long) =
            NotationEntity(notebookId = notebookId, variableId = variableId, recordedAt = 1_000, valueNum = null, valueText = "x")
        database.notationDao().insertAll(listOf(notation(secret, filledInHidden), notation(health, filledInVisible)))

        assertEquals(listOf("Both", "Filled in visible", "Unused"), visibleNames())

        notebooks.revealHidden()
        assertEquals(listOf("Both", "Filled in hidden", "Filled in visible", "Only hidden", "Unused"), visibleNames())

        // Once the notebook is no longer hidden, neither are its variables.
        notebooks.concealHidden()
        notebooks.save(Notebook(id = secret, name = "Secret", variableIds = listOf(both, onlyHidden, filledInVisible)))
        assertEquals(listOf("Both", "Filled in hidden", "Filled in visible", "Only hidden", "Unused"), visibleNames())
        database.close()
    }

    private companion object {
        const val LATEST_VERSION = 2
    }
}
