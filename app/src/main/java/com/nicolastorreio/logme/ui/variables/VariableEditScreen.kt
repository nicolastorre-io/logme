package com.nicolastorreio.logme.ui.variables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.domain.model.VariableType
import com.nicolastorreio.logme.ui.components.BackTopBar
import com.nicolastorreio.logme.ui.components.ErrorText
import com.nicolastorreio.logme.ui.components.Hint
import com.nicolastorreio.logme.ui.components.LoadingBox
import com.nicolastorreio.logme.ui.components.PrimaryButton
import com.nicolastorreio.logme.ui.components.SecondaryButton
import com.nicolastorreio.logme.ui.components.SectionTitle
import com.nicolastorreio.logme.ui.components.framed
import com.nicolastorreio.logme.ui.sessionViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariableEditScreen(
    variableId: Long?,
    onDone: () -> Unit,
    viewModel: VariableEditViewModel = sessionViewModel { data, _ -> VariableEditViewModel(variableId, data.variableRepository) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(state.done) { if (state.done) onDone() }

    Scaffold(
        topBar = {
            BackTopBar(
                title = stringResource(if (state.isNew) R.string.variable_new else R.string.variable_edit),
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
        val typeLocked = state.hasNotations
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
                isError = state.error == VariableEditError.NAME_REQUIRED || state.error == VariableEditError.NAME_TAKEN,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionTitle(stringResource(R.string.variable_type))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (type in VariableType.entries) {
                        FilterChip(
                            selected = state.type == type,
                            onClick = { viewModel.onTypeChange(type) },
                            enabled = !typeLocked || state.type == type,
                            label = { Text(variableTypeLabel(type)) },
                        )
                    }
                }
                if (typeLocked) Hint(stringResource(R.string.variable_type_locked))
            }

            if (state.type.allowsMultiple) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (state.type == VariableType.CHOICE) R.string.variable_multiple_choice else R.string.variable_multiple_list),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = state.multiple, onCheckedChange = viewModel::onMultipleChange, enabled = !typeLocked)
                }
            }

            if (state.type.isNumeric) {
                OutlinedTextField(
                    value = state.unit,
                    onValueChange = viewModel::onUnitChange,
                    label = { Text(stringResource(R.string.variable_unit)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val rangeError = state.error == VariableEditError.RANGE_NOT_A_NUMBER || state.error == VariableEditError.RANGE_INVERTED
                    OutlinedTextField(
                        value = state.min,
                        onValueChange = viewModel::onMinChange,
                        label = { Text(stringResource(R.string.variable_min)) },
                        singleLine = true,
                        isError = rangeError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = state.max,
                        onValueChange = viewModel::onMaxChange,
                        label = { Text(stringResource(R.string.variable_max)) },
                        singleLine = true,
                        isError = rangeError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.type == VariableType.CHOICE) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.variable_options))
                    state.options.forEachIndexed { index, option ->
                        OutlinedTextField(
                            value = option.label,
                            onValueChange = { viewModel.onOptionChange(option.key, it) },
                            label = { Text(stringResource(R.string.variable_option_label, index + 1)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            trailingIcon = {
                                IconButton(onClick = { viewModel.removeOption(option.key) }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_remove))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SecondaryButton(stringResource(R.string.variable_add_option), onClick = viewModel::addOption)
                    if (state.hasNotations) Hint(stringResource(R.string.variable_options_hint))
                }
            }

            state.error?.let { error ->
                ErrorText(variableEditErrorText(error))
            }
            PrimaryButton(stringResource(R.string.action_save), onClick = viewModel::save, modifier = Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete) {
        AlertDialog(
            modifier = Modifier.framed(),
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(if (state.hasNotations) R.string.variable_archive_title else R.string.variable_delete_title)) },
            text = { Text(stringResource(if (state.hasNotations) R.string.variable_archive_text else R.string.variable_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.delete()
                    },
                ) {
                    Text(stringResource(if (state.hasNotations) R.string.action_archive else R.string.action_delete))
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun variableEditErrorText(error: VariableEditError): String = stringResource(
    when (error) {
        VariableEditError.NAME_REQUIRED -> R.string.error_name_required
        VariableEditError.NAME_TAKEN -> R.string.variable_error_name_taken
        VariableEditError.RANGE_NOT_A_NUMBER -> R.string.variable_error_range_number
        VariableEditError.RANGE_INVERTED -> R.string.variable_error_range_inverted
        VariableEditError.OPTIONS_REQUIRED -> R.string.variable_error_options_required
        VariableEditError.OPTIONS_DUPLICATED -> R.string.variable_error_options_duplicated
    },
)
