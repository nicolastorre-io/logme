package com.nicolastorreio.logme.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotationDao {

    @Query("SELECT * FROM notation WHERE notebook_id = :notebookId AND recorded_at >= :from ORDER BY recorded_at")
    fun observeNotations(notebookId: Long, from: Long): Flow<List<NotationEntity>>

    @Query(
        "SELECT * FROM notation WHERE notebook_id = :notebookId AND variable_id = :variableId " +
            "ORDER BY recorded_at DESC, id DESC",
    )
    fun observeVariableNotations(notebookId: Long, variableId: Long): Flow<List<NotationEntity>>

    @Query("SELECT COUNT(*) FROM notation WHERE variable_id = :variableId")
    suspend fun countForVariable(variableId: Long): Int

    @Insert
    suspend fun insertAll(notations: List<NotationEntity>)

    @Update
    suspend fun update(notation: NotationEntity)

    @Query("DELETE FROM notation WHERE id = :id")
    suspend fun delete(id: Long)
}
