package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Sound

private val numbers = listOf("Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve")

private val Throw.title get() = numbers[total - 2] + if (isPair) ", the hard way" else ""

/** What the stickman calls for it, with [point] as it was before. */
internal fun Throw.called(point: Int?): Notice = when {
    total == point -> Notice("$title! Front line winner", sound = Sound.CHEER)
    total == SEVEN -> if (point == null) Notice("Seven! Front line winner", sound = Sound.CHEER) else Notice("Seven out, line away", sound = Sound.BUST)
    total == 11 -> if (point == null) Notice("Yo, eleven! Front line winner", sound = Sound.CHEER) else Notice("Yo, eleven. Good field")
    total !in POINTS -> Notice(nickname + if (point == null) "! Craps, line away" else ", good field")
    point == null -> Notice("$title. The point is $total")
    total == 5 -> Notice("Five, no field five")
    total == 9 -> Notice("Nine, center field")
    else -> Notice(if (isPair) title else "$title came easy")
}

private val Throw.nickname get() = when (total) {
    2 -> "Snake eyes"
    3 -> "Ace-deuce"
    else -> "Boxcars"
}
