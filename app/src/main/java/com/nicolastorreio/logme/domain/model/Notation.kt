package com.nicolastorreio.logme.domain.model

import java.time.Instant

sealed interface NotationValue {
    data class Text(val value: String) : NotationValue

    /** INT and FLOAT variables. */
    data class Number(val value: Double) : NotationValue

    data class Bool(val value: Boolean) : NotationValue

    /** CHOICE variables, single or multiple. */
    data class Choices(val optionIds: List<Long>) : NotationValue

    data class TextList(val values: List<String>) : NotationValue

    data class NumberList(val values: List<Double>) : NotationValue
}

/** One value of one variable in one notebook, with the moment it was recorded. */
data class Notation(
    val id: Long = 0,
    val notebookId: Long,
    val variableId: Long,
    val recordedAt: Instant,
    val value: NotationValue,
)
