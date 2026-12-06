package com.nicolastorreio.logme.domain.model

/** A set of followed variables ([variableIds], in display order) and the notations recorded for them. */
data class Notebook(
    val id: Long = 0,
    val name: String,
    val reminderMinutes: Int? = null,
    val variableIds: List<Long> = emptyList(),
    /** Left out of every list until the user asks for the hidden notebooks. */
    val hidden: Boolean = false,
)
