package app.logme.domain.model

enum class VariableType {
    TEXT,
    INT,
    FLOAT,
    BOOLEAN,
    CHOICE;

    val isNumeric: Boolean get() = this == INT || this == FLOAT
}

data class VariableOption(
    val id: Long = 0,
    val label: String,
    val archived: Boolean = false,
)

/**
 * Something the user follows. [multiple] means several values in one notation: a free list for
 * TEXT / INT / FLOAT, several ticked options for CHOICE.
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
