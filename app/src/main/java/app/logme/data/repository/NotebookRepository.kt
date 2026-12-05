package app.logme.data.repository

import app.logme.data.db.NotebookDao
import app.logme.data.db.NotebookEntity
import app.logme.domain.model.Notebook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class NotebookRepository(private val notebookDao: NotebookDao) {

    /** Every notebook with the ids of the variables it follows, sorted by name. */
    fun observeNotebooks(): Flow<List<Notebook>> =
        combine(notebookDao.observeNotebooks(), notebookDao.observeNotebookVariables()) { notebooks, links ->
            val variablesByNotebook = links.groupBy({ it.notebookId }, { it.variableId })
            notebooks.map { Notebook(it.id, it.name, it.reminderMinutes, variablesByNotebook[it.id].orEmpty()) }
        }

    suspend fun getNotebook(id: Long): Notebook? =
        notebookDao.getNotebook(id)?.let { Notebook(it.id, it.name, it.reminderMinutes, notebookDao.getVariableIds(id)) }

    suspend fun save(notebook: Notebook): SaveResult {
        val sameName = notebookDao.findIdByName(notebook.name)
        if (sameName != null && sameName != notebook.id) return SaveResult.NameTaken
        val createdAt = notebookDao.getNotebook(notebook.id)?.createdAt ?: System.currentTimeMillis()
        val id = notebookDao.saveNotebook(
            NotebookEntity(notebook.id, notebook.name, notebook.reminderMinutes, createdAt),
            notebook.variableIds.distinct(),
        )
        return SaveResult.Saved(id)
    }

    /** Deletes the notebook and every notation recorded in it. */
    suspend fun delete(id: Long) = notebookDao.deleteNotebook(id)
}
