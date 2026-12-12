package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit

/** The fewest cards that make a meld, and the fewest of those that are no jokers. */
private const val MELD = 3
private const val REAL = 2

/** Which cards are a meld: a set, of one rank, or a run, in a row of one suit. An ace is low in a run, and high as well where [acesHigh]. Jokers are wild. */
class Melds(acesHigh: Boolean = false) {
    /** The ways to count how high a card stands in a run, from 0. */
    private val heights: List<(Rank) -> Int> = listOfNotNull(Rank::ordinal.takeIf { acesHigh }, { it.aceLow - 1 })

    /** Whether cards that lie in this order, from low to high, are a set or a run. */
    fun isMeld(laid: List<Card>): Boolean {
        val real = laid.filterNot { it.isJoker }
        val isSet = laid.size <= Suit.entries.size && real.distinctBy { it.rank }.size == 1 && real.distinctBy { it.suit }.size == real.size

        return laid.size >= MELD && real.size >= REAL && (isSet || real.distinctBy { it.suit }.size == 1 && heights.any { isSequence(laid, it) })
    }

    private fun isSequence(laid: List<Card>, height: (Rank) -> Int): Boolean {
        val starts = laid.withIndex().filterNot { it.value.isJoker }.map { (at, card) -> height(card.rank) - at }.distinct()

        // A joker at either end stands for a card too, so there has to be one
        return starts.size == 1 && starts.single() in 0..Rank.inSuit.size - laid.size
    }

    /** [positions] of [held] in the order they lie in as a meld, or null if they are none. */
    private fun inOrder(held: List<Card>, positions: List<Int>): List<Int>? {
        val (jokers, real) = positions.partition { held[it].isJoker }
        val ways = sequenceOf(real + jokers) + heights.asSequence().mapNotNull { height -> inSequence(real.associateBy { height(held[it].rank) }, jokers) }

        // Two cards of one rank stand at one height, where a run would leave one of them out
        return ways.firstOrNull { laid -> laid.size == positions.size && isMeld(laid.map(held::get)) }
    }

    /** Cards by their heights, with [jokers] in the gaps between them and then as far up as a run goes, or null if there are too few. */
    private fun inSequence(real: Map<Int, Int>, jokers: List<Int>): List<Int>? {
        val size = real.size + jokers.size
        val low = minOf(real.keys.min(), Rank.inSuit.size - size)
        val spare = jokers.iterator()

        return (low until low + size).map { real[it] ?: if (spare.hasNext()) spare.next() else return null }
    }

    /** Whether the cards at [positions] of [held] are a meld, in whatever order. */
    fun makes(held: List<Card>, positions: List<Int>): Boolean = positions.count { !held[it].isJoker } >= REAL && inOrder(held, positions) != null

    /** Whether [card] can be added to [meld], at either end. */
    fun goesOn(meld: List<Card>, card: Card): Boolean = isMeld(meld + card) || isMeld(listOf(card) + meld)

    /** [table] with the cards at [positions] of [from] laid in [place] as a meld. */
    fun laid(table: Table, from: PileId, positions: List<Int>, place: PileId): Table = table.move(from, checkNotNull(inOrder(table[from], positions)), place)

    /** [table] with the card at [position] of [from] added to [meld]. */
    fun added(table: Table, from: PileId, position: Int, meld: PileId): Table =
        if (isMeld(table[meld] + table[from][position])) table.move(from, listOf(position), meld) else table.moveUnder(from, listOf(position), meld)

    /** The positions of every meld in [held], with no more jokers than each needs, since any more can be added to it afterwards, or else [withSpare] ones too. */
    fun among(held: List<Card>, withSpare: Boolean = false): List<List<Int>> {
        val (jokers, real) = held.indices.partition { held[it].isJoker }

        // No others could be a meld
        val alike = real.groupBy { held[it].suit }.values + real.groupBy { held[it].rank }.values

        fun jokersFor(cards: List<Int>) = (0..jokers.size).firstOrNull { inOrder(held, cards + jokers.take(it)) != null }
        fun List<List<Int>>.melding() = mapNotNull { cards -> jokersFor(cards)?.let { cards to it } }.toMap()

        // Any longer meld is a shorter one with a card added
        val longer = generateSequence(alike.flatMap { it.choose(MELD) }.melding()) { shorter ->
            shorter.keys.flatMap { cards -> (real - cards.toSet()).map { (cards + it).sorted() } }.distinct().melding()
        }
        val found = sequenceOf(alike.flatMap { it.choose(REAL) }.melding()) + longer.takeWhile { it.isNotEmpty() }

        return found.flatMap { it.entries }.flatMap { (cards, needed) ->
            val counts = if (withSpare) (needed..jokers.size).filter { inOrder(held, cards + jokers.take(it)) != null } else listOf(needed)

            counts.flatMap(jokers::choose).map { (cards + it).sorted() }
        }.toList()
    }
}
