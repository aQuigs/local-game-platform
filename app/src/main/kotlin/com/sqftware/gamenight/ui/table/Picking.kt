package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView

/**
 * Cards a player has picked out of [from] to play together, by their positions from the bottom. [among] is the pile as
 * it lay when the first was picked: a position names a card only for as long as the pile holds the same cards.
 */
data class Pick(val from: PileId, val positions: Set<Int>, val among: List<Card?>)

/**
 * What one seat can do at a table, worked out from the moves the rules allow it and from nothing else: the table knows
 * no game, only which cards some move plays together. [picked] is what the seat's player had picked before [view] and
 * [moves] were what they are now.
 */
class Offer(view: TableView, moves: List<CardMove>, picked: Pick? = null) {
    private val piles = view.piles.associate { it.id to it.cards }
    private val plays = mutableListOf<CardMove.Play>()
    private val turned = mutableMapOf<PileId, CardMove.Flip>()
    private val taken = mutableListOf<CardMove.Take>()

    init {
        for (move in moves) {
            // Exhaustive, so a new kind of move does not compile until the table says how it is offered
            when (move) {
                is CardMove.Flip -> turned[move.from] = move
                is CardMove.Play -> plays += move
                is CardMove.Take -> taken += move
            }
        }
    }

    /** The piles touched to turn their top card. One per pile, so far: two would need the table to ask which was meant. */
    val flips: Map<PileId, CardMove.Flip> get() = turned

    /** The piles that may be taken whole. */
    val takes: List<CardMove.Take> get() = taken

    /** The piles the seat picks cards out of. */
    val sources: Set<PileId> = plays.mapTo(mutableSetOf()) { it.from }

    /** Whether the seat has cards to pick at all. */
    val picks: Boolean = plays.isNotEmpty()

    /**
     * What is picked now. A pick is dropped once its pile holds other cards than it was made among, or no play holds
     * all of it any longer. That includes the moment a table keeps back moves its seat has only just been offered: the
     * pick was made before its player saw what they now are. What other seats do while this one's moves stay as they
     * were leaves it alone, as when every seat picks at once.
     */
    val pick: Pick? = picked?.takeIf { piles[it.from] == it.among && plays.any { play -> it in play } }

    /** The plays the pick is the whole of: one for each pile its cards may go to. */
    val ready: List<CardMove.Play> = pick?.let { whole -> plays.filter { whole in it && it.positions.size == whole.positions.size } }.orEmpty()

    fun isPicked(pile: PileId, position: Int): Boolean = pick?.from == pile && position in pick.positions

    /**
     * Whether touching the card at [position] in [pile] does anything. A picked card is put back. Any other is picked,
     * if some play holds it together with everything picked already, so a pick is always part of a legal play.
     */
    fun canTouch(pile: PileId, position: Int): Boolean = isPicked(pile, position) || with(pile, position) != null

    /** What is picked once the card at [position] in [pile] has been touched. */
    fun touch(pile: PileId, position: Int): Pick? = when {
        isPicked(pile, position) -> pick?.run { copy(positions = positions - position) }?.takeIf { it.positions.isNotEmpty() }
        else -> with(pile, position) ?: pick
    }

    private fun with(pile: PileId, position: Int): Pick? {
        val wider = when {
            pick == null -> Pick(pile, setOf(position), piles[pile] ?: return null)
            pick.from == pile -> pick.copy(positions = pick.positions + position)

            // A play takes its cards from one pile
            else -> return null
        }

        return wider.takeIf { plays.any { play -> wider in play } }
    }
}

private operator fun CardMove.Play.contains(pick: Pick) = from == pick.from && positions.containsAll(pick.positions)
