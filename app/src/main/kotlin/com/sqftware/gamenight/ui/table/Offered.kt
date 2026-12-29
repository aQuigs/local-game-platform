package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Move

/**
 * The moves of a seat's latest [offer], each by the offer it is new in. The one the seat has just [made] is new when it is
 * offered again, since a second tap must not make it twice, but for what it wrote: that is no longer typed, and its next word may
 * follow at once. The rest of what was offered before stays as it was, so that a
 * slap is not held back by its own player's flip, but for words: the buttons beside one that has gone may now be where it
 * was, with a tap meant for it on its way. What seats race to do by a word is new whenever something else prompts it, as what it answers is, and so is a
 * piece that lay under another, once seats come to race for it. A [quick] one, which seats race to make, is held back only from a tap
 * already on its way, and not for as long as anyone takes to see it.
 * What there is to [arrange][Move.Arrange] changes with every play, and is new only where there was nothing before.
 * A card to turn onto a pile that seats race to take, as in Egyptian Rat Screw, is never held back, since a second tap on it is meant.
 */
data class Offered(
    val offer: Int = NONE,
    /** As they came, since one that is listed twice is there to be [shown][com.sqftware.gamenight.table.Offer.shows] as legal beside what may only be tried. */
    val moves: List<Move> = emptyList(),
    private val newIn: Map<Move, Int> = emptyMap(),
    private val quick: Set<Move> = emptySet(),
    private val raced: Map<Move, Int> = emptyMap(),
    private val made: Move? = null,
) {
    fun making(move: Move) = copy(made = move)

    /** With the [moves] of the offer numbered [next], of which seats race to make those [raced], each since it was prompted. */
    fun then(next: Int, moves: List<Move>, raced: Map<Move, Int> = emptyMap()): Offered {
        if (next == offer) return this

        val areMoved = newIn.keys.any { it is Move.Say && it !in moves }
        // As a play's own button goes, too, but for a race
        fun Move.isHeld() = made != null && made !is Move.Write && covers(made) || this is Move.Say && (areMoved || made is Move.Play && this in newIn && this !in raced)
        val before = this.raced
        fun Move.isNew() = this !in newIn || this in raced && if (isWorded) before.getOrElse(this) { raced[this] } != raced[this] else this !in before
        val arranged = newIn.entries.firstOrNull { it.key is Move.Arrange }?.value
        fun Move.isTurnedInRace() = this is Move.Flip && raced.keys.any { it is Move.Take && it.from == to }
        fun Move.since() = when {
            this is Move.Arrange -> arranged
            isTurnedInRace() -> NONE
            else -> newIn[this].takeUnless { isHeld() || isNew() }
        }
        val quick = raced.keys.filterTo(mutableSetOf()) { !it.isHeld() && (it.isNew() || it in quick) }

        return Offered(next, moves, moves.associateWith { it.since() ?: next }, quick, raced)
    }

    /** The moves that can be touched, once the offers up to [seen] have been on screen a moment, and those up to [glimpsed] long enough for a quick one. */
    fun live(seen: Int, glimpsed: () -> Int = { seen }): List<Move> = newIn.filter { (move, offer) -> offer <= if (move in quick) glimpsed() else seen }.keys.toList()

    companion object {
        const val NONE = -1
    }
}
