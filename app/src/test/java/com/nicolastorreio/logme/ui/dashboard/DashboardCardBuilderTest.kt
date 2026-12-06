package com.nicolastorreio.logme.ui.dashboard

import com.nicolastorreio.logme.domain.model.Notation
import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableOption
import com.nicolastorreio.logme.domain.model.VariableType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class DashboardCardBuilderTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 5)

    private val weight = Variable(id = 1, name = "Weight", type = VariableType.FLOAT, unit = "kg")
    private val sport = Variable(id = 2, name = "Sport", type = VariableType.BOOLEAN)
    private val symptoms = Variable(
        id = 3,
        name = "Symptoms",
        type = VariableType.CHOICE,
        multiple = true,
        options = listOf(VariableOption(10, "Headache"), VariableOption(11, "Nausea"), VariableOption(12, "Old", archived = true)),
    )
    private val note = Variable(id = 4, name = "Note", type = VariableType.TEXT)
    private val pressure = Variable(id = 5, name = "Pressure", type = VariableType.INT, multiple = true)
    private val variables = listOf(weight, sport, symptoms, note, pressure)

    private var nextId = 1L

    private fun notation(variable: Variable, day: Int, hour: Int, value: NotationValue) = Notation(
        id = nextId++,
        notebookId = 1,
        variableId = variable.id,
        recordedAt = LocalDateTime.of(2026, 12, day, hour, 0).toInstant(zone),
        value = value,
    )

    private fun build(notebook: Notebook, notations: List<Notation>, periodDays: Long? = 7) =
        DashboardCardBuilder.build(notebook, variables, notations.sortedBy { it.recordedAt }, today, zone, periodDays)

    private fun notebook(vararg followed: Variable) = Notebook(id = 1, name = "Health", variableIds = followed.map { it.id })

    @Test
    fun `numbers give the latest value and the min, max and average`() {
        val cards = build(
            notebook(weight),
            listOf(
                notation(weight, 1, 8, NotationValue.Number(72.0)),
                notation(weight, 3, 8, NotationValue.Number(74.0)),
                notation(weight, 5, 8, NotationValue.Number(73.0)),
            ),
        )
        val card = cards.single() as VariableCard.Numeric
        assertEquals(listOf(72.0, 74.0, 73.0), card.points.map { it.value })
        assertEquals(73.0, card.latest, 0.0)
        assertEquals(72.0, card.min, 0.0)
        assertEquals(74.0, card.max, 0.0)
        assertEquals(73.0, card.average, 0.0)
    }

    @Test
    fun `a list of numbers counts as one point, its average`() {
        val cards = build(notebook(pressure), listOf(notation(pressure, 5, 8, NotationValue.NumberList(listOf(120.0, 80.0)))))
        val card = cards.single() as VariableCard.Numeric
        assertEquals(listOf(100.0), card.points.map { it.value })
    }

    @Test
    fun `yes and no are counted and the last answer of a day marks that day`() {
        val cards = build(
            notebook(sport),
            listOf(
                notation(sport, 3, 8, NotationValue.Bool(true)),
                notation(sport, 5, 8, NotationValue.Bool(true)),
                notation(sport, 5, 20, NotationValue.Bool(false)),
            ),
        )
        val card = cards.single() as VariableCard.Bool
        assertEquals(2, card.yes)
        assertEquals(1, card.no)
        assertEquals(7, card.days.size)
        assertEquals(today, card.days.last().date)
        assertEquals(false, card.days.last().value)
        assertEquals(true, card.days.first { it.date == today.minusDays(2) }.value)
        assertEquals(null, card.days.first { it.date == today.minusDays(1) }.value)
    }

    @Test
    fun `the day strip never goes beyond thirty days`() {
        val notations = listOf(notation(sport, 5, 8, NotationValue.Bool(true)))
        assertEquals(30, (build(notebook(sport), notations, periodDays = 365).single() as VariableCard.Bool).days.size)
        assertEquals(30, (build(notebook(sport), notations, periodDays = null).single() as VariableCard.Bool).days.size)
    }

    @Test
    fun `choices are counted per option, archived options only when used`() {
        val cards = build(
            notebook(symptoms),
            listOf(
                notation(symptoms, 4, 8, NotationValue.Choices(listOf(10, 11))),
                notation(symptoms, 5, 8, NotationValue.Choices(listOf(10))),
            ),
        )
        val card = cards.single() as VariableCard.Choice
        assertEquals(2, card.entries)
        assertEquals(listOf(OptionCount("Headache", 2), OptionCount("Nausea", 1)), card.counts)

        val withArchived = build(notebook(symptoms), listOf(notation(symptoms, 5, 8, NotationValue.Choices(listOf(12)))))
        assertTrue(OptionCount("Old", 1) in (withArchived.single() as VariableCard.Choice).counts)
    }

    @Test
    fun `texts show the three latest entries, newest first`() {
        val cards = build(
            notebook(note),
            (1..5).map { notation(note, it, 8, NotationValue.Text("day $it")) },
        )
        val card = cards.single() as VariableCard.Texts
        assertEquals(5, card.entries)
        assertEquals(listOf("day 5", "day 4", "day 3"), card.latest.map { it.text })
    }

    @Test
    fun `followed variables come first in the notebook's order, then the others that have data`() {
        val cards = build(
            notebook(sport, weight),
            listOf(
                notation(weight, 5, 8, NotationValue.Number(72.0)),
                notation(note, 5, 8, NotationValue.Text("unfollowed since")),
            ),
        )
        assertEquals(listOf("Sport", "Weight", "Note"), cards.map { it.variable.name })
        assertTrue(cards.first() is VariableCard.Empty)
    }

    @Test
    fun `an archived variable without data in the period is left out`() {
        val archived = weight.copy(archived = true)
        val cards = DashboardCardBuilder.build(notebook(weight, sport), listOf(archived, sport), emptyList(), today, zone, 7)
        assertEquals(listOf("Sport"), cards.map { it.variable.name })
    }
}
