package com.sqftware.gamenight.cards

private val values = listOf(500, 100, 25, 5, 1)

/** What each chip of a stack worth [amount] is worth, from the bottom: as few chips as that takes, none worth more than [most]. */
fun chips(amount: Int, most: Int = values.first()): List<Int> = values.firstOrNull { it <= minOf(amount, most) }?.let { listOf(it) + chips(amount - it, most) }.orEmpty()
