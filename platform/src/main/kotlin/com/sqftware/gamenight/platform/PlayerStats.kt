package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Outcome
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private const val GAMES = "games"

/** How this device's player has done at each game, over every night they have played. */
class PlayerStats(private val store: KeyValueStore) {
    private val format = MapSerializer(String.serializer(), Tally.serializer())

    // A device that comes back to a game is shown again how it ended
    private val counted = mutableSetOf<String>()

    /** By the game's name. */
    val tallies: Map<String, Tally>
        get() = store[GAMES]?.let { runCatching { Json.decodeFromString(format, it) }.getOrNull() }.orEmpty()

    /** Counts each game that ends for this device's player, whose [places] these are, for as long as they are [atTheTable]. */
    suspend fun <T> during(places: Flow<Place?>, atTheTable: suspend () -> T): T = coroutineScope {
        val counting = launch {
            places.collectLatest { place -> place?.link?.snapshots?.collect { shown -> shown.outcome?.let { count(place, it) } } }
        }

        try {
            atTheTable()
        } finally {
            counting.cancel()
        }
    }

    private fun count(place: Place, outcome: Outcome) {
        val seat = place.seat ?: return
        val game = place.game ?: return

        if (place.match != null && counted.add(place.match)) {
            val before = tallies

            store[GAMES] = Json.encodeToString(format, before + (game to (before[game] ?: Tally()).with(outcome, seat)))
        }
    }
}
