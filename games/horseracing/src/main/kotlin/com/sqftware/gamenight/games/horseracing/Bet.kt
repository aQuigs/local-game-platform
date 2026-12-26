package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import kotlinx.serialization.Serializable

/** What a bet is on: so many [picks] that come in first, just as they were picked where it [isInOrder], or else in any order among so many [places]. */
enum class Kind(val label: String, val picks: Int, val places: Int = picks, val isInOrder: Boolean = false) {
    WIN("Win", picks = 1),
    PLACE("Place", picks = 1, places = 2),
    SHOW("Show", picks = 1, places = 3),
    QUINELLA("Quinella", picks = 2),
    TRIO("Trio", picks = 3),
    EXACTA("Exacta", picks = 2, isInOrder = true),
    TRIFECTA("Trifecta", picks = 3, isInOrder = true),
    SUPERFECTA("Superfecta", picks = 4, isInOrder = true),
    ;

    /** Whether it is on one horse, whose row of the board has a place for it. */
    val isStraight: Boolean get() = picks == 1

    companion object {
        val straight = entries.filter { it.isStraight }

        /** Those on the horses that a player picks in turn. */
        val exotic = entries - straight.toSet()
    }
}

@Serializable
data class Bet(val kind: Kind, val horses: List<Int>) {
    /** Whether it wins as the horses came in, in this [order]. */
    fun wins(order: List<Int>): Boolean = order.take(kind.places).let { if (kind.isInOrder) it == horses else it.containsAll(horses) }
}

internal val straightBets: List<Bet> = List(LANES) { horse -> Kind.straight.map { Bet(it, listOf(horse)) } }.flatten()
