package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats

/** The seats of a game that is played until one is left in it. [out] is first out first, and seats that went out together share an entry. */
data class Contenders(val players: Int, val out: List<Set<Seat>> = emptyList()) {
    val seats: List<Seat> get() = seats(players)

    val stillIn: Set<Seat> get() = seats.toSet() - out.flatten().toSet()

    /** Nobody is still in when the last seats went out together, which then share first place. */
    val outcome: Outcome? get() = if (stillIn.size > 1) null else Outcome(stillIn.map { setOf(it) } + out.reversed())

    fun without(dropped: Set<Seat>): Contenders = if (dropped.isEmpty()) this else copy(out = out + listOf(dropped))
}
