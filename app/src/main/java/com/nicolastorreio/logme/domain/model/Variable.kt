package com.nicolastorreio.logme.domain.model

/** Stored by name in the database: a constant can be added, never renamed. */
enum class VariableType {
    /** A short text, [SHORT_TEXT_MAX_LENGTH] characters at most. */
    TEXT,

    /** A free text of any length, one per notation. */
    PAGE,
    INT,
    FLOAT,
    BOOLEAN,
    CHOICE;

    val isNumeric: Boolean get() = this == INT || this == FLOAT

    /** TEXT and PAGE are both recorded as a `NotationValue.Text`. */
    val isText: Boolean get() = this == TEXT || this == PAGE

    /** Whether a notation can hold several values (a free list, or several ticked options). */
    val allowsMultiple: Boolean get() = this != BOOLEAN && this != PAGE

    /** The longest text one value can hold (each item of a free list counts alone), null when there is no limit. */
    val maxTextLength: Int? get() = if (this == TEXT) SHORT_TEXT_MAX_LENGTH else null

    companion object {
        const val SHORT_TEXT_MAX_LENGTH = 255
    }
}

data class VariableOption(
    val id: Long = 0,
    val label: String,
    val archived: Boolean = false,
)

/**
 * Something the user follows. [multiple] means several values in one notation: a free list for
 * TEXT / INT / FLOAT, several ticked options for CHOICE (never for BOOLEAN and PAGE).
 */
data class Variable(
    val id: Long = 0,
    val name: String,
    val type: VariableType,
    val multiple: Boolean = false,
    val unit: String? = null,
    val min: Double? = null,
    val max: Double? = null,
    val archived: Boolean = false,
    val options: List<VariableOption> = emptyList(),
) {
    val activeOptions: List<VariableOption> get() = options.filterNot { it.archived }
}
