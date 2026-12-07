package com.sqftware.gamenight.platform

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A table this device hosts for those nearby. It is open while [stay] runs, until the host [leave]s. */
class HostedTable<S, M, V>(
    private val game: Game<S, M, V>,
    wire: Wire<M, V>,
    private val host: String,
    rules: Rules,
    seeds: () -> Long,
    night: Night = Night(),
) {
    private val room = Room(game, wire, host, rules, seeds, night)
    private val left = Job()
    private val reachedBy = MutableStateFlow(emptyList<String>())

    /** Where the host's own player stands. */
    val place: Flow<Place<M, V>> get() = room.place

    val night: Night get() = room.night

    /** What a guest whose device does not find the table can type to reach it, known once the table is open. */
    val typed: StateFlow<List<String>> get() = reachedBy

    /** Fails with a [java.io.IOException] if the table cannot be opened. */
    suspend fun stay(neighborhood: Neighborhood, presence: Presence) = presence.during(Stay.Hosting(game.name)) {
        neighborhood.open(Sign(host, game.name), room::serve) { typed ->
            reachedBy.value = typed

            try {
                left.join()
            } finally {
                // Only a table still open can tell its guests it has ended, so it is told here even when this is cancelled
                room.close()
            }
        }
    }

    fun leave() {
        left.complete()
    }

    /** Deals to everyone at the table, or goes back to the lobby when the game does not take that many. */
    fun deal() {
        if (!room.deal()) gather()
    }

    /** Puts the game away, finished or not, and goes back to the lobby. */
    fun gather() = room.gather()

    fun clearBoard() = room.clearBoard()
}
