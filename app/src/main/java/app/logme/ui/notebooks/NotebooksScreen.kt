package app.logme.ui.notebooks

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.logme.R
import app.logme.data.repository.NotebookRepository
import app.logme.domain.model.Notebook
import app.logme.ui.components.BackTopBar
import app.logme.ui.components.EmptyState
import app.logme.ui.components.minutesToDisplayTime
import app.logme.ui.sessionViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class NotebooksViewModel(notebookRepository: NotebookRepository) : ViewModel() {
    /** Null while loading. */
    val notebooks: StateFlow<List<Notebook>?> =
        notebookRepository.observeNotebooks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun NotebooksScreen(
    onBack: () -> Unit,
    onAddNotebook: () -> Unit,
    onEditNotebook: (Long) -> Unit,
    viewModel: NotebooksViewModel = sessionViewModel { data, _ -> NotebooksViewModel(data.notebookRepository) },
) {
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.notebooks_title), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddNotebook, elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.notebook_create))
            }
        },
    ) { innerPadding ->
        val list = notebooks ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState(stringResource(R.string.notebooks_empty), Modifier.padding(innerPadding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(innerPadding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp),
        ) {
            items(list, key = { it.id }) { notebook ->
                val variables = pluralStringResource(R.plurals.notebook_variable_count, notebook.variableIds.size, notebook.variableIds.size)
                val reminder = notebook.reminderMinutes?.let { stringResource(R.string.notebook_reminder_at, minutesToDisplayTime(it)) }
                ListItem(
                    supportingContent = { Text(listOfNotNull(variables, reminder).joinToString(" · ")) },
                    modifier = Modifier.clickable { onEditNotebook(notebook.id) },
                ) {
                    Text(notebook.name)
                }
                HorizontalDivider()
            }
        }
    }
}
