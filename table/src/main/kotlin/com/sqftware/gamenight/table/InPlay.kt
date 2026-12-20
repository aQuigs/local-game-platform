package com.sqftware.gamenight.table

import kotlin.random.Random

// No tool or test deals a real game from it or the few after it, which would show a guest the host's own hand
private const val FIRST_DEAL = 0x5EED_0F_E8A3L

/** What How to play shows of a game, for a newcomer to see what playing it looks like: the table in the [middle][MidGame] of one, or a [Recording] of one to watch. */
sealed interface InPlay {
    /** What its game was dealt from. */
    val seed: Long
}

/**
 * The table so many moves [after] the deal, made by players with some sense: far enough for a glance to tell what the game is about. Where they
 * do nothing typical of it in the first [deal], another may show it better.
 */
class MidGame(val after: Int, deal: Int = 0) : InPlay {
    override val seed: Long = FIRST_DEAL + deal
}

/** This game for so many [seats] as far as [shown] says, or as far as it gets before its end, as it may by other [rules]. */
fun <S> Game<S>.played(shown: MidGame, seats: Int, rules: Rules): Match<S> {
    val random = Random(shown.seed)
    // With moves shown, or most of them would only be tried
    val dealt = settledDeal(seats, rules.with(showMoves, true), shown.seed)

    return generateSequence(dealt) { it.next(random)?.settled(MOST_ONWARD)?.timeGoesBy() }.takeWhile { it.outcome == null }.take(shown.after + 1).last()
}

/** With a tick between one move and the next, where time only goes by, as balls roll on. */
private fun <S> Match<S>.timeGoesBy(): Match<S> = if (timer == null || isDeadline) this else timeUp()
