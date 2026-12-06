package com.nicolastorreio.logme.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {

    @Query("SELECT * FROM notebook ORDER BY name COLLATE NOCASE")
    fun observeNotebooks(): Flow<List<NotebookEntity>>

    @Query("SELECT * FROM notebook_variable ORDER BY notebook_id, position")
    fun observeNotebookVariables(): Flow<List<NotebookVariableEntity>>

    @Query("SELECT * FROM notebook WHERE id = :id")
    suspend fun getNotebook(id: Long): NotebookEntity?

    @Query("SELECT variable_id FROM notebook_variable WHERE notebook_id = :notebookId ORDER BY position")
    suspend fun getVariableIds(notebookId: Long): List<Long>

    @Query("SELECT id FROM notebook WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findIdByName(name: String): Long?

    @Insert
    suspend fun insertNotebook(notebook: NotebookEntity): Long

    @Update
    suspend fun updateNotebook(notebook: NotebookEntity)

    @Query("DELETE FROM notebook WHERE id = :id")
    suspend fun deleteNotebook(id: Long)

    @Query("DELETE FROM notebook_variable WHERE notebook_id = :notebookId")
    suspend fun clearNotebookVariables(notebookId: Long)

    @Insert
    suspend fun insertNotebookVariables(links: List<NotebookVariableEntity>)

    /** Inserts or updates the notebook and makes it follow exactly [variableIds], in that order. */
    @Transaction
    suspend fun saveNotebook(notebook: NotebookEntity, variableIds: List<Long>): Long {
        val notebookId = if (notebook.id == 0L) {
            insertNotebook(notebook)
        } else {
            updateNotebook(notebook)
            notebook.id
        }
        clearNotebookVariables(notebookId)
        insertNotebookVariables(
            variableIds.mapIndexed { position, variableId -> NotebookVariableEntity(notebookId, variableId, position) },
        )
        return notebookId
    }
}
