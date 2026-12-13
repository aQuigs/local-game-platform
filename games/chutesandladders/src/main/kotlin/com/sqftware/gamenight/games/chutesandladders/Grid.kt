package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TokenSheet
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The last square, at which a game is won. */
internal const val GOAL = 100

/** How many squares there are to a row. */
private const val ACROSS = 10

/** Where the squares begin on the board and how large each is, in its cells, measured on the picture of it. */
private const val LEFT = 6.2
private const val BOTTOM = 154.4
private const val WIDTH = 10.8
private const val HEIGHT = 14.74

/** A little larger than a square. */
internal val PAWNS = Pawns(PrintedBoard.CHUTES, TokenSheet.CHUTESPAWNS, size = 16, spots = listOf(-3 to 1, 3 to 0, -1 to -3, 0 to 2))

/** A point on the board, in squares from its lower left corner. */
internal data class Point(val x: Double, val y: Double) {
    fun place(seat: Seat) = PAWNS.place(seat, across = LEFT + WIDTH * x, down = BOTTOM - HEIGHT * y + 4)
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

/** The bends are traced from the picture of the board. */
private fun chute(from: Int, to: Int, did: String, vararg bends: Pair<Double, Double>) = from to Ride(to, "$did and slides down to $to", bends.map { (x, y) -> Point(x, y) })

/** By the square that each starts from, as on the board of 2013. */
internal val RIDES: Map<Int, Ride> = mapOf(
    ladder(1, 38, "plants flowers"),
    ladder(4, 14, "bakes a cake"),
    ladder(9, 31, "mows the lawn"),
    ladder(21, 42, "looks after a hurt puppy"),
    ladder(28, 84, "rescues a cat"),
    ladder(36, 44, "eats a healthy lunch"),
    ladder(51, 67, "sweeps the floor"),
    ladder(71, 91, "takes out the trash"),
    ladder(80, 100, "enters the pet show"),
    chute(16, 6, "reads comics in class", 4.6 to 1.1, 5.05 to 0.8),
    chute(48, 26, "skates on thin ice", 7.05 to 3.9, 6.75 to 3.2),
    chute(49, 11, "eats too many cookies", 8.15 to 3.8, 8.4 to 3.1, 9.05 to 2.5),
    chute(56, 53, "splashes in the puddles", 5.6 to 5.7, 6.3 to 5.25),
    chute(62, 19, "carries too many dishes", 2.8 to 6.2, 3.2 to 5.4, 2.65 to 4.7, 1.75 to 3.9, 1.95 to 3.25, 2.95 to 2.5, 2.6 to 1.7),
    chute(64, 60, "rides a bike with no hands", 2.7 to 6.4, 2.0 to 5.75, 1.1 to 5.4),
    chute(87, 24, "takes from the cookie jar", 6.7 to 7.7, 6.0 to 7.1, 4.5 to 6.6, 3.9 to 5.7, 4.5 to 4.85, 5.6 to 4.0, 5.6 to 3.1, 4.5 to 2.45),
    chute(93, 73, "draws on the wall", 8.1 to 9.4, 7.75 to 8.6, 8.3 to 7.85),
    chute(95, 75, "breaks a window", 5.35 to 8.8, 4.95 to 8.1),
    chute(98, 78, "pulls the cat's tail", 1.85 to 9.1, 2.4 to 8.35, 2.05 to 7.7),
)
