package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Seat
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Has [told] hear of every game that ends with a seat played on this device, once however often its end is shown. */
class EndedGames(private val now: () -> Instant = Clock.System::now, private val told: (PastGame) -> Unit) {
    // A device that comes back to a game is shown again how it ended
    private val ended = mutableSetOf<String>()

    /** Follows the game at each of these [places] in turn, for as long as this device is [atTheTable]. */
    suspend fun <T> during(places: Flow<Place?>, atTheTable: suspend () -> T): T = coroutineScope {
        val following = launch { places.collectLatest { it?.follow() } }

        try {
            atTheTable()
        } finally {
            following.cancel()
        }
    }

    private suspend fun Place.follow() {
        // One without a seat only watches
        val link = links.firstOrNull { it.seat != null }

        if (match != null && game != null && link != null) follow(match, game, players, seat, link, rules)
    }

    /** Follows the game called [match], of [game], played by these [rules], by the [link] of any seat played here. This device's player has the seat [own], unless everyone plays on it. */
    suspend fun follow(match: String, game: String, players: List<String>, own: Seat?, link: SeatLink, rules: Map<String, String>?) = link.snapshots.collect { shown ->
        val outcome = shown.outcome

        if (outcome != null && ended.add(match)) told(PastGame(match, game, now(), players, outcome, outcome.places.map(shown.view::scoreOf), own, rules))
    }
}
