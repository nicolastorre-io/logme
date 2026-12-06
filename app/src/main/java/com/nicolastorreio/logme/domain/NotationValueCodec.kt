package com.nicolastorreio.logme.domain

import com.nicolastorreio.logme.domain.model.NotationValue
import com.nicolastorreio.logme.domain.model.VariableType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** The two value columns of a notation row. */
data class StoredValue(val num: Double?, val text: String?)

/**
 * Notation value ↔ database columns. Scalar numbers and booleans go in `value_num`, scalar text in
 * `value_text`; choices (option ids) and free lists are a JSON array in `value_text`.
 */
object NotationValueCodec {

    fun encode(value: NotationValue): StoredValue = when (value) {
        is NotationValue.Text -> StoredValue(null, value.value)
        is NotationValue.Number -> StoredValue(value.value, null)
        is NotationValue.Bool -> StoredValue(if (value.value) 1.0 else 0.0, null)
        is NotationValue.Choices -> StoredValue(null, JsonArray(value.optionIds.map { JsonPrimitive(it) }).toString())
        is NotationValue.TextList -> StoredValue(null, JsonArray(value.values.map { JsonPrimitive(it) }).toString())
        is NotationValue.NumberList -> StoredValue(null, JsonArray(value.values.map { JsonPrimitive(it) }).toString())
    }

    /** Null when the stored columns don't fit the variable (never the case for rows written by [encode]). */
    fun decode(type: VariableType, multiple: Boolean, stored: StoredValue): NotationValue? = runCatching {
        when {
            type == VariableType.CHOICE ->
                NotationValue.Choices(array(stored).map { it.jsonPrimitive.long })
            multiple && type == VariableType.TEXT ->
                NotationValue.TextList(array(stored).map { it.jsonPrimitive.content })
            multiple && type.isNumeric ->
                NotationValue.NumberList(array(stored).map { it.jsonPrimitive.double })
            type.isText -> stored.text?.let { NotationValue.Text(it) }
            type == VariableType.BOOLEAN -> stored.num?.let { NotationValue.Bool(it != 0.0) }
            else -> stored.num?.let { NotationValue.Number(it) }
        }
    }.getOrNull()

    private fun array(stored: StoredValue): JsonArray = Json.parseToJsonElement(requireNotNull(stored.text)).jsonArray
}
