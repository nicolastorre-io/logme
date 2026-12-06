package com.nicolastorreio.logme.ui.variables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.model.Variable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VariablesUiState(
    val loading: Boolean = true,
    val active: List<Variable> = emptyList(),
    val archived: List<Variable> = emptyList(),
)

class VariablesViewModel(private val variableRepository: VariableRepository) : ViewModel() {

    val uiState: StateFlow<VariablesUiState> = variableRepository.observeVariables()
        .map { variables ->
            val (archived, active) = variables.partition { it.archived }
            VariablesUiState(false, active, archived)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VariablesUiState())

    fun restore(variableId: Long) {
        viewModelScope.launch { variableRepository.setArchived(variableId, false) }
    }
}
