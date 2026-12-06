package com.nicolastorreio.logme.ui.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.AppPreferences
import com.nicolastorreio.logme.data.repository.NotationRepository
import com.nicolastorreio.logme.data.repository.NotebookRepository
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.ConversionResult
import com.nicolastorreio.logme.domain.FieldInput
import com.nicolastorreio.logme.domain.FieldInputConverter
import com.nicolastorreio.logme.domain.InputError
import com.nicolastorreio.logme.domain.current
import com.nicolastorreio.logme.domain.model.Notation
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.domain.model.Variable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

data class LogField(val variable: Variable, val input: FieldInput, val error: InputError?)

sealed interface LogMessage {
    data class Saved(val count: Int) : LogMessage
    data object NothingToSave : LogMessage
}

data class LogUiState(
    val loading: Boolean = true,
    val notebooks: List<Notebook> = emptyList(),
    val notebook: Notebook? = null,
    val fields: List<LogField> = emptyList(),
    /** Null = now, at the moment of saving. */
    val dateTime: LocalDateTime? = null,
)

/** The entry form: one input per variable the current notebook follows, saved as one notation each. */
class LogViewModel(
    notebookRepository: NotebookRepository,
    variableRepository: VariableRepository,
    private val notationRepository: NotationRepository,
    private val preferences: AppPreferences,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {

    private data class Form(
        val inputs: Map<Long, FieldInput> = emptyMap(),
        val errors: Map<Long, InputError> = emptyMap(),
        val dateTime: LocalDateTime? = null,
    )

    private val form = MutableStateFlow(Form())

    private val _messages = Channel<LogMessage>(Channel.BUFFERED)

    /** One-shot results of [save], shown once by the screen. */
    val messages: Flow<LogMessage> = _messages.receiveAsFlow()

    val uiState: StateFlow<LogUiState> = combine(
        notebookRepository.observeNotebooks(),
        preferences.selectedNotebookId,
        variableRepository.observeVariables(),
        form,
    ) { notebooks, selectedId, variables, form ->
        val notebook = notebooks.current(selectedId)
        val variablesById = variables.associateBy { it.id }
        val fields = notebook?.variableIds.orEmpty()
            .mapNotNull { variablesById[it] }
            .filterNot { it.archived }
            .map { LogField(it, form.inputs[it.id] ?: FieldInputConverter.emptyInput(it), form.errors[it.id]) }
        LogUiState(false, notebooks, notebook, fields, form.dateTime)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState())

    fun selectNotebook(id: Long) {
        preferences.selectNotebook(id)
        form.value = Form()
    }

    fun onInputChange(variableId: Long, input: FieldInput) = form.update {
        it.copy(inputs = it.inputs + (variableId to input), errors = it.errors - variableId)
    }

    fun onDateTimeChange(dateTime: LocalDateTime?) = form.update { it.copy(dateTime = dateTime) }

    fun save() {
        val state = uiState.value
        val notebook = state.notebook ?: return
        val results = state.fields.associate { it.variable.id to FieldInputConverter.toValue(it.variable, it.input) }

        val errors = results.mapNotNull { (id, result) -> (result as? ConversionResult.Invalid)?.let { id to it.error } }.toMap()
        if (errors.isNotEmpty()) {
            form.update { it.copy(errors = errors) }
            return
        }

        val recordedAt = state.dateTime?.atZone(zone())?.toInstant() ?: now()
        val notations = results.mapNotNull { (id, result) ->
            (result as? ConversionResult.Valid)?.let { Notation(notebookId = notebook.id, variableId = id, recordedAt = recordedAt, value = it.value) }
        }
        if (notations.isEmpty()) {
            _messages.trySend(LogMessage.NothingToSave)
            return
        }
        viewModelScope.launch {
            notationRepository.insertAll(notations)
            form.value = Form()
            _messages.trySend(LogMessage.Saved(notations.size))
        }
    }
}
