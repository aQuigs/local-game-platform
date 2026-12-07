package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView

/** Cards picked out of [from]. [among] is all it then held, since a position names a card only while the pile stays the same. */
data class Pick(val from: PileId, val positions: Set<Int>, val among: List<Card?>)

/** What one seat can do, worked out from its legal [moves] alone. [picked] may have been picked before they were what they are. */
class Offer(view: TableView, moves: List<CardMove>, picked: Pick? = null) {
    private val piles = view.piles.associate { it.id to it.cards }
    private val plays = mutableListOf<CardMove.Play>()

    // One per pile, so far: two would need the table to ask which was meant
    private val turned = mutableMapOf<PileId, CardMove.Flip>()
    private val taken = mutableListOf<CardMove.Take>()
    private val said = mutableListOf<CardMove.Say>()

    init {
        for (move in moves) {
            // Exhaustive, so a new kind of move does not compile until the table says how it is offered
            when (move) {
                is CardMove.Flip -> turned[move.from] = move
                is CardMove.Play -> plays += move
                is CardMove.Take -> taken += move
                is CardMove.Say -> said += move
            }
        }
    }

    val takes: List<CardMove.Take> get() = taken
    val says: List<CardMove.Say> get() = said

    val sources: Set<PileId> = plays.mapTo(mutableSetOf()) { it.from }

    val picks: Boolean = plays.isNotEmpty()

    /** A pick is dropped with the moves it was made for, and so also while a table keeps back moves it has only just shown. */
    val pick: Pick? = picked?.takeIf { piles[it.from] == it.among && plays.any { play -> it in play } }

    /** The plays the pick is the whole of. */
    val ready: List<CardMove.Play> = pick?.let { whole -> plays.filter { whole in it && it.positions.size == whole.positions.size } }.orEmpty()

    val onlyTurn: CardMove.Flip? = turned.values.singleOrNull()?.takeIf { moves.all { it is CardMove.Flip } }

    /** What touching a whole pile does, only where there is no doubt what was meant: nothing is taken while cards are picked. */
    val touches: Map<PileId, CardMove> = buildList<Pair<PileId, CardMove>> {
        addAll(turned.toList())
        if (pick == null) {
            taken.mapTo(this) { it.from to it }
        }
        ready.singleOrNull()?.let { add(it.to to it) }
    }.groupBy({ it.first }, { it.second }).filterValues { it.size == 1 }.mapValues { it.value.single() } - sources

    fun isPicked(pile: PileId, position: Int): Boolean = pick?.from == pile && position in pick.positions

    /** Whatever is picked now. */
    fun canPlay(pile: PileId, position: Int): Boolean = playsOf(pile, position).isNotEmpty()

    fun canTouch(pile: PileId, position: Int): Boolean = touch(pile, position) != pick

    /**
     * What is picked once a card has been touched. One that no play holds with any of the pick starts a new one: its
     * player has thought again. One that goes with some of it but not all, as a card too many, must not cost them the pick.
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

    private fun joined(pile: PileId, position: Int): Pick? =
        pick?.takeIf { it.from == pile }?.run { copy(positions = positions + position) }?.takeIf { wider -> plays.any { wider in it } }
}

private operator fun CardMove.Play.contains(pick: Pick) = from == pick.from && positions.containsAll(pick.positions)
