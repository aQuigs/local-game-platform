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

    // One per pile, so far: two would need the table to ask which was meant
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

    /** The turn of a card that is all the seat can do, where it is. */
    val onlyTurn: CardMove.Flip? = turned.values.singleOrNull()?.takeIf { moves.all { it is CardMove.Flip } }

    /**
     * What touching a pile as a whole does: turns its top card, takes it, or plays the pick onto it. Only where there is
     * no doubt what was meant, so nothing is taken while cards are picked, and a pick that may go to several piles is
     * sent to none of them this way. A pile cards are picked out of answers each card instead.
     */
    val touches: Map<PileId, CardMove> = buildList<Pair<PileId, CardMove>> {
        addAll(turned.toList())
        if (pick == null) {
            taken.mapTo(this) { it.from to it }
        }
        ready.singleOrNull()?.let { add(it.to to it) }
    }.groupBy({ it.first }, { it.second }).filterValues { it.size == 1 }.mapValues { it.value.single() } - sources

    fun isPicked(pile: PileId, position: Int): Boolean = pick?.from == pile && position in pick.positions

    /** Whether some play holds the card at [position] in [pile], whatever is picked now. */
    fun canPlay(pile: PileId, position: Int): Boolean = playsOf(pile, position).isNotEmpty()

    /** Whether touching the card at [position] in [pile] does something. */
    fun canTouch(pile: PileId, position: Int): Boolean = touch(pile, position) != pick

    /**
     * What is picked once the card at [position] in [pile] has been touched. A picked card is put back. Any other joins
     * the pick if some play holds it together with everything picked already. One that no play holds with any of that
     * starts a new pick in its place: its player has thought again. One that could be played with some of it but not all,
     * as a card too many, does nothing, rather than cost its player the pick. So a pick is always part of a legal play.
     */
    fun touch(pile: PileId, position: Int): Pick? {
        val plays = playsOf(pile, position)

        return when {
            isPicked(pile, position) -> pick?.run { copy(positions = positions - position) }?.takeIf { it.positions.isNotEmpty() }
            plays.isEmpty() -> pick
            plays.any { play -> play.positions.any { isPicked(pile, it) } } -> joined(pile, position) ?: pick
            else -> Pick(pile, setOf(position), piles[pile].orEmpty())
        }
    }

    private fun playsOf(pile: PileId, position: Int) = plays.filter { it.from == pile && position in it.positions }

    /** The pick with one more card, or null if no play holds them all. A play takes its cards from one pile. */
    private fun joined(pile: PileId, position: Int): Pick? =
        pick?.takeIf { it.from == pile }?.run { copy(positions = positions + position) }?.takeIf { wider -> plays.any { wider in it } }
}

private operator fun CardMove.Play.contains(pick: Pick) = from == pick.from && positions.containsAll(pick.positions)
