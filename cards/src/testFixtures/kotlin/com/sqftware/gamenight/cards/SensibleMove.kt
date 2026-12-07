package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Snapshot
import kotlin.random.Random

/**
 * The move of those offered that a player with some sense makes: three times in four a play of the lowest rank it sees it
 * may, and otherwise any at all. A game of shedding cards may never end if every move is left to chance, nor if the
 * lowest rank is played every time.
 */
fun Snapshot<CardMove, TableView>.sensibleMove(random: Random): CardMove? {
    val seen = view.piles.associate { it.id to it.cards }
    // Only cards that share a rank its seat can see have one: several ranks, or a card lying face down, are left to chance
    val byRank = moves.filterIsInstance<CardMove.Play>().groupBy { play -> play.positions.map { seen[play.from]?.getOrNull(it)?.rank }.distinct().singleOrNull() }
    val lowest = byRank.keys.filterNotNull().minOrNull()

    return (if (lowest == null || random.nextInt(4) == 0) moves else byRank.getValue(lowest)).randomOrNull(random)
}
