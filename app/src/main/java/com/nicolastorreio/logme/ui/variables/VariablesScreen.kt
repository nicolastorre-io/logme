package com.nicolastorreio.logme.ui.variables

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableType
import com.nicolastorreio.logme.ui.components.EmptyState
import com.nicolastorreio.logme.ui.components.LoadingBox
import com.nicolastorreio.logme.ui.components.LogmeTopBar
import com.nicolastorreio.logme.ui.components.MainActions
import com.nicolastorreio.logme.ui.components.SectionTitle
import com.nicolastorreio.logme.ui.sessionViewModel

@Composable
fun VariablesScreen(
    onAddVariable: () -> Unit,
    onEditVariable: (Long) -> Unit,
    viewModel: VariablesViewModel = sessionViewModel { data, _ -> VariablesViewModel(data.variableRepository) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { LogmeTopBar(title = { Text(stringResource(R.string.tab_variables)) }, actions = { MainActions() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddVariable, elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.variable_add))
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when {
            state.loading -> LoadingBox(contentModifier)
            state.active.isEmpty() && state.archived.isEmpty() -> EmptyState(stringResource(R.string.variables_empty), contentModifier)
            else -> LazyColumn(
                modifier = contentModifier.fillMaxSize(),
                // Room for the floating button under the last row.
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(state.active, key = { it.id }) { variable ->
                    ListItem(
                        supportingContent = { Text(variableSummary(variable)) },
                        modifier = Modifier.clickable { onEditVariable(variable.id) },
                    ) {
                        Text(variable.name)
                    }
                    HorizontalDivider()
                }
                if (state.archived.isNotEmpty()) {
                    item(key = "archived-title") {
                        SectionTitle(
                            stringResource(R.string.variables_archived),
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 8.dp),
                        )
                        HorizontalDivider()
                    }
                    items(state.archived, key = { it.id }) { variable ->
                        ListItem(
                            supportingContent = { Text(variableSummary(variable)) },
                            trailingContent = {
                                TextButton(onClick = { viewModel.restore(variable.id) }, shape = MaterialTheme.shapes.small) {
                                    Text(stringResource(R.string.action_restore))
                                }
                            },
                        ) {
                            // Struck through: kept for its history, no longer in the forms.
                            Text(variable.name, textDecoration = TextDecoration.LineThrough)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun variableTypeLabel(type: VariableType): String = stringResource(
    when (type) {
        VariableType.TEXT -> R.string.type_text
        VariableType.PAGE -> R.string.type_page
        VariableType.INT -> R.string.type_int
        VariableType.FLOAT -> R.string.type_float
        VariableType.BOOLEAN -> R.string.type_boolean
        VariableType.CHOICE -> R.string.type_choice
    },
)

/** "Decimal number · kg · several values". */
@Composable
private fun variableSummary(variable: Variable): String {
    val parts = buildList {
        add(variableTypeLabel(variable.type))
        variable.unit?.takeIf { it.isNotBlank() }?.let(::add)
        if (variable.multiple) {
            add(stringResource(if (variable.type == VariableType.CHOICE) R.string.variable_summary_multi_choice else R.string.variable_summary_list))
        }
    }
    return parts.joinToString(" · ")
}
