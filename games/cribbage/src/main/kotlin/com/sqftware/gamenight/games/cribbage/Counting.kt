package com.sqftware.gamenight.games.cribbage

import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank

/** So many [points] [of] one kind. */
internal data class Points(val of: String, val points: Int)

/** What a card adds to a count. */
internal val Card.worth: Int get() = rank.aceLow.coerceAtMost(10)

/** What the last of the cards [played] to one count scores. */
internal fun pegged(played: List<Card>): List<Points> = buildList {
    val count = played.sumOf { it.worth }
    val alike = played.takeLastWhile { it.rank == played.last().rank }.size
    val run = (played.size downTo 3).firstOrNull { played.takeLast(it).isRun }

    if (count == 15) add(Points("fifteen", 2))
    if (count == 31) add(Points("31", 2))
    if (alike > 1) add(Points(listOf("a pair", "three of a kind", "four of a kind")[alike - 2], alike * (alike - 1)))
    if (run != null) add(Points("a run", run))
}

private val List<Card>.isRun get() = map { it.rank.aceLow }.sorted().zipWithNext().all { (low, high) -> high == low + 1 }

/** What a hand or a crib of four scores with the [starter]. */
internal fun counted(hand: List<Card>, starter: Card, isCrib: Boolean): List<Points> {
    val all = hand + starter
    val fifteens = all.fifteens.size
    val pairs = all.pairs.size
    val runs = all.runs
    val flush = when {
        all.isFlush -> 5
        hand.isFlush && !isCrib -> 4
        else -> 0
    }
    val nobs = hand.count { it == Card(Rank.JACK, starter.suit) }

    return listOf(
        Points(if (fifteens == 1) "fifteen" else "fifteens", fifteens * 2),
        Points(if (pairs == 1) "pair" else "pairs", pairs * 2),
        Points(if (runs.size == 1) "run" else "runs", runs.sumOf { it.size }),
        Points("flush", flush),
        Points("nobs", nobs),
    ).filter { it.points > 0 }
}

internal val List<Card>.fifteens: List<List<Card>> get() = (2..size).flatMap { choose(it) }.filter { cards -> cards.sumOf { it.worth } == 15 }

internal val List<Card>.pairs: List<List<Card>> get() = choose(2).filter { (one, other) -> one.rank == other.rank }

/** The longest only, as a shorter run in it is no run of its own. */
internal val List<Card>.runs: List<List<Card>> get() = (size downTo 3).map { size -> choose(size).filter { it.isRun } }.firstOrNull { it.isNotEmpty() }.orEmpty()

private val List<Card>.isFlush get() = distinctBy { it.suit }.size == 1
