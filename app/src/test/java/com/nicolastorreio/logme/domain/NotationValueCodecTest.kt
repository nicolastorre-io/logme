package com.nicolastorreio.logme.domain

import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.VariableType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotationValueCodecTest {

    private fun roundTrip(type: VariableType, multiple: Boolean, value: NotationValue) =
        NotationValueCodec.decode(type, multiple, NotationValueCodec.encode(value))

    @Test
    fun `scalar values survive a round trip`() {
        assertEquals(NotationValue.Text("slept badly"), roundTrip(VariableType.TEXT, false, NotationValue.Text("slept badly")))
        assertEquals(NotationValue.Text("a day\nin two lines"), roundTrip(VariableType.PAGE, false, NotationValue.Text("a day\nin two lines")))
        assertEquals(NotationValue.Number(72.5), roundTrip(VariableType.FLOAT, false, NotationValue.Number(72.5)))
        assertEquals(NotationValue.Number(8.0), roundTrip(VariableType.INT, false, NotationValue.Number(8.0)))
        assertEquals(NotationValue.Bool(true), roundTrip(VariableType.BOOLEAN, false, NotationValue.Bool(true)))
        assertEquals(NotationValue.Bool(false), roundTrip(VariableType.BOOLEAN, false, NotationValue.Bool(false)))
    }

    @Test
    fun `numbers and booleans go in the numeric column, text in the text column`() {
        assertEquals(StoredValue(72.5, null), NotationValueCodec.encode(NotationValue.Number(72.5)))
        assertEquals(StoredValue(1.0, null), NotationValueCodec.encode(NotationValue.Bool(true)))
        assertEquals(StoredValue(null, "ok"), NotationValueCodec.encode(NotationValue.Text("ok")))
    }

    @Test
    fun `choices are stored as a json array of option ids`() {
        val value = NotationValue.Choices(listOf(3, 12))
        assertEquals(StoredValue(null, "[3,12]"), NotationValueCodec.encode(value))
        assertEquals(value, roundTrip(VariableType.CHOICE, true, value))
        assertEquals(NotationValue.Choices(listOf(3)), roundTrip(VariableType.CHOICE, false, NotationValue.Choices(listOf(3))))
    }

    @Test
    fun `text lists keep quotes, commas and line breaks`() {
        val value = NotationValue.TextList(listOf("a \"quoted\" word", "one, two", "line\nbreak", "é ✓"))
        assertEquals(value, roundTrip(VariableType.TEXT, true, value))
    }

    @Test
    fun `number lists survive a round trip`() {
        val value = NotationValue.NumberList(listOf(120.0, 80.5, -3.0))
        assertEquals(value, roundTrip(VariableType.FLOAT, true, value))
        assertEquals(value, roundTrip(VariableType.INT, true, value))
    }

    @Test
    fun `columns that don't fit the variable decode to null`() {
        assertNull(NotationValueCodec.decode(VariableType.FLOAT, false, StoredValue(null, "text")))
        assertNull(NotationValueCodec.decode(VariableType.CHOICE, false, StoredValue(null, "not json")))
        assertNull(NotationValueCodec.decode(VariableType.CHOICE, false, StoredValue(4.0, null)))
        assertNull(NotationValueCodec.decode(VariableType.TEXT, false, StoredValue(null, null)))
    }
}
