package app.logme.data.repository

import app.logme.data.db.NotationDao
import app.logme.data.db.NotationEntity
import app.logme.domain.NotationValueCodec
import app.logme.domain.StoredValue
import app.logme.domain.model.Notation
import app.logme.domain.model.Variable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant

class NotationRepository(
    private val notationDao: NotationDao,
    private val variableRepository: VariableRepository,
) {

    /** Notations of a notebook recorded since [from] (null = all), oldest first. */
    fun observeNotations(notebookId: Long, from: Instant?): Flow<List<Notation>> =
        combine(
            notationDao.observeNotations(notebookId, from?.toEpochMilli() ?: Long.MIN_VALUE),
            variableRepository.observeVariables(),
        ) { notations, variables -> notations.toDomain(variables) }

    /** Notations of one variable in a notebook, newest first. */
    fun observeVariableNotations(notebookId: Long, variableId: Long): Flow<List<Notation>> =
        combine(
            notationDao.observeVariableNotations(notebookId, variableId),
            variableRepository.observeVariables(),
        ) { notations, variables -> notations.toDomain(variables) }

    suspend fun insertAll(notations: List<Notation>) = notationDao.insertAll(notations.map { it.toEntity() })

    suspend fun update(notation: Notation) = notationDao.update(notation.toEntity())

    suspend fun delete(id: Long) = notationDao.delete(id)

    private fun List<NotationEntity>.toDomain(variables: List<Variable>): List<Notation> {
        val variablesById = variables.associateBy { it.id }
        return mapNotNull { entity ->
            val variable = variablesById[entity.variableId] ?: return@mapNotNull null
            val value = NotationValueCodec.decode(
                variable.type,
                variable.multiple,
                StoredValue(entity.valueNum, entity.valueText),
            ) ?: return@mapNotNull null
            Notation(entity.id, entity.notebookId, entity.variableId, Instant.ofEpochMilli(entity.recordedAt), value)
        }
    }

    private fun Notation.toEntity(): NotationEntity {
        val stored = NotationValueCodec.encode(value)
        return NotationEntity(id, notebookId, variableId, recordedAt.toEpochMilli(), stored.num, stored.text)
    }
}
