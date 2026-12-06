package com.nicolastorreio.logme.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.AppPreferences
import com.nicolastorreio.logme.data.repository.NotationRepository
import com.nicolastorreio.logme.data.repository.NotebookRepository
import com.nicolastorreio.logme.data.repository.VariableRepository
import com.nicolastorreio.logme.domain.current
import com.nicolastorreio.logme.domain.model.Notebook
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class DashboardPeriod(val days: Long?) {
    WEEK(7),
    MONTH(30),
    QUARTER(90),
    YEAR(365),
    ALL(null),
}

data class DashboardUiState(
    val loading: Boolean = true,
    val notebooks: List<Notebook> = emptyList(),
    val notebook: Notebook? = null,
    val period: DashboardPeriod = DashboardPeriod.MONTH,
    /** Start of the period, null for "all". */
    val from: Instant? = null,
    val cards: List<VariableCard> = emptyList(),
)

class DashboardViewModel(
    notebookRepository: NotebookRepository,
    variableRepository: VariableRepository,
    notationRepository: NotationRepository,
    private val preferences: AppPreferences,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {

    private val period = MutableStateFlow(DashboardPeriod.MONTH)

    private data class Selection(val notebooks: List<Notebook>, val notebook: Notebook?, val period: DashboardPeriod, val from: Instant?)

    private val selection = combine(notebookRepository.observeNotebooks(), preferences.selectedNotebookId, period) { notebooks, selectedId, period ->
        // The period covers whole days: 7 days = today and the 6 days before.
        val from = period.days?.let { today().minusDays(it - 1).atStartOfDay(zone()).toInstant() }
        Selection(notebooks, notebooks.current(selectedId), period, from)
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> = selection.flatMapLatest { selection ->
        val notebook = selection.notebook
            ?: return@flatMapLatest flowOf(DashboardUiState(false, selection.notebooks, null, selection.period, selection.from))
        combine(
            variableRepository.observeVariables(),
            notationRepository.observeNotations(notebook.id, selection.from),
        ) { variables, notations ->
            DashboardUiState(
                loading = false,
                notebooks = selection.notebooks,
                notebook = notebook,
                period = selection.period,
                from = selection.from,
                cards = DashboardCardBuilder.build(notebook, variables, notations, today(), zone(), selection.period.days),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun selectNotebook(id: Long) = preferences.selectNotebook(id)

    fun selectPeriod(value: DashboardPeriod) {
        period.value = value
    }
}
