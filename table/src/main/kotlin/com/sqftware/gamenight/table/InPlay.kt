package com.sqftware.gamenight.table

import kotlin.random.Random

// No tool or test deals a real game from it or the few after it, which would show a guest the host's own hand
private const val FIRST_DEAL = 0x5EED_0F_E8A3L

/** What a game shows of itself, for a newcomer to see what playing it looks like: the table in the [middle][MidGame] of one, or a [Recording] of one to watch. */
sealed interface InPlay {
    /** What its game was dealt from. */
    val seed: Long
}

/**
 * The table so many moves [after] the deal, by its rules, made by players with some sense: far enough for a glance to tell what the game is about.
 * Where they do nothing typical of it in the first [deal], another may show it better, and so may a table for so many [seats], whatever others it has.
 */
class MidGame(deal: Int = 0, val seats: Int? = null, val after: (Rules) -> Int) : InPlay {
    constructor(after: Int, deal: Int = 0, seats: Int? = null) : this(deal, seats, { after })

    override val seed: Long = FIRST_DEAL + deal
}

/** This game for so many [seats] as far as [shown] says, or as far as it gets before its end, as it may by other [rules]. */
fun <S> Game<S>.played(shown: MidGame, seats: Int, rules: Rules, random: Random = Random(shown.seed)): Match<S> {
    // With moves shown, or most of them would only be tried
    val dealt = settledDeal(seats, rules.with(showMoves, true), shown.seed)

    return generateSequence(dealt) { it.next(random)?.settled(MOST_ONWARD)?.timeGoesBy() }.takeWhile { it.outcome == null }.take(shown.after(rules) + 1).last()
}

/** With a tick between one move and the next, where time only goes by, as balls roll on. */
private fun <S> Match<S>.timeGoesBy(): Match<S> = if (timer == null || isDeadline) this else timeUp()

/** How this goes on until its end, a move at a time as when it is [played]: what each comes to, then what follows by itself. */
fun <S> Match<S>.goesOn(random: Random): Sequence<List<Came<S>>> =
    generateSequence(goneOn(random)) { it.last().match.goneOn(random) }.takeWhile { it.last().match.outcome == null }

private fun <S> Match<S>.goneOn(random: Random): List<Came<S>>? {
    // Nobody stops what goes on without them, as reels that spin
    val first = (if (isTicking && toAct.isEmpty()) ticked() else come(random)) ?: return null
    val settled = generateSequence(first) { it.match.settling() }.take(MOST_ONWARD).toList()

    return settled + listOfNotNull(settled.last().match.run { if (isDeadline) null else ticked() })
}
