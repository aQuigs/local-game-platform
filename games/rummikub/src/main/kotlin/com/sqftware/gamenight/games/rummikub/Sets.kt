package com.sqftware.gamenight.games.rummikub

import com.sqftware.gamenight.table.NumberTile

private val HIGHEST = NumberTile.numbers.last

/** [tiles] in the order they lie in as a set, each joker where the tile would be that it stands for, and what they are then worth. */
internal class Laid(val tiles: List<NumberTile>, val worth: Int)

private val List<NumberTile>.real get() = filterNot { it.isJoker }

/** Whether they are of one color, and no two of one number. */
private val List<NumberTile>.areOfOneColor get() = distinctBy { it.color }.size == 1 && distinctBy { it.number }.size == size

/** Whether they are of one number, and no two of one color. */
private val List<NumberTile>.areOfOneNumber get() = distinctBy { it.number }.size == 1 && distinctBy { it.color }.size == size

/** Null if these are no set. Where a joker could stand for either of two tiles, it is the higher one. */
internal fun List<NumberTile>.asSet(): Laid? = listOfNotNull(asRun(), asGroup()).maxByOrNull { it.worth }

private fun List<NumberTile>.asGroup(): Laid? =
    if (size in 3..4 && real.areOfOneNumber) Laid(inOrder(), size * checkNotNull(real.first().number)) else null

private fun List<NumberTile>.asRun(): Laid? {
    if (size !in 3..HIGHEST || !real.areOfOneColor) return null

    val byNumber = real.associateBy { checkNotNull(it.number) }
    val low = minOf(byNumber.keys.min(), HIGHEST + 1 - size)
    val numbers = low until low + size
    val jokers = filter { it.isJoker }.iterator()

    return if (byNumber.keys.all { it in numbers }) Laid(numbers.map { byNumber[it] ?: jokers.next() }, numbers.sum()) else null
}

/** As they lie until they are a set, or where they are a group. */
internal fun List<NumberTile>.inOrder(): List<NumberTile> = sortedWith(compareBy({ it.isJoker }, { it.number }, { it.color }))

/** Whether these could be part of one set. */
internal fun List<NumberTile>.couldBeSet(): Boolean = real.let { it.isEmpty() || it.areOfOneNumber || it.areOfOneColor }

/** These but for one of each of [others]. */
internal fun List<NumberTile>.without(others: List<NumberTile>): List<NumberTile> = others.toMutableList().let { left -> filterNot(left::remove) }
