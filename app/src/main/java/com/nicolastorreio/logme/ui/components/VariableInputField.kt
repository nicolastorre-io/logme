package com.nicolastorreio.logme.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.domain.FieldInput
import com.nicolastorreio.logme.domain.FieldInputConverter
import com.nicolastorreio.logme.domain.InputError
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableType
import com.nicolastorreio.logme.domain.toDisplayString

private const val SHORT_TEXT_MAX_LINES = 4
private const val PAGE_MIN_LINES = 6

/** The input of one variable in a form, chosen from its type: short text, page, number, yes / no, choices or free list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariableInputField(
    variable: Variable,
    input: FieldInput,
    error: InputError?,
    onInputChange: (FieldInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (input) {
            is FieldInput.Text -> OutlinedTextField(
                value = input.text,
                onValueChange = { onInputChange(FieldInput.Text(FieldInputConverter.limitText(variable, input.text, it))) },
                label = { Text(variable.name) },
                suffix = unitSuffix(variable),
                isError = error != null,
                supportingText = supportingText(variable, error, input.text.length),
                singleLine = variable.type.isNumeric,
                // A page grows with its text; the form around it scrolls.
                minLines = if (variable.type == VariableType.PAGE) PAGE_MIN_LINES else 1,
                maxLines = when {
                    variable.type.isNumeric -> 1
                    variable.type == VariableType.PAGE -> Int.MAX_VALUE
                    else -> SHORT_TEXT_MAX_LINES
                },
                keyboardOptions = keyboardOptions(variable.type, ImeAction.Default),
                modifier = Modifier.fillMaxWidth(),
            )

            is FieldInput.Bool -> {
                FieldTitle(variable)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((value, label) in listOf(true to R.string.value_yes, false to R.string.value_no)) {
                        FilterChip(
                            selected = input.value == value,
                            onClick = { onInputChange(FieldInput.Bool(if (input.value == value) null else value)) },
                            label = { Text(stringResource(label)) },
                        )
                    }
                }
            }

            is FieldInput.Choices -> {
                FieldTitle(variable)
                // An archived option only shows when the notation being edited already has it.
                val options = variable.options.filter { !it.archived || it.id in input.selected }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in options) {
                        val selected = option.id in input.selected
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = when {
                                    selected -> input.selected - option.id
                                    variable.multiple -> input.selected + option.id
                                    else -> setOf(option.id)
                                }
                                onInputChange(FieldInput.Choices(next))
                            },
                            label = { Text(option.label) },
                        )
                    }
                }
            }

            is FieldInput.Items -> {
                val addDraft = {
                    val value = input.draft.trim()
                    if (value.isNotEmpty()) onInputChange(FieldInput.Items(input.items + value, ""))
                }
                if (input.items.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        input.items.forEachIndexed { index, item ->
                            InputChip(
                                selected = false,
                                onClick = { onInputChange(input.copy(items = input.items.filterIndexed { i, _ -> i != index })) },
                                label = { Text(item) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_remove),
                                        modifier = Modifier.size(InputChipDefaults.IconSize),
                                    )
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = input.draft,
                    onValueChange = { onInputChange(input.copy(draft = FieldInputConverter.limitText(variable, input.draft, it))) },
                    label = { Text(variable.name) },
                    suffix = unitSuffix(variable),
                    isError = error != null,
                    supportingText = supportingText(variable, error, null) ?: { Text(stringResource(R.string.input_list_hint)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = addDraft, enabled = input.draft.isNotBlank()) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add_value))
                        }
                    },
                    keyboardOptions = keyboardOptions(variable.type, ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addDraft() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun FieldTitle(variable: Variable) {
    Text(variable.name, style = MaterialTheme.typography.titleMedium)
}

private fun unitSuffix(variable: Variable): (@Composable () -> Unit)? =
    variable.unit?.takeIf { it.isNotBlank() }?.let { unit -> { Text(unit) } }

private fun keyboardOptions(type: VariableType, imeAction: ImeAction) = KeyboardOptions(
    keyboardType = when (type) {
        VariableType.INT -> KeyboardType.Number
        VariableType.FLOAT -> KeyboardType.Decimal
        else -> KeyboardType.Text
    },
    capitalization = if (type.isText) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
    imeAction = imeAction,
)

/**
 * The error when there is one, else the allowed range of a numeric variable or, with [textLength],
 * the characters used out of the limit of a short text, else nothing.
 */
@Composable
private fun supportingText(variable: Variable, error: InputError?, textLength: Int?): (@Composable () -> Unit)? {
    val min = variable.min?.toDisplayString()
    val max = variable.max?.toDisplayString()
    val maxLength = variable.type.maxTextLength
    val text = when (error) {
        InputError.TOO_LONG -> stringResource(R.string.input_error_too_long, maxLength ?: 0)
        InputError.NOT_A_NUMBER -> stringResource(R.string.input_error_not_a_number)
        InputError.NOT_AN_INTEGER -> stringResource(R.string.input_error_not_an_integer)
        InputError.BELOW_MIN -> stringResource(R.string.input_error_below_min, min.orEmpty())
        InputError.ABOVE_MAX -> stringResource(R.string.input_error_above_max, max.orEmpty())
        null -> when {
            maxLength != null && textLength != null -> stringResource(R.string.input_text_length, textLength, maxLength)
            !variable.type.isNumeric -> null
            min != null && max != null -> stringResource(R.string.input_range, min, max)
            min != null -> stringResource(R.string.input_range_min, min)
            max != null -> stringResource(R.string.input_range_max, max)
            else -> null
        }
    } ?: return null
    return { if (error != null) ErrorText(text) else Text(text) }
}
