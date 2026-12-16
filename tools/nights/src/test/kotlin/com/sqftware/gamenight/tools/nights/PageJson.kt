package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** A pile's name as the page's `keyOf` has it. */
internal val PileId.key get() = seat?.let { "$name:${it.index}" } ?: name

/** [value] as the page reads it, with each pile by its [key]. */
internal fun json(value: Any?): JsonElement = when (value) {
    is JsonElement -> value
    is Move -> Json.encodeToJsonElement(Move.serializer(), value)
    is Piece -> Json.encodeToJsonElement(Piece.serializer(), value)
    is PileId -> JsonPrimitive(value.key)
    is Map<*, *> -> JsonObject(value.entries.associate { (key, each) -> ((key as? PileId)?.key ?: "$key") to json(each) })
    is Iterable<*> -> JsonArray(value.map(::json))
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    else -> JsonPrimitive(value as String?)
}
