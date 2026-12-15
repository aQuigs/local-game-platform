package com.sqftware.gamenight.games.popparade

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PilePlace.Cell
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where a peg is, as it counts from its own Start: that is 0, and after [LAST] it turns off the road into its Finish. */
internal const val HOME = -1
internal const val START = 0
internal const val LAST = 27
internal val FINISH = LAST + 1..LAST + 4

private const val AROUND = LAST + 1
private const val ALONG = AROUND / 4

/** A color, by the quarter of the board that is its own, clockwise from the one at the top. */
internal enum class Side {
    PURPLE,
    ORANGE,
    BLUE,
    WHITE,
    ;

    val title = Dye.valueOf(name).title
    val peg = Token(TokenSheet.POPPEGS.picture(ordinal), "$title peg")

    /** Which space of the road a [spot] on it is, counted from the first side's Start. */
    fun space(spot: Int): Int = (ordinal * ALONG + spot) % AROUND

    /** What the hole at [spot] is called, where a peg has one of its own at home, by its [index]. */
    fun label(spot: Int, index: Int): String = when (spot) {
        HOME -> "$title Home ${index + 1}"
        in FINISH -> "$title Finish ${spot - LAST}"
        else -> space(spot).let { if (it % ALONG == 0) "${entries[it / ALONG].title} Start" else "Space ${it + 1}" }
    }

    /** Where that is on the board. One that [isTaken] has room for a peg to stand up from it, and for its shadow. */
    fun place(spot: Int, index: Int, isTaken: Boolean): Cell {
        val (turns, hole) = when (spot) {
            HOME -> ordinal to HOMES[index]
            in FINISH -> ordinal to FINISHES[spot - FINISH.first]
            else -> space(spot).let { it / ALONG to SPACES[it % ALONG] }
        }
        val (x, y) = (0 until turns).fold(hole) { (x, y), _ -> -y to x }

        return if (isTaken) around(x + 1, y + 1, 22) else around(x, y, 14)
    }
}

// The bubble, and the holes of the first side, so many cells right of the middle of the board and down from it. `tools/popparade.html` has the same.
// All else about its look and sound is in files that the app and the page share, to be replaced under the same names: the board in popper.webp, a peg of
// each side in poppegs.webp, the die in popdie.webp, the bubble over it in popdome.webp, and its pop in pop_1.ogg
internal val BUBBLE = around(0, -2, 52)
private val HOMES = listOf(-117, -99, -81, -63).map { polar(66, it.toDouble()) }
private val SPACES = (1..ALONG).map { polar(88, it * 360.0 / AROUND - 135) }
private val FINISHES = listOf(74, 61, 48, 35).map { polar(it, -135.0) }

private fun polar(far: Int, degrees: Double) = (degrees * PI / 180).let { (far * cos(it)).roundToInt() to (far * sin(it)).roundToInt() }

/** So many cells across and down around a point of the board. */
private fun around(x: Int, y: Int, size: Int): Cell = ((PrintedBoard.POPPER.columns - size) / 2).let { middle -> bare(middle + x, middle + y, size, size) }
