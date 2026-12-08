package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.CardMove

/**
 * The moves of a seat's latest [offer], each by the offer it is new in. The one the seat has just [made] is new when it is
 * offered again, since a second tap must not make it twice. The rest of what was offered before stays as it was, so that a
 * slap is not held back by its own player's flip.
 */
data class Offered(val offer: Int = NONE, private val newIn: Map<CardMove, Int> = emptyMap(), private val made: CardMove? = null) {
    val moves: List<CardMove> get() = newIn.keys.toList()

    fun making(move: CardMove) = copy(made = move)

    fun then(next: Int, moves: List<CardMove>): Offered =
        if (next == offer) this else Offered(next, moves.associateWith { move -> newIn[move].takeUnless { made != null && move.covers(made) } ?: next })

    /** The moves that can be touched, once the offers up to [seen] have been on screen a moment. */
    fun live(seen: Int): List<CardMove> = newIn.filterValues { it <= seen }.keys.toList()

    companion object {
        const val NONE = -1
    }
}
