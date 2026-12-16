package com.sqftware.gamenight.table

internal val chipWorths = listOf(100_000, 25_000, 5_000, 1_000, 500, 100, 25, 5, 1)

/** What each chip of a stack worth [amount] is worth, from the bottom: as few chips as that takes, none worth more than [most]. */
fun chips(amount: Int, most: Int = chipWorths.first()): List<Int> = fewest(amount, chipWorths.filter { it <= most })

private const val RED = 5

/** A stack worth [amount] in reds of 5 and some whites of 1 for small bets, where chips are few, so that whoever has more has a taller stack. */
fun inReds(amount: Int): List<Int> {
    val reds = (amount / RED - 1).coerceAtLeast(0)

    return List(reds) { RED } + List(amount - reds * RED) { 1 }
}
