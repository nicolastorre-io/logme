package com.nicolastorreio.logme.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.domain.ConversionResult
import com.nicolastorreio.logme.domain.FieldInput
import com.nicolastorreio.logme.domain.FieldInputConverter
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.toDisplayText
import com.nicolastorreio.logme.ui.components.BackTopBar
import com.nicolastorreio.logme.ui.components.DateTimeRow
import com.nicolastorreio.logme.ui.components.EmptyState
import com.nicolastorreio.logme.ui.components.LoadingBox
import com.nicolastorreio.logme.ui.components.VariableInputField
import com.nicolastorreio.logme.ui.components.framed
import com.nicolastorreio.logme.ui.components.toDisplayString
import com.nicolastorreio.logme.ui.sessionViewModel
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun HistoryScreen(
    notebookId: Long,
    variableId: Long,
    onBack: () -> Unit,
    viewModel: HistoryViewModel = sessionViewModel { data, _ ->
        HistoryViewModel(notebookId, variableId, data.variableRepository, data.notationRepository)
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val variable = state.variable
    val yes = stringResource(R.string.value_yes)
    val no = stringResource(R.string.value_no)

    Scaffold(
        topBar = { BackTopBar(variable?.name.orEmpty(), onBack) },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when {
            state.loading || variable == null -> LoadingBox(contentModifier)
            state.notations.isEmpty() -> EmptyState(stringResource(R.string.history_empty), contentModifier)
            else -> LazyColumn(modifier = contentModifier.fillMaxSize()) {
                items(state.notations, key = { it.id }) { notation ->
                    ListItem(
                        supportingContent = {
                            Text(notation.recordedAt.atZone(ZoneId.systemDefault()).toLocalDateTime().toDisplayString())
                        },
                        modifier = Modifier.clickable { viewModel.startEdit(notation) },
                    ) {
                        // A page shows its first lines here, and whole in the edit dialog.
                        Text(notation.value.toDisplayText(variable, yes, no), maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    val editing = state.editing
    if (editing != null && variable != null) {
        NotationEditDialog(
            variable = variable,
            edit = editing,
            onInputChange = viewModel::onEditInputChange,
            onDateTimeChange = viewModel::onEditDateTimeChange,
            onSave = viewModel::saveEdit,
            onDelete = viewModel::deleteEdited,
            onDismiss = viewModel::cancelEdit,
        )
    }
}

@Composable
private fun NotationEditDialog(
    variable: Variable,
    edit: NotationEdit,
    onInputChange: (FieldInput) -> Unit,
    onDateTimeChange: (LocalDateTime) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.framed(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_edit_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DateTimeRow(edit.dateTime, { it?.let(onDateTimeChange) }, allowNow = false)
                VariableInputField(variable, edit.input, edit.error, onInputChange)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.action_delete))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                TextButton(
                    onClick = onSave,
                    enabled = FieldInputConverter.toValue(variable, edit.input) != ConversionResult.Empty,
                ) { Text(stringResource(R.string.action_save)) }
            }
        },
    )
}
