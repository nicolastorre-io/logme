package com.nicolastorreio.logme.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VariableDao {

    @Query("SELECT * FROM variable ORDER BY name COLLATE NOCASE")
    fun observeVariables(): Flow<List<VariableEntity>>

    @Query("SELECT * FROM variable_option ORDER BY variable_id, position")
    fun observeOptions(): Flow<List<VariableOptionEntity>>

    /**
     * The variables that only hidden notebooks use. A notebook uses a variable when it follows it or
     * holds notations of it; a variable no notebook uses is not in the list.
     */
    @Query(
        "SELECT used.variable_id FROM (" +
            "SELECT variable_id, notebook_id FROM notebook_variable " +
            "UNION SELECT variable_id, notebook_id FROM notation" +
            ") AS used JOIN notebook ON notebook.id = used.notebook_id " +
            "GROUP BY used.variable_id HAVING MIN(notebook.hidden) = 1",
    )
    fun observeVariableIdsOfHiddenNotebooksOnly(): Flow<List<Long>>

    @Query("SELECT * FROM variable WHERE id = :id")
    suspend fun getVariable(id: Long): VariableEntity?

    @Query("SELECT * FROM variable_option WHERE variable_id = :variableId ORDER BY position")
    suspend fun getOptions(variableId: Long): List<VariableOptionEntity>

    @Query("SELECT id FROM variable WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findIdByName(name: String): Long?

    @Insert
    suspend fun insertVariable(variable: VariableEntity): Long

    @Update
    suspend fun updateVariable(variable: VariableEntity)

    @Insert
    suspend fun insertOption(option: VariableOptionEntity): Long

    @Update
    suspend fun updateOption(option: VariableOptionEntity)

    @Query("UPDATE variable SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM variable WHERE id = :id")
    suspend fun deleteVariable(id: Long)

    /**
     * Inserts or updates the variable and makes its active options match [options], in that order:
     * an option with a known id is updated, one with id 0 is created, and the others are archived.
     */
    @Transaction
    suspend fun saveVariable(variable: VariableEntity, options: List<VariableOptionEntity>): Long {
        val variableId = if (variable.id == 0L) {
            insertVariable(variable)
        } else {
            updateVariable(variable)
            variable.id
        }
        val existing = getOptions(variableId).associateBy { it.id }
        val kept = mutableSetOf<Long>()
        options.forEachIndexed { position, option ->
            val current = existing[option.id]
            if (current != null) {
                updateOption(current.copy(label = option.label, position = position, archived = false))
                kept += current.id
            } else {
                kept += insertOption(VariableOptionEntity(variableId = variableId, label = option.label, position = position))
            }
        }
        existing.values
            .filter { it.id !in kept && !it.archived }
            .forEach { updateOption(it.copy(archived = true)) }
        return variableId
    }
}
