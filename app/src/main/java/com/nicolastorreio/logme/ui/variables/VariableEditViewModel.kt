package com.nicolastorreio.logme.ui.variables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.repository.SaveResult
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableOption
import com.nicolastorreio.logme.domain.model.VariableType
import com.nicolastorreio.logme.domain.toDisplayString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** An option being edited. [key] identifies the row on screen; [id] is 0 until the option is saved. */
data class OptionDraft(val key: Int, val id: Long = 0, val label: String = "")

enum class VariableEditError { NAME_REQUIRED, NAME_TAKEN, RANGE_NOT_A_NUMBER, RANGE_INVERTED, OPTIONS_REQUIRED, OPTIONS_DUPLICATED }

data class VariableEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val name: String = "",
    val type: VariableType = VariableType.FLOAT,
    val multiple: Boolean = false,
    val unit: String = "",
    val min: String = "",
    val max: String = "",
    val options: List<OptionDraft> = emptyList(),
    /** Notations exist: the type and "several values" can't change any more, and delete becomes archive. */
    val hasNotations: Boolean = false,
    val error: VariableEditError? = null,
    val done: Boolean = false,
)

/** Creates a variable ([variableId] null) or edits one. */
class VariableEditViewModel(
    private val variableId: Long?,
    private val variableRepository: VariableRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(VariableEditUiState())
    val uiState: StateFlow<VariableEditUiState> = _uiState.asStateFlow()

    private var nextOptionKey = 0
    private var archived = false

    init {
        viewModelScope.launch {
            val variable = variableId?.let { variableRepository.getVariable(it) }
            if (variable == null) {
                _uiState.value = VariableEditUiState(loading = false)
                return@launch
            }
            archived = variable.archived
            _uiState.value = VariableEditUiState(
                loading = false,
                isNew = false,
                name = variable.name,
                type = variable.type,
                multiple = variable.multiple,
                unit = variable.unit.orEmpty(),
                min = variable.min?.toDisplayString().orEmpty(),
                max = variable.max?.toDisplayString().orEmpty(),
                options = variable.activeOptions.map { OptionDraft(nextOptionKey++, it.id, it.label) },
                hasNotations = variableRepository.hasNotations(variable.id),
            )
        }
    }

    fun onNameChange(value: String) = edit { copy(name = value) }

    fun onTypeChange(value: VariableType) = edit {
        copy(
            type = value,
            multiple = multiple && value.allowsMultiple,
            options = if (value == VariableType.CHOICE && options.isEmpty()) listOf(newOption(), newOption()) else options,
        )
    }

    fun onMultipleChange(value: Boolean) = edit { copy(multiple = value) }

    fun onUnitChange(value: String) = edit { copy(unit = value) }

    fun onMinChange(value: String) = edit { copy(min = value) }

    fun onMaxChange(value: String) = edit { copy(max = value) }

    fun onOptionChange(key: Int, label: String) = edit {
        copy(options = options.map { if (it.key == key) it.copy(label = label) else it })
    }

    fun addOption() = edit { copy(options = options + newOption()) }

    fun removeOption(key: Int) = edit { copy(options = options.filterNot { it.key == key }) }

    fun save() {
        val state = _uiState.value
        val name = state.name.trim()
        val numeric = state.type.isNumeric
        val min = if (numeric) parseBound(state.min) else Bound.None
        val max = if (numeric) parseBound(state.max) else Bound.None
        val options = if (state.type == VariableType.CHOICE) {
            state.options.map { it.copy(label = it.label.trim()) }.filter { it.label.isNotEmpty() }
        } else {
            emptyList()
        }

        val error = when {
            name.isEmpty() -> VariableEditError.NAME_REQUIRED
            min == Bound.Invalid || max == Bound.Invalid -> VariableEditError.RANGE_NOT_A_NUMBER
            min is Bound.Value && max is Bound.Value && min.number > max.number -> VariableEditError.RANGE_INVERTED
            state.type == VariableType.CHOICE && options.isEmpty() -> VariableEditError.OPTIONS_REQUIRED
            options.map { it.label.lowercase() }.distinct().size != options.size -> VariableEditError.OPTIONS_DUPLICATED
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }

        val variable = Variable(
            id = variableId ?: 0,
            name = name,
            type = state.type,
            multiple = state.multiple && state.type.allowsMultiple,
            unit = state.unit.trim().takeIf { numeric && it.isNotEmpty() },
            min = (min as? Bound.Value)?.number,
            max = (max as? Bound.Value)?.number,
            archived = archived,
            options = options.map { VariableOption(it.id, it.label) },
        )
        viewModelScope.launch {
            when (variableRepository.save(variable)) {
                is SaveResult.Saved -> _uiState.update { it.copy(done = true) }
                SaveResult.NameTaken -> _uiState.update { it.copy(error = VariableEditError.NAME_TAKEN) }
            }
        }
    }

    /** Deletes the variable, or archives it when it has notations (the history is kept). */
    fun delete() {
        val id = variableId ?: return
        viewModelScope.launch {
            variableRepository.deleteOrArchive(id)
            _uiState.update { it.copy(done = true) }
        }
    }

    private fun newOption() = OptionDraft(nextOptionKey++)

    private fun edit(change: VariableEditUiState.() -> VariableEditUiState) = _uiState.update { it.change().copy(error = null) }

    private sealed interface Bound {
        data object None : Bound
        data object Invalid : Bound
        data class Value(val number: Double) : Bound
    }

    private fun parseBound(text: String): Bound {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Bound.None
        val number = trimmed.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: return Bound.Invalid
        return Bound.Value(number)
    }
}
