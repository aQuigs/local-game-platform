package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.CardMove

/**
 * The moves of a seat's latest [offer], each by the offer it is new in. The one the seat has just [made] is new when it is
 * offered again, since a second tap must not make it twice. The rest of what was offered before stays as it was, so that a
 * slap is not held back by its own player's flip. A [quick] one, which seats race to make, is held back only from a tap
 * already on its way, and not for as long as anyone takes to see it.
 */
data class Offered(
    val offer: Int = NONE,
    private val newIn: Map<CardMove, Int> = emptyMap(),
    private val quick: Set<CardMove> = emptySet(),
    private val made: CardMove? = null,
) {
    val moves: List<CardMove> get() = newIn.keys.toList()

    fun making(move: CardMove) = copy(made = move)

    fun then(next: Int, moves: List<CardMove>, raced: Set<CardMove> = emptySet()): Offered {
        if (next == offer) return this

        fun CardMove.isMadeAgain() = made != null && covers(made)
        val quick = raced.filterTo(mutableSetOf()) { !it.isMadeAgain() && (it !in newIn || it in quick) }

        return Offered(next, moves.associateWith { move -> newIn[move].takeUnless { move.isMadeAgain() } ?: next }, quick)
    }

    /** The moves that can be touched, once the offers up to [seen] have been on screen a moment, and those up to [glimpsed] long enough for a quick one. */
    fun live(seen: Int, glimpsed: () -> Int = { seen }): List<CardMove> = newIn.filter { (move, offer) -> offer <= if (move in quick) glimpsed() else seen }.keys.toList()

    companion object {
        const val NONE = -1
    }
}
