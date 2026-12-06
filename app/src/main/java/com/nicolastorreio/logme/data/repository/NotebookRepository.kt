package com.nicolastorreio.logme.data.repository

import com.nicolastorreio.logme.data.db.NotebookDao
import com.nicolastorreio.logme.data.db.NotebookEntity
import com.nicolastorreio.logme.domain.model.Notebook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * The notebooks the user may see. A hidden notebook is left out until [revealHidden]; this repository
 * lives as long as the unlocked session, so they are hidden again at each lock.
 */
class NotebookRepository(private val notebookDao: NotebookDao) {
    private val _hiddenRevealed = MutableStateFlow(false)
    val hiddenRevealed: StateFlow<Boolean> = _hiddenRevealed.asStateFlow()

    /** To call only once the user has given the passphrase and biometrics again. */
    fun revealHidden() {
        _hiddenRevealed.value = true
    }

    fun concealHidden() {
        _hiddenRevealed.value = false
    }

    /** The notebooks with the ids of the variables they follow, sorted by name. */
    fun observeNotebooks(): Flow<List<Notebook>> =
        combine(notebookDao.observeNotebooks(), notebookDao.observeNotebookVariables(), _hiddenRevealed) { notebooks, links, revealed ->
            val variablesByNotebook = links.groupBy({ it.notebookId }, { it.variableId })
            notebooks
                .filter { revealed || !it.hidden }
                .map { Notebook(it.id, it.name, it.reminderMinutes, variablesByNotebook[it.id].orEmpty(), it.hidden) }
        }

    suspend fun getNotebook(id: Long): Notebook? =
        notebookDao.getNotebook(id)
            ?.takeIf { _hiddenRevealed.value || !it.hidden }
            ?.let { Notebook(it.id, it.name, it.reminderMinutes, notebookDao.getVariableIds(id), it.hidden) }

    suspend fun save(notebook: Notebook): SaveResult {
        val sameName = notebookDao.findIdByName(notebook.name)
        if (sameName != null && sameName != notebook.id) return SaveResult.NameTaken
        val createdAt = notebookDao.getNotebook(notebook.id)?.createdAt ?: System.currentTimeMillis()
        val id = notebookDao.saveNotebook(
            NotebookEntity(notebook.id, notebook.name, notebook.reminderMinutes, createdAt, notebook.hidden),
            notebook.variableIds.distinct(),
        )
        return SaveResult.Saved(id)
    }

    /** Deletes the notebook and every notation recorded in it. */
    suspend fun delete(id: Long) = notebookDao.deleteNotebook(id)
}
