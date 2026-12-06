package com.nicolastorreio.logme.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.ui.components.DateTimeRow
import com.nicolastorreio.logme.ui.components.EmptyState
import com.nicolastorreio.logme.ui.components.LoadingBox
import com.nicolastorreio.logme.ui.components.NotebookTopBar
import com.nicolastorreio.logme.ui.components.PrimaryButton
import com.nicolastorreio.logme.ui.components.VariableInputField
import com.nicolastorreio.logme.ui.sessionViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LogScreen(
    onManageNotebooks: () -> Unit,
    onCreateNotebook: () -> Unit,
    onEditNotebook: (Long) -> Unit,
    viewModel: LogViewModel = sessionViewModel { data, app ->
        LogViewModel(data.notebookRepository, data.variableRepository, data.notationRepository, app.preferences)
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val resources = LocalContext.current.resources
    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            val text = when (message) {
                is LogMessage.Saved -> resources.getQuantityString(R.plurals.log_saved, message.count, message.count)
                LogMessage.NothingToSave -> resources.getString(R.string.log_nothing_to_save)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    Scaffold(
        topBar = { NotebookTopBar(state.notebooks, state.notebook, viewModel::selectNotebook, onManageNotebooks) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val notebook = state.notebook
        val contentModifier = Modifier.padding(innerPadding)
        when {
            state.loading -> LoadingBox(contentModifier)

            notebook == null -> EmptyState(stringResource(R.string.log_no_notebook), contentModifier) {
                PrimaryButton(stringResource(R.string.notebook_create), onClick = onCreateNotebook)
            }

            state.fields.isEmpty() -> EmptyState(stringResource(R.string.log_no_variable), contentModifier) {
                PrimaryButton(stringResource(R.string.notebook_choose_variables), onClick = { onEditNotebook(notebook.id) })
            }

            else -> Column(
                modifier = contentModifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DateTimeRow(state.dateTime, viewModel::onDateTimeChange)
                for (field in state.fields) {
                    VariableInputField(
                        variable = field.variable,
                        input = field.input,
                        error = field.error,
                        onInputChange = { viewModel.onInputChange(field.variable.id, it) },
                    )
                }
                PrimaryButton(stringResource(R.string.action_save), onClick = viewModel::save, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
