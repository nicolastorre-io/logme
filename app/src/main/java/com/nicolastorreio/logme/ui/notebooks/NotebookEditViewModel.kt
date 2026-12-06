package com.nicolastorreio.logme.ui.notebooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.AppPreferences
import com.nicolastorreio.logme.data.repository.NotebookRepository
import com.nicolastorreio.logme.data.repository.SaveResult
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NotebookEditError { NAME_REQUIRED, NAME_TAKEN }

data class NotebookEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val name: String = "",
    /** The followed variables, in display order. */
    val followed: List<Variable> = emptyList(),
    /** The other variables that can be followed. */
    val available: List<Variable> = emptyList(),
    val reminderEnabled: Boolean = false,
    val reminderMinutes: Int = DEFAULT_REMINDER_MINUTES,
    val hidden: Boolean = false,
    /** The hidden setting only shows while the hidden notebooks are shown. */
    val canHide: Boolean = false,
    val error: NotebookEditError? = null,
    val done: Boolean = false,
) {
    companion object {
        const val DEFAULT_REMINDER_MINUTES = 20 * 60
    }
}

/** Creates a notebook ([notebookId] null) or edits one: name, followed variables and their order, reminder, hidden or not. */
class NotebookEditViewModel(
    private val notebookId: Long?,
    private val notebookRepository: NotebookRepository,
    private val variableRepository: VariableRepository,
    private val reminderScheduler: ReminderScheduler,
    private val preferences: AppPreferences,
) : ViewModel() {
    private val _uiState = MutableStateFlow(NotebookEditUiState())
    val uiState: StateFlow<NotebookEditUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val notebook = notebookId?.let { notebookRepository.getNotebook(it) }
            val variables = variableRepository.observeVariables().first()
            val variablesById = variables.associateBy { it.id }
            val followed = notebook?.variableIds.orEmpty().mapNotNull { variablesById[it] }
            _uiState.value = NotebookEditUiState(
                loading = false,
                isNew = notebook == null,
                name = notebook?.name.orEmpty(),
                followed = followed,
                available = variables.filter { !it.archived && it !in followed },
                reminderEnabled = notebook?.reminderMinutes != null,
                reminderMinutes = notebook?.reminderMinutes ?: NotebookEditUiState.DEFAULT_REMINDER_MINUTES,
                hidden = notebook?.hidden ?: false,
                canHide = notebookRepository.hiddenRevealed.value,
            )
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, error = null) }

    fun follow(variable: Variable) = _uiState.update {
        it.copy(followed = it.followed + variable, available = it.available - variable)
    }

    fun unfollow(variable: Variable) = _uiState.update {
        it.copy(
            followed = it.followed - variable,
            available = if (variable.archived) it.available else (it.available + variable).sortedBy { v -> v.name.lowercase() },
        )
    }

    /** Moves a followed variable one place up ([offset] -1) or down (+1). */
    fun move(variable: Variable, offset: Int) = _uiState.update { state ->
        val from = state.followed.indexOf(variable)
        val to = from + offset
        if (from < 0 || to !in state.followed.indices) return@update state
        state.copy(followed = state.followed.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun onReminderEnabledChange(enabled: Boolean) = _uiState.update { it.copy(reminderEnabled = enabled) }

    fun onReminderTimeChange(minutes: Int) = _uiState.update { it.copy(reminderMinutes = minutes) }

    fun onHiddenChange(hidden: Boolean) = _uiState.update { it.copy(hidden = hidden) }

    fun save() {
        val state = _uiState.value
        val name = state.name.trim()
        if (name.isEmpty()) {
            _uiState.update { it.copy(error = NotebookEditError.NAME_REQUIRED) }
            return
        }
        val reminder = state.reminderMinutes.takeIf { state.reminderEnabled }
        val notebook = Notebook(notebookId ?: 0, name, reminder, state.followed.map { it.id }, state.hidden)
        viewModelScope.launch {
            when (val result = notebookRepository.save(notebook)) {
                SaveResult.NameTaken -> _uiState.update { it.copy(error = NotebookEditError.NAME_TAKEN) }
                is SaveResult.Saved -> {
                    if (reminder != null) reminderScheduler.schedule(result.id, reminder) else reminderScheduler.cancel(result.id)
                    // A notebook just created is the one the user wants to fill next.
                    if (notebookId == null) preferences.selectNotebook(result.id)
                    _uiState.update { it.copy(done = true) }
                }
            }
        }
    }

    /** Deletes the notebook with everything recorded in it. */
    fun delete() {
        val id = notebookId ?: return
        viewModelScope.launch {
            notebookRepository.delete(id)
            reminderScheduler.cancel(id)
            _uiState.update { it.copy(done = true) }
        }
    }
}
