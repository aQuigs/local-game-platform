package com.sqftware.gamenight.games.parcheesi

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Point
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.outlines
import kotlin.math.roundToInt

/** Where a pawn is, as it counts from its own ENTER space: that is 0, the [LAST] of the track is where its red path turns off, and it is in [START] before it enters. */
internal const val START = -1
internal const val LAST = 63
internal const val HOME = 71

private const val AROUND = 68
private const val QUARTER = 17

/** The blue spaces, from an ENTER space, which is one. */
private val SAFE = setOf(0, 7, 12)

internal fun isSafe(spot: Int) = spot in 0..LAST && spot % QUARTER in SAFE

/** A color, by the side of the board that is its own, clockwise from the near one. */
internal enum class Side {
    GREEN,
    YELLOW,
    BLUE,
    RED,
    ;

    val title = Dye.valueOf(name).title
    val pawn = Token(TokenSheet.PARCHEESIPAWNS.picture(ordinal), "$title pawn")

    /** By their names in the outlines of the board. The track goes counterclockwise. */
    private val spaces = (START..HOME).associateWith { spot ->
        PileId(
            when (spot) {
                in 0..LAST -> "space${(spot - ordinal * QUARTER).mod(AROUND) + 1}"
                START -> "${name.lowercase()}start"
                HOME -> "${name.lowercase()}home"
                else -> "${name.lowercase()}path${spot - LAST}"
            },
        )
    }

    fun space(spot: Int): PileId = spaces.getValue(spot)

    fun label(spot: Int): String = when (spot) {
        in 0..LAST -> if (isSafe(spot)) "Safety space" else "Space"
        START -> "$title START"
        HOME -> "$title HOME"
        else -> "$title path ${spot - LAST}"
    }
}

/** Where a space is on the board turned so many quarters, and as wide and as tall as a pawn with its shadow at least. */
internal fun PileId.place(turned: Int): PilePlace.Cell {
    val corners = PrintedBoard.PARCHEESI.outlines.getValue(name).turned(turned).corners
    val (left, right) = corners.minOf { it.x } to corners.maxOf { it.x }
    val (top, bottom) = corners.minOf { it.y } to corners.maxOf { it.y }

    return PrintedBoard.PARCHEESI.cellAt(Point((left + right) / 2, (top + bottom) / 2), cells(right - left), cells(bottom - top)).copy(shade = Shade.OUTLINED)
}

private fun cells(thousandths: Int) = (thousandths * PrintedBoard.PARCHEESI.columns / 1000f).roundToInt().coerceAtLeast(PAWN)

/** How many cells wide the picture of a pawn is. */
private const val PAWN = 12
