package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Snapshot
import kotlin.random.Random

/**
 * The move of those offered that a player with some sense makes: three times in four a play of the lowest rank it sees it
 * may, sooner one that breaks up no set, and otherwise any at all. A game of shedding cards may never end if every move is
 * left to chance, nor if the lowest rank is played every time, and one of collecting them goes on and on if sets are broken up.
 * Of numbers to bid, it says a low one: bids left to chance come to more than there is to take. On dice it bids low too, or
 * says something else, as to call the last bid. Before any of that, it mostly lays what it can, as many cards at once as it
 * can, in the rows in the middle of the table. Where its cards are said to be of a rank, they mostly are, if it has any. It
 * swaps cards about half as often as it could, so as to be done with it. It mostly rolls dice again while it can, and keeps
 * any but all of them.
 */
fun Snapshot<CardMove, TableView>.sensibleMove(random: Random): CardMove? {
    val bids = moves.mapNotNull { (it as? CardMove.Say)?.word?.toIntOrNull() }.sorted().take(3)
    if (bids.isNotEmpty()) {
        return CardMove.Say("${bids.random(random)}")
    }

    val (onDice, others) = moves.partition { it is CardMove.Say && it.bid != null }
    if (onDice.isNotEmpty()) {
        return (onDice.take(3) + others).random(random)
    }

    val roll = moves.firstNotNullOfOrNull { it as? CardMove.Roll }
    if (roll != null && (moves.size == 1 || random.nextInt(4) > 0)) {
        return roll.copy(kept = roll.kept.shuffled(random).drop(1).filter { random.nextBoolean() }.sorted())
    }

    val settled = moves.filterNot { it is CardMove.Swap }
    if (settled.isNotEmpty() && settled.size < moves.size && random.nextBoolean()) {
        return settled.random(random)
    }

    val plays = moves.filterIsInstance<CardMove.Play>()
    val rows = view.piles.filter { it.layout == PileLayout.ROW && it.id.seat == null }.map { it.id }
    val laid = plays.filter { it.to in rows }
    if (laid.isNotEmpty() && random.nextInt(4) > 0) {
        return laid.groupBy { it.positions.size }.maxBy { it.key }.value.random(random)
    }

    val seen = view.piles.associate { it.id to it.cards }
    // Only cards that share a rank its seat can see have one: several ranks, or a card lying face down, are left to chance
    val byRank = plays.groupBy { play -> play.positions.map { (seen[play.from]?.getOrNull(it) as? Card)?.rank }.distinct().singleOrNull() }
    val lowest = byRank.keys.filterNotNull().minWithOrNull(compareBy({ byRank.getValue(it).leftBehind }, { it }))

    val move = (if (lowest == null || random.nextInt(4) == 0) moves else byRank.getValue(lowest)).randomOrNull(random)

    return if (move is CardMove.Play && move.most != null) move.choosing(seen.getValue(move.from), random) else move
}

private fun CardMove.Play.choosing(cards: List<Piece?>, random: Random): CardMove.Play {
    val most = checkNotNull(most)
    val asSaid = positions.filter { position -> (cards[position] as? Card)?.rank?.let { word.orEmpty().endsWith(it.plural) } == true }
    val chosen = if (asSaid.isEmpty() || random.nextInt(4) == 0) positions.shuffled(random).take(random.nextInt(1, most + 1)) else asSaid.take(most)

    return copy(positions = chosen.sorted())
}

/** How many cards of the one rank these are plays of stay where they are after the largest: none, where all may be played together. */
private val List<CardMove.Play>.leftBehind get() = flatMap { it.positions }.distinct().size - maxOf { it.positions.size }
