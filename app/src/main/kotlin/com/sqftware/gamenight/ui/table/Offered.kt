package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Move

/**
 * The moves of a seat's latest [offer], each by the offer it is new in. The one the seat has just [made] is new when it is
 * offered again, since a second tap must not make it twice. The rest of what was offered before stays as it was, so that a
 * slap is not held back by its own player's flip, but for words: the buttons beside one that has gone may now be where it
 * was, with a tap meant for it on its way. So may a piece that lay under another, once seats come to race for it. A [quick]
 * one, which seats race to make, is held back only from a tap already on its way, and not for as long as anyone takes to see it.
 * A play is as it was [before] a moment in which its seat had nothing to do, unless that came of what the seat made.
 */
data class Offered(
    val offer: Int = NONE,
    private val newIn: Map<Move, Int> = emptyMap(),
    private val quick: Set<Move> = emptySet(),
    private val raced: Set<Move> = emptySet(),
    private val made: Move? = null,
    private val before: Map<Move, Int> = emptyMap(),
) {
    val moves: List<Move> get() = newIn.keys.toList()

    fun making(move: Move) = copy(made = move)

    fun then(next: Int, moves: List<Move>, raced: Set<Move> = emptySet(), isWaitedOn: Boolean = false): Offered {
        if (next == offer) return this

        val newIn = before + newIn
        if (moves.isEmpty() && isWaitedOn) return Offered(next, before = if (made == null) newIn.filterKeys { it is Move.Play } else emptyMap())

        val areMoved = newIn.keys.any { it is Move.Say && it !in moves }
        // As a play's own button goes, too, but for a race
        fun Move.isHeld() = made != null && covers(made) || this is Move.Say && (areMoved || made is Move.Play && this in newIn && this !in raced)
        fun Move.isNew() = this !in newIn || this !is Move.Say && this in raced && this !in this@Offered.raced
        val quick = raced.filterTo(mutableSetOf()) { !it.isHeld() && (it.isNew() || it in quick) }

        return Offered(next, moves.associateWith { move -> newIn[move].takeUnless { move.isHeld() || move.isNew() } ?: next }, quick, raced)
    }

    /** The moves that can be touched, once the offers up to [seen] have been on screen a moment, and those up to [glimpsed] long enough for a quick one. */
    fun live(seen: Int, glimpsed: () -> Int = { seen }): List<Move> = newIn.filter { (move, offer) -> offer <= if (move in quick) glimpsed() else seen }.keys.toList()

    companion object {
        const val NONE = -1
    }
}
