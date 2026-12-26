package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** The seats of a game that is played until one is left in it. [out] is first out first, and seats that went out together share an entry. */
@Serializable
data class Contenders(val players: Int, val out: List<Set<Seat>> = emptyList()) {
    @Transient
    val seats: List<Seat> = seats(players)

    @Transient
    val stillIn: Set<Seat> = seats.toSet() - out.flatten().toSet()

    /** Nobody is still in when the last seats went out together, which then share first place. */
    val outcome: Outcome? get() = if (stillIn.size > 1) null else placed { 0 }

    fun without(dropped: Set<Seat>): Contenders = if (dropped.isEmpty()) this else copy(out = out + listOf(dropped))

    /** With all the others out as [winner] is the last who wants to play on, the lowest [score] first. */
    fun wonBy(winner: Seat, score: (Seat) -> Int): Contenders = copy(out = out + (stillIn - winner).groupBy(score).toSortedMap().values.map { it.toSet() })

    /** Those still in as [placedByHighest] has them, ahead of everyone who is out. */
    fun placed(vararg tiebreakers: Tiebreaker, score: (Seat) -> Int): Outcome =
        alone(stillIn).placed(compareByDescending(score), tiebreakers) + alone(seats - stillIn).placed(compareByDescending { seat -> out.indexOfFirst { seat in it } })
}

private operator fun Outcome.plus(behind: Outcome) = Outcome(places + behind.places, tiebreaks + behind.tiebreaks.mapKeys { it.key + places.size }, tied + behind.tied.map { it + places.size })
