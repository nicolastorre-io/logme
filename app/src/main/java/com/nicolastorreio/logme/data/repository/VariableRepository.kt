package com.nicolastorreio.logme.data.repository

import com.nicolastorreio.logme.data.db.NotationDao
import com.nicolastorreio.logme.data.db.VariableDao
import com.nicolastorreio.logme.data.db.VariableEntity
import com.nicolastorreio.logme.data.db.VariableOptionEntity
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableOption
import com.nicolastorreio.logme.domain.model.VariableType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/**
 * The variables the user may see. Those that only hidden notebooks use are hidden with them:
 * [hiddenRevealed] is [NotebookRepository.hiddenRevealed].
 */
class VariableRepository(
    private val variableDao: VariableDao,
    private val notationDao: NotationDao,
    private val hiddenRevealed: StateFlow<Boolean>,
) {

    /** The variables with their options, archived ones included, sorted by name. */
    fun observeVariables(): Flow<List<Variable>> =
        combine(
            variableDao.observeVariables(),
            variableDao.observeOptions(),
            variableDao.observeVariableIdsOfHiddenNotebooksOnly(),
            hiddenRevealed,
        ) { variables, options, hiddenOnly, revealed ->
            val optionsByVariable = options.groupBy { it.variableId }
            val hidden = if (revealed) emptySet() else hiddenOnly.toSet()
            variables.filter { it.id !in hidden }.map { it.toDomain(optionsByVariable[it.id].orEmpty()) }
        }

    suspend fun getVariable(id: Long): Variable? =
        variableDao.getVariable(id)?.toDomain(variableDao.getOptions(id))

    suspend fun hasNotations(id: Long): Boolean = notationDao.countForVariable(id) > 0

    suspend fun save(variable: Variable): SaveResult {
        val sameName = variableDao.findIdByName(variable.name)
        if (sameName != null && sameName != variable.id) return SaveResult.NameTaken
        val createdAt = variableDao.getVariable(variable.id)?.createdAt ?: System.currentTimeMillis()
        val options = if (variable.type == VariableType.CHOICE) variable.activeOptions else emptyList()
        val id = variableDao.saveVariable(
            VariableEntity(
                id = variable.id,
                name = variable.name,
                type = variable.type,
                multiple = variable.multiple,
                unit = variable.unit,
                minValue = variable.min,
                maxValue = variable.max,
                archived = variable.archived,
                createdAt = createdAt,
            ),
            options.map { VariableOptionEntity(id = it.id, variableId = variable.id, label = it.label, position = 0) },
        )
        return SaveResult.Saved(id)
    }

    suspend fun setArchived(id: Long, archived: Boolean) = variableDao.setArchived(id, archived)

    /** Deletes the variable, or archives it when notations use it. Returns true when it was deleted. */
    suspend fun deleteOrArchive(id: Long): Boolean {
        if (hasNotations(id)) {
            variableDao.setArchived(id, true)
            return false
        }
        variableDao.deleteVariable(id)
        return true
    }

    private fun VariableEntity.toDomain(options: List<VariableOptionEntity>) = Variable(
        id = id,
        name = name,
        type = type,
        multiple = multiple,
        unit = unit,
        min = minValue,
        max = maxValue,
        archived = archived,
        options = options.sortedBy { it.position }.map { VariableOption(it.id, it.label, it.archived) },
    )
}
