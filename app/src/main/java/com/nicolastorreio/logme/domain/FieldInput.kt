package com.nicolastorreio.logme.domain

import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableType
import kotlin.math.abs

/** What the user has typed or ticked for one variable in a form, before validation. */
sealed interface FieldInput {
    /** Scalar TEXT, PAGE, INT and FLOAT. */
    data class Text(val text: String = "") : FieldInput

    data class Bool(val value: Boolean? = null) : FieldInput

    data class Choices(val selected: Set<Long> = emptySet()) : FieldInput

    /** Free lists: the values already added, and the one being typed. */
    data class Items(val items: List<String> = emptyList(), val draft: String = "") : FieldInput
}

enum class InputError { NOT_A_NUMBER, NOT_AN_INTEGER, BELOW_MIN, ABOVE_MAX, TOO_LONG }

sealed interface ConversionResult {
    /** Nothing entered: no notation is recorded for this variable. */
    data object Empty : ConversionResult

    data class Valid(val value: NotationValue) : ConversionResult

    data class Invalid(val error: InputError) : ConversionResult
}

/** Form input ↔ notation value, with the variable's rules (number format, integer, min / max, text length). */
object FieldInputConverter {

    fun emptyInput(variable: Variable): FieldInput = when {
        variable.type == VariableType.CHOICE -> FieldInput.Choices()
        variable.type == VariableType.BOOLEAN -> FieldInput.Bool()
        variable.multiple -> FieldInput.Items()
        else -> FieldInput.Text()
    }

    fun toValue(variable: Variable, input: FieldInput): ConversionResult = when (input) {
        is FieldInput.Bool ->
            input.value?.let { ConversionResult.Valid(NotationValue.Bool(it)) } ?: ConversionResult.Empty

        is FieldInput.Choices -> {
            // Kept in the variable's option order, whatever the order of the taps.
            val ids = variable.options.map { it.id }.filter { it in input.selected }
            if (ids.isEmpty()) ConversionResult.Empty else ConversionResult.Valid(NotationValue.Choices(ids))
        }

        is FieldInput.Text -> {
            val text = input.text.trim()
            when {
                text.isEmpty() -> ConversionResult.Empty
                variable.type.isNumeric -> when (val parsed = parseNumber(variable, text)) {
                    is Parsed.Ok -> ConversionResult.Valid(NotationValue.Number(parsed.number))
                    is Parsed.Error -> ConversionResult.Invalid(parsed.error)
                }
                isTooLong(variable, text) -> ConversionResult.Invalid(InputError.TOO_LONG)
                else -> ConversionResult.Valid(NotationValue.Text(text))
            }
        }

        is FieldInput.Items -> {
            // A value typed but not added yet counts too.
            val items = (input.items + input.draft).map { it.trim() }.filter { it.isNotEmpty() }
            when {
                items.isEmpty() -> ConversionResult.Empty
                variable.type.isNumeric -> {
                    val parsed = items.map { parseNumber(variable, it) }
                    val error = parsed.filterIsInstance<Parsed.Error>().firstOrNull()
                    if (error != null) ConversionResult.Invalid(error.error)
                    else ConversionResult.Valid(NotationValue.NumberList(parsed.filterIsInstance<Parsed.Ok>().map { it.number }))
                }
                items.any { isTooLong(variable, it) } -> ConversionResult.Invalid(InputError.TOO_LONG)
                else -> ConversionResult.Valid(NotationValue.TextList(items))
            }
        }
    }

    fun toInput(value: NotationValue): FieldInput = when (value) {
        is NotationValue.Text -> FieldInput.Text(value.value)
        is NotationValue.Number -> FieldInput.Text(value.value.toDisplayString())
        is NotationValue.Bool -> FieldInput.Bool(value.value)
        is NotationValue.Choices -> FieldInput.Choices(value.optionIds.toSet())
        is NotationValue.TextList -> FieldInput.Items(value.values)
        is NotationValue.NumberList -> FieldInput.Items(value.values.map { it.toDisplayString() })
    }

    /**
     * What a text field keeps of a change: the text can't grow past the variable's limit, but a text
     * already over it (recorded before the limit existed) can still be shortened.
     */
    fun limitText(variable: Variable, previous: String, next: String): String {
        val max = variable.type.maxTextLength ?: return next
        return when {
            next.length <= max || next.length < previous.length -> next
            previous.length >= max -> previous
            else -> next.take(max)
        }
    }

    private fun isTooLong(variable: Variable, text: String): Boolean =
        variable.type.maxTextLength?.let { text.length > it } ?: false

    private sealed interface Parsed {
        data class Ok(val number: Double) : Parsed
        data class Error(val error: InputError) : Parsed
    }

    private fun parseNumber(variable: Variable, text: String): Parsed {
        val number = text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: return Parsed.Error(InputError.NOT_A_NUMBER)
        val min = variable.min
        val max = variable.max
        return when {
            variable.type == VariableType.INT && number % 1.0 != 0.0 -> Parsed.Error(InputError.NOT_AN_INTEGER)
            min != null && number < min -> Parsed.Error(InputError.BELOW_MIN)
            max != null && number > max -> Parsed.Error(InputError.ABOVE_MAX)
            else -> Parsed.Ok(number)
        }
    }
}

/** `72` for whole numbers, `72.5` otherwise. */
fun Double.toDisplayString(): String =
    if (this % 1.0 == 0.0 && abs(this) < 1e15) toLong().toString() else toString()
