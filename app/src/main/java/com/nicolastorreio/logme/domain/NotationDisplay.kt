package com.nicolastorreio.logme.domain

import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.Variable

/** The notebook the user last chose, else the first one. */
fun List<Notebook>.current(selectedId: Long?): Notebook? = firstOrNull { it.id == selectedId } ?: firstOrNull()

/** A value as shown in lists: numbers with the unit, choices as their labels, lists joined with commas. */
fun NotationValue.toDisplayText(variable: Variable, yesLabel: String, noLabel: String): String {
    fun withUnit(text: String) = variable.unit?.takeIf { it.isNotBlank() }?.let { "$text $it" } ?: text
    return when (this) {
        is NotationValue.Text -> value
        is NotationValue.Number -> withUnit(value.toDisplayString())
        is NotationValue.Bool -> if (value) yesLabel else noLabel
        is NotationValue.Choices -> {
            val labels = variable.options.associate { it.id to it.label }
            optionIds.mapNotNull { labels[it] }.joinToString(", ")
        }
        is NotationValue.TextList -> values.joinToString(", ")
        is NotationValue.NumberList -> withUnit(values.joinToString(", ") { it.toDisplayString() })
    }
}
