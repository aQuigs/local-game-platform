package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.bare
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The last square, at which a game is won. */
internal const val GOAL = 100

/** How many squares there are to a row. */
private const val ACROSS = 10

/** How many of the board's cells a square and a pawn take up each way. */
private const val SQUARE = 11
internal const val PAWN = 16

/** How far each seat's pawn is from the middle of where it stands, in cells to the right and down. */
private val SPOTS = listOf(-3 to 1, 3 to 0, -1 to -3, 0 to 2)

/** A point on the board, in squares from its lower left corner. */
internal data class Point(val x: Double, val y: Double) {
    /** Where the pawn of [seat] stands there: each seat's in a spot of its own, so that no two that are together hide each other, nor are ever in the same place, where only one would be drawn. */
    fun place(seat: Seat): PilePlace.Cell {
        val (aside, down) = SPOTS[seat.index]

        return bare((5 + SQUARE * x + aside - PAWN / 2).roundToInt().coerceIn(0, PrintedBoard.CHUTES.columns - PAWN), (114 - SQUARE * y + down - 12).roundToInt().coerceAtLeast(0), PAWN, PAWN)
    }
}

/** The middle of a [square]. The rows run to the right and to the left by turns, from the bottom up. */
internal fun middle(square: Int): Point {
    val row = (square - 1) / ACROSS
    val along = (square - 1) % ACROSS

    return Point((if (row % 2 == 0) along else ACROSS - 1 - along) + 0.5, row + 0.5)
}

/** A ladder or a chute, which takes a pawn that stops at its one end [to] the other by way of some points [between], with what is [told] of it: what the child in the picture there does. */
internal class Ride(val to: Int, val told: String, val between: List<Point>)

private fun ladder(from: Int, to: Int, did: String): Pair<Int, Ride> {
    val (foot, top) = middle(from) to middle(to)
    val steps = hypot(top.x - foot.x, top.y - foot.y).roundToInt()

    return from to Ride(to, "$did and climbs to $to", (1 until steps).map { Point(foot.x + (top.x - foot.x) * it / steps, foot.y + (top.y - foot.y) * it / steps) })
}

/** The bends are those that `tools/chutes.html` draws it by. */
private fun chute(from: Int, to: Int, did: String, vararg bends: Pair<Double, Double>) = from to Ride(to, "$did and slides down to $to", bends.map { (x, y) -> Point(x, y) })

/** By the square that each starts from, as on the board of 2013. */
internal val RIDES: Map<Int, Ride> = mapOf(
    ladder(1, 38, "plants a seed"),
    ladder(4, 14, "reads a book"),
    ladder(9, 31, "sweeps the yard"),
    ladder(21, 42, "eats an apple"),
    ladder(28, 84, "practices soccer"),
    ladder(36, 44, "brings a present"),
    ladder(51, 67, "paints a picture"),
    ladder(71, 91, "does the homework"),
    ladder(80, 100, "waters the plants"),
    chute(16, 6, "sneaks a cookie", 4.6 to 0.95, 5.05 to 0.75),
    chute(48, 26, "leaves the umbrella out", 7.65 to 3.6, 7.0 to 2.85),
    chute(49, 11, "plays in the cold", 8.1 to 3.4, 8.75 to 2.5),
    chute(56, 53, "has ice cream for breakfast", 5.2 to 4.95, 6.2 to 5.1),
    chute(62, 19, "spills the paint", 2.6 to 5.5, 2.5 to 4.4, 1.65 to 3.6, 2.1 to 2.7, 1.9 to 2.1),
    chute(64, 60, "skates without a helmet", 2.6 to 6.1, 1.6 to 5.6),
    chute(87, 24, "empties the cookie jar", 6.6 to 7.5, 5.3 to 6.7, 4.1 to 5.9, 4.9 to 4.6, 5.35 to 3.6, 4.6 to 2.95),
    chute(93, 73, "eats the whole cake", 7.1 to 8.8, 7.85 to 8.3),
    chute(95, 75, "plays ball in the house", 5.15 to 8.8, 5.6 to 8.3),
    chute(98, 78, "shows off on a skateboard", 2.95 to 8.95, 2.2 to 8.5),
)
