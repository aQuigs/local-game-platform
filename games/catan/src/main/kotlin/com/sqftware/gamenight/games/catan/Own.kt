package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat

/** What only one scenario has going on, and its rules for that. */
sealed interface Own {
    /** The points [seat] has from it, which everyone can see. */
    fun points(seat: Seat): Int = 0

    /** The [state] with what came of the move that whoever's turn it was [before] has made, once that is paid for, which may have passed the turn on. */
    fun reached(state: CatanState, before: CatanState): CatanState = state

    /** The [state] with what the roll does here, before the lands give anything. */
    fun rolled(state: CatanState): CatanState = state

    /** Where the ships of [seat] have come to something, which ends a route there as a building of its own does. */
    fun landings(state: CatanState, seat: Seat): Set<Corner> = emptySet()

    /** Where nobody may start. */
    val closed: Set<Corner> get() = emptySet()

    /** How many of its pieces of a [build] [seat] has put to a use of this. */
    fun used(seat: Seat, build: Build): Int = 0

    /** What else the mover may do once it has rolled. */
    fun choices(state: CatanState): List<Choice<CatanState>> = emptyList()

    /** What the mover is told of that. */
    fun ask(state: CatanState): String = ""

    /** Whether the mover may move the pirate, where there is one. */
    fun freesPirate(state: CatanState): Boolean = true

    /** What the pirate may take from [victim] in place of a card, if there is anything. */
    fun loot(state: CatanState, victim: Seat): Choice<CatanState>? = null

    /** How [seat] has won, on its own turn, as the last word on it, if it has. */
    fun won(state: CatanState, seat: Seat): String? = if (state.points(seat) >= state.scenario.winning) "wins with ${state.points(seat)} points" else null

    /** How the game has ended before anyone won it so, if it has. */
    fun ended(state: CatanState): Ending? = null
}

/** With the last [word]. */
class Ending(val outcome: Outcome, val word: Notice)

/** Most have nothing. */
data object Plain : Own
