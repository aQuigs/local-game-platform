package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat

/** What only one scenario has going on, and its rules for that. */
sealed interface Own {
    /** The points [seat] has from it, which everyone can see. */
    fun points(seat: Seat): Int = 0

    /** The [state] with what came of the mover's move since [before], once that is paid for. */
    fun reached(state: CatanState, before: CatanState): CatanState = state

    /** The [state] with what this has to give for the number just rolled. */
    fun rolled(state: CatanState): CatanState = state

    /** Where the ships of [seat] have come to something, which ends a route there as a building of its own does. */
    fun landings(state: CatanState, seat: Seat): Set<Corner> = emptySet()

    /** Whether the mover may move the pirate, where there is one. */
    fun freesPirate(state: CatanState): Boolean = true

    /** How the game has ended before anyone had the points to win it, if it has. */
    fun ended(state: CatanState): Ending? = null
}

/** With what the last word says of [why]. */
class Ending(val outcome: Outcome, val why: String)

/** Most have nothing. */
data object Plain : Own
