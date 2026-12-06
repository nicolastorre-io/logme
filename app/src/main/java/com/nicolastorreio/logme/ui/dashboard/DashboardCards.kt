package com.nicolastorreio.logme.ui.dashboard

import com.nicolastorreio.logme.domain.model.Notation
import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.toDisplayText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ChartPoint(val time: Instant, val value: Double)

/** The answer recorded on one day (the last one when there are several), null when none. */
data class DayMark(val date: LocalDate, val value: Boolean?)

data class OptionCount(val label: String, val count: Int)

data class TextEntry(val time: Instant, val text: String)

/** What the dashboard shows for one variable over the chosen period. */
sealed interface VariableCard {
    val variable: Variable

    /** INT / FLOAT. A list notation counts as one point, its average. */
    data class Numeric(
        override val variable: Variable,
        val points: List<ChartPoint>,
        val latest: Double,
        val min: Double,
        val max: Double,
        val average: Double,
    ) : VariableCard

    data class Bool(
        override val variable: Variable,
        val yes: Int,
        val no: Int,
        val days: List<DayMark>,
    ) : VariableCard

    data class Choice(override val variable: Variable, val entries: Int, val counts: List<OptionCount>) : VariableCard

    /** TEXT, single or list: the latest entries, newest first. */
    data class Texts(override val variable: Variable, val entries: Int, val latest: List<TextEntry>) : VariableCard

    /** A followed variable with nothing recorded in the period. */
    data class Empty(override val variable: Variable) : VariableCard
}

object DashboardCardBuilder {
    const val STRIP_DAYS = 30
    const val LATEST_TEXTS = 3

    /**
     * One card per variable the notebook follows, in the notebook's order, then one per other variable
     * that still has notations in the period (unfollowed or archived since).
     * [notations] are the notebook's notations of the period, oldest first.
     */
    fun build(
        notebook: Notebook,
        variables: List<Variable>,
        notations: List<Notation>,
        today: LocalDate,
        zone: ZoneId,
        periodDays: Long?,
    ): List<VariableCard> {
        val variablesById = variables.associateBy { it.id }
        val byVariable = notations.groupBy { it.variableId }
        val followed = notebook.variableIds.mapNotNull { variablesById[it] }.filterNot { it.archived && it.id !in byVariable }
        val others = byVariable.keys
            .filter { it !in notebook.variableIds }
            .mapNotNull { variablesById[it] }
            .sortedBy { it.name.lowercase() }
        val stripDays = (periodDays ?: STRIP_DAYS.toLong()).coerceAtMost(STRIP_DAYS.toLong()).toInt()
        return (followed + others).map { card(it, byVariable[it.id].orEmpty(), today, zone, stripDays) }
    }

    private fun card(variable: Variable, notations: List<Notation>, today: LocalDate, zone: ZoneId, stripDays: Int): VariableCard {
        if (notations.isEmpty()) return VariableCard.Empty(variable)
        return when (notations.first().value) {
            is NotationValue.Number, is NotationValue.NumberList -> numeric(variable, notations)
            is NotationValue.Bool -> bool(variable, notations, today, zone, stripDays)
            is NotationValue.Choices -> choice(variable, notations)
            is NotationValue.Text, is NotationValue.TextList -> texts(variable, notations)
        }
    }

    private fun numeric(variable: Variable, notations: List<Notation>): VariableCard {
        val points = notations.mapNotNull { notation ->
            when (val value = notation.value) {
                is NotationValue.Number -> ChartPoint(notation.recordedAt, value.value)
                is NotationValue.NumberList -> value.values.takeIf { it.isNotEmpty() }?.let { ChartPoint(notation.recordedAt, it.average()) }
                else -> null
            }
        }
        if (points.isEmpty()) return VariableCard.Empty(variable)
        val values = points.map { it.value }
        return VariableCard.Numeric(variable, points, values.last(), values.min(), values.max(), values.average())
    }

    private fun bool(variable: Variable, notations: List<Notation>, today: LocalDate, zone: ZoneId, stripDays: Int): VariableCard {
        val answers = notations.mapNotNull { notation -> (notation.value as? NotationValue.Bool)?.let { notation.recordedAt to it.value } }
        // Oldest first, so the last answer of a day wins.
        val byDay = answers.associate { (time, value) -> time.atZone(zone).toLocalDate() to value }
        val days = (stripDays - 1 downTo 0).map { ago -> today.minusDays(ago.toLong()).let { DayMark(it, byDay[it]) } }
        return VariableCard.Bool(variable, answers.count { it.second }, answers.count { !it.second }, days)
    }

    private fun choice(variable: Variable, notations: List<Notation>): VariableCard {
        val picked = notations.flatMap { (it.value as? NotationValue.Choices)?.optionIds.orEmpty() }.groupingBy { it }.eachCount()
        val counts = variable.options
            .filter { !it.archived || it.id in picked }
            .map { OptionCount(it.label, picked[it.id] ?: 0) }
        return VariableCard.Choice(variable, notations.size, counts)
    }

    private fun texts(variable: Variable, notations: List<Notation>): VariableCard {
        val latest = notations.takeLast(LATEST_TEXTS).reversed().map { TextEntry(it.recordedAt, it.value.toDisplayText(variable, "", "")) }
        return VariableCard.Texts(variable, notations.size, latest)
    }
}
