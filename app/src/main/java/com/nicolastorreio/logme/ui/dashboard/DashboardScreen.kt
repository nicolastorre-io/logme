package com.nicolastorreio.logme.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.domain.toDisplayString
import com.nicolastorreio.logme.ui.components.EmptyState
import com.nicolastorreio.logme.ui.components.LoadingBox
import com.nicolastorreio.logme.ui.components.NotebookTopBar
import com.nicolastorreio.logme.ui.components.PrimaryButton
import com.nicolastorreio.logme.ui.components.toDisplayString
import com.nicolastorreio.logme.ui.sessionViewModel
import com.nicolastorreio.logme.ui.theme.Hairline
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val dayFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@Composable
fun DashboardScreen(
    onManageNotebooks: () -> Unit,
    onCreateNotebook: () -> Unit,
    onOpenHistory: (notebookId: Long, variableId: Long) -> Unit,
    viewModel: DashboardViewModel = sessionViewModel { data, app ->
        DashboardViewModel(data.notebookRepository, data.variableRepository, data.notationRepository, app.preferences)
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { NotebookTopBar(state.notebooks, state.notebook, viewModel::selectNotebook, onManageNotebooks) },
    ) { innerPadding ->
        val notebook = state.notebook
        val contentModifier = Modifier.padding(innerPadding)
        when {
            state.loading -> LoadingBox(contentModifier)

            notebook == null -> EmptyState(stringResource(R.string.log_no_notebook), contentModifier) {
                PrimaryButton(stringResource(R.string.notebook_create), onClick = onCreateNotebook)
            }

            else -> LazyColumn(
                modifier = contentModifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "period") { PeriodSelector(state.period, viewModel::selectPeriod) }
                if (state.cards.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            stringResource(R.string.dashboard_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(state.cards, key = { it.variable.id }) { card ->
                    VariableCardView(card, state.from, onClick = { onOpenHistory(notebook.id, card.variable.id) })
                }
            }
        }
    }
}

@Composable
private fun PeriodSelector(selected: DashboardPeriod, onSelect: (DashboardPeriod) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (period in DashboardPeriod.entries) {
            FilterChip(
                selected = period == selected,
                onClick = { onSelect(period) },
                label = {
                    Text(
                        stringResource(
                            when (period) {
                                DashboardPeriod.WEEK -> R.string.period_week
                                DashboardPeriod.MONTH -> R.string.period_month
                                DashboardPeriod.QUARTER -> R.string.period_quarter
                                DashboardPeriod.YEAR -> R.string.period_year
                                DashboardPeriod.ALL -> R.string.period_all
                            },
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun VariableCardView(card: VariableCard, from: Instant?, onClick: () -> Unit) {
    // A framed block of the page, not a raised card.
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(Hairline, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    card.variable.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
            when (card) {
                is VariableCard.Numeric -> NumericContent(card, from)
                is VariableCard.Bool -> BoolContent(card)
                is VariableCard.Choice -> ChoiceContent(card)
                is VariableCard.Texts -> TextsContent(card)
                is VariableCard.Empty -> Caption(stringResource(R.string.dashboard_no_entry))
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun EntryCount(count: Int) = Caption(pluralStringResource(R.plurals.dashboard_entries, count, count))

@Composable
private fun NumericContent(card: VariableCard.Numeric, from: Instant?) {
    val unit = card.variable.unit?.takeIf { it.isNotBlank() }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(card.latest.toDisplayString(), style = MaterialTheme.typography.displaySmall)
        if (unit != null) Text(unit, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 7.dp))
    }
    Caption(
        stringResource(
            R.string.dashboard_numeric_stats,
            card.min.toDisplayString(),
            rounded(card.average),
            card.max.toDisplayString(),
        ) + " · " + pluralStringResource(R.plurals.dashboard_entries, card.points.size, card.points.size),
    )
    val start = from ?: card.points.first().time
    val end = Instant.now()
    LineChart(card.points, start, end)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Caption(start.toDay())
        Caption(end.toDay())
    }
}

@Composable
private fun BoolContent(card: VariableCard.Bool) {
    Caption(stringResource(R.string.dashboard_bool_counts, card.yes, card.no))
    // One mark per day: a solid square for yes, an empty one for no, a point when nothing was recorded.
    val ink = MaterialTheme.colorScheme.onSurface
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        for (day in card.days) {
            Box(modifier = Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                when (day.value) {
                    true -> Box(Modifier.fillMaxSize().background(ink))
                    false -> Box(Modifier.fillMaxSize().border(1.5.dp, ink))
                    null -> Box(Modifier.size(2.dp).background(ink))
                }
            }
        }
    }
    Caption(stringResource(R.string.dashboard_bool_legend, card.days.size))
}

@Composable
private fun ChoiceContent(card: VariableCard.Choice) {
    EntryCount(card.entries)
    val highest = card.counts.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    for (option in card.counts) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(option.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            // An empty frame filled with ink in proportion.
            Box(modifier = Modifier.weight(1f).height(10.dp).border(Hairline, MaterialTheme.colorScheme.outline)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(option.count.toFloat() / highest).background(MaterialTheme.colorScheme.onSurface))
            }
            Text(option.count.toString(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TextsContent(card: VariableCard.Texts) {
    EntryCount(card.entries)
    for (entry in card.latest) {
        Column {
            Caption(entry.time.atZone(ZoneId.systemDefault()).toLocalDateTime().toDisplayString())
            Text(entry.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun Instant.toDay(): String = atZone(ZoneId.systemDefault()).toLocalDate().format(dayFormatter)

/** Averages with at most two decimals. */
private fun rounded(value: Double): String = (Math.round(value * 100) / 100.0).toDisplayString()
