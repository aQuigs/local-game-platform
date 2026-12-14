package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.other
import kotlin.random.Random

/** How high each of a seat's blocks is, from left to right, by how many of them are tall. */
internal val heights = listOf(listOf(1, 1, 1, 1, 1), listOf(1, 1, 2, 1, 1), listOf(1, 2, 1, 2, 1), listOf(2, 1, 2, 1, 2))

/** The places of a seat's blocks, in the order they get a limit of their own, for two of them to lie evenly. */
private val limited = listOf(1, 3, 0, 4, 2)

/** The first seat's blocks from left to right, so many of them [tall], and so many that may go one [higher] or one [lower] than the [highest] that the rest may. */
internal fun blocks(tall: Int, higher: Int, lower: Int, highest: Int): List<Cube> {
    // Tall ones come last: there are always enough others for the low limits, under which a tall one might never move
    val order = limited.sortedBy { heights[tall][it] }
    val limits = order.take(lower).associateWith { highest - 1 } + order.drop(lower).take(higher).associateWith { highest + 1 }

    return heights[tall].mapIndexed { index, levels -> Cube(Seat(0), levels, limits[index]) }
}

/** The seat in whose two nearest rows [square] is, if any, which is where its blocks may start. */
internal fun home(square: Square): Seat? = when (square.row) {
    1, 2 -> Seat(0)
    ROWS - 3, ROWS - 2 -> Seat(1)
    else -> null
}

/** From 1 to [highest] of nobody's blocks on each of so many squares of the near half, but for its first row. */
internal fun walls(squares: Int, highest: Int, random: Random): Map<Square, List<Cube>> =
    field.filter { it.row in 2 until ROWS / 2 }.shuffled(random).take(squares).associateWith { List(random.nextInt(1, highest + 1)) { Cube(seat = null) } }

/** With the far half set up for its seat to see what the near one sees. */
internal fun Map<Square, List<Cube>>.mirrored(): Map<Square, List<Cube>> =
    this + map { (square, tower) -> Square(COLUMNS - 1 - square.column, ROWS - 1 - square.row) to tower.map { it.copy(seat = it.seat?.other) } }
