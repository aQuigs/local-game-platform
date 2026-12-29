package com.sqftware.gamenight.games.stratego

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** What there is to three or four armies besides their soldiers, as each tries to put its flag on the castle, by the rules of Jumbo's Stratego 4. */
@Serializable
data class Siege(
    /** The space that each seat's flag is on. A soldier there has it. */
    val flags: List<Square>,
    /** How many fights each seat has won since it last brought back a soldier for that. */
    val wins: List<Int>,
    /** Who left a flag behind where it is, of their own accord, by whose it is. */
    val leftBy: Map<Seat, Seat> = emptyMap(),
    /** Whether the next soldier to go leaves the flag it has. */
    val isLeaving: Boolean = false,
    /** Who may bring back a soldier, before anyone goes on. */
    val recruiter: Seat? = null,
) {
    constructor(flags: List<Square>) : this(flags, flags.map { 0 })

    /** Whose flags are on [space]. */
    fun on(space: Square): Set<Seat> = flags.indices.filter { flags[it] == space }.mapTo(mutableSetOf(), ::Seat)

    /** As a soldier of [seat] sets out from [from]. */
    fun left(from: Square, seat: Seat): Siege = if (isLeaving) copy(leftBy = leftBy + on(from).associateWith { seat }) else this

    /** With what a soldier on [from] has gone [to] where it is now, or its victor is, who has all that is there too. */
    fun carried(from: Square, to: Square): Siege = if (isLeaving) this else copy(flags = flags.map { if (it == from) to else it })

    /**
     * Once [seat] may have [won][hasWon] a fight, or [taken a flag][hasFlag] that brings back a soldier, unless it cannot. Whoever wins a fight may count it
     * or not, so the last one that is needed is not counted where it would be for nothing.
     */
    fun rewarded(seat: Seat, hasWon: Boolean, hasFlag: Boolean, canRecruit: Boolean): Siege {
        val count = wins[seat.index] + if (hasWon) 1 else 0
        val kept = if (count < ENOUGH) count else if (canRecruit) 0 else ENOUGH - 1

        return copy(wins = wins.with(seat, kept), recruiter = seat.takeIf { canRecruit && (hasFlag || count == ENOUGH) })
    }

    companion object {
        /** How many fights to win for a soldier to come back. */
        const val ENOUGH = 6
    }
}
