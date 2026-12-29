package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.TokenSheet
import kotlin.math.roundToInt

/** The last square, at which a game is won. */
internal const val GOAL = 100

/** How many squares there are to a row. */
private const val ACROSS = 10

/** Where the squares begin on the board and how large each is, in its cells, measured on the picture of it. */
private const val LEFT = 1.8
private const val BOTTOM = 121.2
private const val WIDTH = 11.67
private const val HEIGHT = 11.68

/** A little larger than a square. Those that share one stand no lower in it than one alone, which stands as low as it can. */
internal val PAWNS = Pawns(PrintedBoard.CHUTES, TokenSheet.CHUTESPAWNS, size = 15, spots = listOf(-3 to 0, 3 to -1, -1 to -3, 1 to -2))

/** A point on the board, in squares from its lower left corner. */
internal data class Point(val x: Double, val y: Double) {
    /** Where a pawn's foot is that stands there: as far below it as one on the top row can be, for them all to stand alike in their squares. */
    val foot: Foot get() = LEFT + WIDTH * x to BOTTOM - HEIGHT * y + 5

    /** Where a pawn alone there is. */
    val place get() = PAWNS.place(foot)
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

/** By the square that each starts from, as on the board of 1979. */
internal val RIDES: Map<Int, Ride> = mapOf(
    ladder(1, 38, "plants flowers"),
    ladder(4, 14, "bakes a cake"),
    ladder(9, 31, "mows the lawn"),
    ladder(21, 42, "looks after a hurt puppy"),
    ladder(28, 84, "rescues a cat"),
    ladder(36, 44, "eats a healthy lunch"),
    ladder(51, 67, "sweeps the floor"),
    ladder(71, 91, "returns a lost purse"),
    ladder(80, 100, "enters the pet show"),
    chute(16, 6, "reads comics in class", 3.63 to 1.31, 3.99 to 0.84, 4.70 to 0.42),
    chute(47, 26, "skates on thin ice", 7.20 to 4.23, 6.34 to 3.77, 7.20 to 3.20, 6.70 to 2.56),
    chute(49, 11, "eats too many chocolates", 7.70 to 4.06, 7.70 to 3.70, 8.49 to 3.34, 8.27 to 2.41, 9.06 to 1.52),
    chute(56, 53, "splashes in the puddles", 5.27 to 5.77, 5.99 to 5.55, 6.63 to 5.30),
    chute(62, 19, "carries too many dishes", 1.99 to 6.05, 2.49 to 5.41, 2.35 to 4.70, 1.77 to 3.91, 1.77 to 3.34, 2.49 to 2.63, 2.63 to 2.06, 1.99 to 1.42),
    chute(64, 60, "rides a bike with no hands", 2.84 to 6.41, 2.06 to 5.91, 1.20 to 5.27),
    chute(87, 24, "takes from the cookie jar", 6.74 to 7.91, 6.49 to 7.27, 5.20 to 6.70, 3.84 to 6.05, 3.63 to 5.34, 4.70 to 4.63, 5.49 to 3.77, 4.99 to 2.91, 4.13 to 2.41),
    chute(93, 73, "draws on the wall", 8.06 to 9.34, 8.56 to 8.91, 8.06 to 8.26),
    chute(95, 75, "breaks a window", 4.77 to 9.55, 4.42 to 9.19, 4.77 to 8.69, 5.56 to 8.34),
    chute(98, 78, "pulls the cat's tail", 1.70 to 9.51, 1.35 to 9.12, 1.77 to 8.66, 2.63 to 8.19),
)
