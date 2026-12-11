package com.sqftware.gamenight.games.bridge

import com.sqftware.gamenight.table.Suit

internal const val BOOK = 6
internal const val GAME = 100

private val Contract.perTrick get() = if (trump == Suit.CLUBS || trump == Suit.DIAMONDS) 20 else 30

/** What the tricks bid are worth, which counts toward a game. */
internal val Contract.trickScore: Int get() = (perTrick * level + if (trump == null) 10 else 0) * times

/** What else its side scores for making it by taking so many [over]. */
internal fun Contract.bonus(over: Int, isVulnerable: Boolean): Int {
    val forOver = over * if (times == 1) perTrick else 50 * times * if (isVulnerable) 2 else 1
    val forSlam = listOf(0, 500, 1000)[maxOf(level - 5, 0)] * (if (isVulnerable) 3 else 2) / 2
    val forInsult = if (times == 1) 0 else 25 * times

    return forOver + forSlam + forInsult
}

/** What the other side scores if it goes [down] by so many. */
internal fun Contract.penalty(down: Int, isVulnerable: Boolean): Int {
    if (times == 1) {
        return down * if (isVulnerable) 100 else 50
    }

    val first = if (isVulnerable) listOf(200) else listOf(100, 200, 200)

    return (0 until down).sumOf { first.getOrElse(it) { 300 } } * times / 2
}
