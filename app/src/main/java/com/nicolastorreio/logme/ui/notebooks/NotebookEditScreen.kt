package com.nicolastorreio.logme.ui.notebooks

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.ui.components.BackTopBar
import com.nicolastorreio.logme.ui.components.ErrorText
import com.nicolastorreio.logme.ui.components.Hint
import com.nicolastorreio.logme.ui.components.LoadingBox
import com.nicolastorreio.logme.ui.components.PrimaryButton
import com.nicolastorreio.logme.ui.components.SecondaryButton
import com.nicolastorreio.logme.ui.components.SectionTitle
import com.nicolastorreio.logme.ui.components.TimePickerDialog
import com.nicolastorreio.logme.ui.components.framed
import com.nicolastorreio.logme.ui.components.minutesToDisplayTime
import com.nicolastorreio.logme.ui.sessionViewModel

@Composable
fun NotebookEditScreen(
    notebookId: Long?,
    onDone: () -> Unit,
    viewModel: NotebookEditViewModel = sessionViewModel { data, app ->
        NotebookEditViewModel(notebookId, data.notebookRepository, data.variableRepository, app.reminderScheduler, app.preferences)
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    LaunchedEffect(state.done) { if (state.done) onDone() }

    // Android 13+ asks the user before an app may post notifications. A refusal keeps the reminder
    // setting: the user can still allow notifications later in the phone settings.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Scaffold(
        topBar = {
            BackTopBar(
                title = stringResource(if (state.isNew) R.string.notebook_new else R.string.notebook_edit),
                onBack = onDone,
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (state.loading) {
            LoadingBox(Modifier.padding(innerPadding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = { Text(stringResource(R.string.field_name)) },
                singleLine = true,
                isError = state.error != null,
                supportingText = state.error?.let { error ->
                    {
                        ErrorText(
                            stringResource(
                                when (error) {
                                    NotebookEditError.NAME_REQUIRED -> R.string.error_name_required
                                    NotebookEditError.NAME_TAKEN -> R.string.notebook_error_name_taken
                                },
                            ),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                SectionTitle(stringResource(R.string.notebook_variables))
                if (state.followed.isEmpty() && state.available.isEmpty()) {
                    Hint(stringResource(R.string.notebook_no_variable_yet))
                }
                state.followed.forEachIndexed { index, variable ->
                    VariableRow(variable, checked = true, onCheckedChange = { viewModel.unfollow(variable) }) {
                        IconButton(onClick = { viewModel.move(variable, -1) }, enabled = index > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.action_move_up))
                        }
                        IconButton(onClick = { viewModel.move(variable, 1) }, enabled = index < state.followed.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.action_move_down))
                        }
                    }
                }
                for (variable in state.available) {
                    VariableRow(variable, checked = false, onCheckedChange = { viewModel.follow(variable) })
                }
            }

            Column {
                SectionTitle(stringResource(R.string.notebook_reminder))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.notebook_reminder_daily), modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.reminderEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.onReminderEnabledChange(enabled)
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                }
                if (state.reminderEnabled) {
                    SecondaryButton(
                        stringResource(R.string.notebook_reminder_at, minutesToDisplayTime(state.reminderMinutes)),
                        onClick = { pickingTime = true },
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    Hint(stringResource(R.string.notebook_reminder_hint))
                }
            }

            if (state.canHide) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.toggleable(value = state.hidden, role = Role.Switch, onValueChange = viewModel::onHiddenChange),
                    ) {
                        Text(stringResource(R.string.notebook_hidden), modifier = Modifier.weight(1f))
                        Switch(checked = state.hidden, onCheckedChange = null)
                    }
                    Hint(stringResource(R.string.notebook_hidden_hint, NotebooksViewModel.REQUIRED_TAPS))
                }
            }

            PrimaryButton(stringResource(R.string.action_save), onClick = viewModel::save, modifier = Modifier.fillMaxWidth())
        }
    }

    if (pickingTime) {
        TimePickerDialog(
            initialMinutes = state.reminderMinutes,
            onConfirm = {
                viewModel.onReminderTimeChange(it)
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            modifier = Modifier.framed(),
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.notebook_delete_title)) },
            text = { Text(stringResource(R.string.notebook_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.delete()
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun VariableRow(
    variable: Variable,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, onCheckedChange = { onCheckedChange() })
        Text(variable.name, modifier = Modifier.weight(1f))
        actions()
    }
}
