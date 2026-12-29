package com.sqftware.gamenight.games.kickback

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Reads games paused before sets had piles of their own, and while a player could be half done with drawing back up or discarding. */
internal object Mended : JsonTransformingSerializer<KickbackState>(KickbackState.serializer()) {
    private val piles = Json.parseToJsonElement(
        """[{"name":"played"}, {"cards":[],"faces":"UP","label":"Last set","layout":"ROW","place":["middle",{}]}, {"name":"spent"}, {"cards":[],"faces":"DOWN","label":"Played"}]""",
    ).jsonArray

    override fun transformDeserialize(element: JsonElement): JsonElement {
        val state = element.jsonObject
        if ("isEnding" !in state) return element
        val table = state.getValue("table").jsonObject

        return JsonObject(state - "isEnding" - "hit" + ("table" to JsonObject(table + ("piles" to JsonArray(table.getValue("piles").jsonArray + piles)))))
    }
}
