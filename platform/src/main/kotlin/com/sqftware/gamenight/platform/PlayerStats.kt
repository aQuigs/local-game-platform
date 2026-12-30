package com.sqftware.gamenight.platform

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private const val GAMES = "games"

/** How this device's player has done at each game, over every night they have played. */
class PlayerStats(private val store: KeyValueStore) {
    private val format = MapSerializer(String.serializer(), Tally.serializer())

    /** By the game's name. */
    val tallies: Map<String, Tally>
        get() = store[GAMES]?.let { runCatching { Json.decodeFromString(format, it) }.getOrNull() }.orEmpty()

    /** A game that everyone played on this device counts for nobody. */
    fun count(past: PastGame) {
        val seat = past.own ?: return
        val before = tallies

        store[GAMES] = Json.encodeToString(format, before + (past.game to (before[past.game] ?: Tally()).with(past.outcome, seat)))
    }
}
