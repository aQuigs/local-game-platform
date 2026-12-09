package com.sqftware.gamenight.cards

private val values = listOf(500, 100, 25, 5, 1)

/** What each chip of a stack worth [amount] is worth, from the bottom: as few chips as that takes. */
fun chips(amount: Int): List<Int> = values.firstOrNull { it <= amount }?.let { listOf(it) + chips(amount - it) }.orEmpty()
