package com.nicolastorreio.logme.domain

import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.Variable
import com.nicolastorreio.logme.domain.model.VariableOption
import com.nicolastorreio.logme.domain.model.VariableType
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldInputConverterTest {

    private val weight = Variable(name = "Weight", type = VariableType.FLOAT, unit = "kg", min = 30.0, max = 200.0)
    private val steps = Variable(name = "Steps", type = VariableType.INT, min = 0.0)
    private val note = Variable(name = "Note", type = VariableType.TEXT)
    private val journal = Variable(name = "Journal", type = VariableType.PAGE)
    private val pressure = Variable(name = "Pressure", type = VariableType.INT, multiple = true, min = 0.0)
    private val meals = Variable(name = "Meals", type = VariableType.TEXT, multiple = true)
    private val symptoms = Variable(
        name = "Symptoms",
        type = VariableType.CHOICE,
        multiple = true,
        options = listOf(VariableOption(1, "Headache"), VariableOption(2, "Nausea"), VariableOption(3, "Fatigue")),
    )

    private fun valid(value: NotationValue) = ConversionResult.Valid(value)
    private fun invalid(error: InputError) = ConversionResult.Invalid(error)

    @Test
    fun `an empty input records nothing`() {
        assertEquals(ConversionResult.Empty, FieldInputConverter.toValue(weight, FieldInput.Text("  ")))
        assertEquals(ConversionResult.Empty, FieldInputConverter.toValue(note, FieldInput.Text("")))
        assertEquals(ConversionResult.Empty, FieldInputConverter.toValue(steps, FieldInput.Bool(null)))
        assertEquals(ConversionResult.Empty, FieldInputConverter.toValue(symptoms, FieldInput.Choices()))
        assertEquals(ConversionResult.Empty, FieldInputConverter.toValue(meals, FieldInput.Items(emptyList(), " ")))
    }

    @Test
    fun `numbers accept a comma or a dot`() {
        assertEquals(valid(NotationValue.Number(72.5)), FieldInputConverter.toValue(weight, FieldInput.Text("72,5")))
        assertEquals(valid(NotationValue.Number(72.5)), FieldInputConverter.toValue(weight, FieldInput.Text(" 72.5 ")))
    }

    @Test
    fun `numbers are checked against the variable`() {
        assertEquals(invalid(InputError.NOT_A_NUMBER), FieldInputConverter.toValue(weight, FieldInput.Text("heavy")))
        assertEquals(invalid(InputError.NOT_A_NUMBER), FieldInputConverter.toValue(weight, FieldInput.Text("NaN")))
        assertEquals(invalid(InputError.NOT_AN_INTEGER), FieldInputConverter.toValue(steps, FieldInput.Text("12.5")))
        assertEquals(invalid(InputError.BELOW_MIN), FieldInputConverter.toValue(weight, FieldInput.Text("29.9")))
        assertEquals(invalid(InputError.ABOVE_MAX), FieldInputConverter.toValue(weight, FieldInput.Text("200.1")))
        assertEquals(valid(NotationValue.Number(30.0)), FieldInputConverter.toValue(weight, FieldInput.Text("30")))
        assertEquals(valid(NotationValue.Number(200.0)), FieldInputConverter.toValue(weight, FieldInput.Text("200")))
    }

    @Test
    fun `text is trimmed`() {
        assertEquals(valid(NotationValue.Text("slept badly")), FieldInputConverter.toValue(note, FieldInput.Text(" slept badly ")))
    }

    @Test
    fun `a short text holds 255 characters at most, a page has no limit`() {
        val full = "a".repeat(255)
        assertEquals(valid(NotationValue.Text(full)), FieldInputConverter.toValue(note, FieldInput.Text(full)))
        assertEquals(valid(NotationValue.Text(full)), FieldInputConverter.toValue(note, FieldInput.Text("  $full  ")))
        assertEquals(invalid(InputError.TOO_LONG), FieldInputConverter.toValue(note, FieldInput.Text(full + "a")))

        val page = "line\n".repeat(2_000)
        assertEquals(valid(NotationValue.Text(page.trim())), FieldInputConverter.toValue(journal, FieldInput.Text(page)))
    }

    @Test
    fun `each item of a text list holds 255 characters at most`() {
        val full = "a".repeat(255)
        assertEquals(
            valid(NotationValue.TextList(listOf(full, full))),
            FieldInputConverter.toValue(meals, FieldInput.Items(listOf(full), full)),
        )
        assertEquals(
            invalid(InputError.TOO_LONG),
            FieldInputConverter.toValue(meals, FieldInput.Items(listOf("soup"), full + "a")),
        )
    }

    @Test
    fun `a text field stops at the limit but lets a longer text shrink`() {
        val full = "a".repeat(255)
        assertEquals("abc", FieldInputConverter.limitText(note, "ab", "abc"))
        assertEquals(full, FieldInputConverter.limitText(note, full, full + "b"))
        assertEquals(full, FieldInputConverter.limitText(note, "a", full + "bbb"))
        // Recorded before the limit existed: it can only get shorter.
        val old = "a".repeat(300)
        assertEquals(old, FieldInputConverter.limitText(note, old, old + "b"))
        assertEquals("a".repeat(299), FieldInputConverter.limitText(note, old, "a".repeat(299)))
        assertEquals(old + "b", FieldInputConverter.limitText(journal, old, old + "b"))
    }

    @Test
    fun `a list takes its items and the value still being typed`() {
        assertEquals(
            valid(NotationValue.NumberList(listOf(120.0, 80.0, 118.0))),
            FieldInputConverter.toValue(pressure, FieldInput.Items(listOf("120", "80"), "118")),
        )
        assertEquals(
            valid(NotationValue.TextList(listOf("soup", "bread"))),
            FieldInputConverter.toValue(meals, FieldInput.Items(listOf("soup", " bread "), "")),
        )
    }

    @Test
    fun `one bad item makes the list invalid`() {
        assertEquals(
            invalid(InputError.NOT_AN_INTEGER),
            FieldInputConverter.toValue(pressure, FieldInput.Items(listOf("120", "80.5"), "")),
        )
        assertEquals(
            invalid(InputError.BELOW_MIN),
            FieldInputConverter.toValue(pressure, FieldInput.Items(listOf("120"), "-1")),
        )
    }

    @Test
    fun `choices follow the order of the variable's options`() {
        assertEquals(
            valid(NotationValue.Choices(listOf(1, 3))),
            FieldInputConverter.toValue(symptoms, FieldInput.Choices(setOf(3, 1))),
        )
    }

    @Test
    fun `a value converted to an input and back is unchanged`() {
        val cases = listOf(
            weight to NotationValue.Number(72.5),
            steps to NotationValue.Number(8000.0),
            note to NotationValue.Text("ok"),
            journal to NotationValue.Text("first line\nsecond line"),
            pressure to NotationValue.NumberList(listOf(120.0, 80.0)),
            meals to NotationValue.TextList(listOf("soup", "bread")),
            symptoms to NotationValue.Choices(listOf(1, 3)),
            Variable(name = "Sport", type = VariableType.BOOLEAN) to NotationValue.Bool(false),
        )
        for ((variable, value) in cases) {
            assertEquals(valid(value), FieldInputConverter.toValue(variable, FieldInputConverter.toInput(value)))
        }
    }

    @Test
    fun `whole numbers are shown without decimals`() {
        assertEquals("72", 72.0.toDisplayString())
        assertEquals("72.5", 72.5.toDisplayString())
        assertEquals("-3", (-3.0).toDisplayString())
    }
}
