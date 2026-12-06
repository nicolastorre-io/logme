package com.nicolastorreio.logme.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.repository.NotationRepository
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.ConversionResult
import com.nicolastorreio.logme.domain.FieldInput
import com.nicolastorreio.logme.domain.FieldInputConverter
import com.nicolastorreio.logme.domain.InputError
import com.nicolastorreio.logme.domain.model.Notation
import com.nicolastorreio.logme.domain.model.Variable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/** The notation open in the edit dialog. */
data class NotationEdit(
    val notation: Notation,
    val input: FieldInput,
    val dateTime: LocalDateTime,
    val error: InputError? = null,
)

data class HistoryUiState(
    val loading: Boolean = true,
    val variable: Variable? = null,
    /** Newest first. */
    val notations: List<Notation> = emptyList(),
    val editing: NotationEdit? = null,
)

/** Every notation of one variable in one notebook, with edit and delete. */
class HistoryViewModel(
    notebookId: Long,
    variableId: Long,
    variableRepository: VariableRepository,
    private val notationRepository: NotationRepository,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : ViewModel() {

    private val editing = MutableStateFlow<NotationEdit?>(null)

    val uiState: StateFlow<HistoryUiState> = combine(
        variableRepository.observeVariables(),
        notationRepository.observeVariableNotations(notebookId, variableId),
        editing,
    ) { variables, notations, editing ->
        HistoryUiState(false, variables.firstOrNull { it.id == variableId }, notations, editing)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun startEdit(notation: Notation) {
        editing.value = NotationEdit(
            notation = notation,
            input = FieldInputConverter.toInput(notation.value),
            dateTime = notation.recordedAt.atZone(zone()).toLocalDateTime(),
        )
    }

    fun onEditInputChange(input: FieldInput) = editing.update { it?.copy(input = input, error = null) }

    fun onEditDateTimeChange(dateTime: LocalDateTime) = editing.update { it?.copy(dateTime = dateTime) }

    fun cancelEdit() {
        editing.value = null
    }

    /** An emptied input isn't saved: the dialog offers Delete for that. */
    fun saveEdit() {
        val edit = editing.value ?: return
        val variable = uiState.value.variable ?: return
        when (val result = FieldInputConverter.toValue(variable, edit.input)) {
            ConversionResult.Empty -> Unit
            is ConversionResult.Invalid -> editing.value = edit.copy(error = result.error)
            is ConversionResult.Valid -> {
                val updated = edit.notation.copy(value = result.value, recordedAt = edit.dateTime.atZone(zone()).toInstant())
                editing.value = null
                viewModelScope.launch { notationRepository.update(updated) }
            }
        }
    }

    fun deleteEdited() {
        val edit = editing.value ?: return
        editing.value = null
        viewModelScope.launch { notationRepository.delete(edit.notation.id) }
    }
}
