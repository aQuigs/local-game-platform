package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.fewest

private val values = listOf(500, 100, 25, 5, 1)

/** What each chip of a stack worth [amount] is worth, from the bottom: as few chips as that takes, none worth more than [most]. */
fun chips(amount: Int, most: Int = values.first()): List<Int> = fewest(amount, values.filter { it <= most })
