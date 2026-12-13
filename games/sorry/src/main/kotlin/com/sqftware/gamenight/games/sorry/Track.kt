package com.sqftware.gamenight.games.sorry

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PilePlace.Cell
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.bare

/**
 * Where a pawn is, as it counts from the circle outside its own Start: that is 0, and [ENTRY] is where its safety zone turns off the track.
 * The space before the circle is [BEHIND], which only a backward move comes to, and from which it is all the way around again.
 */
internal const val START = -2
internal const val BEHIND = -1
internal const val ENTRY = 58
internal const val HOME = 64

internal val TRACK = BEHIND..ENTRY
internal val SAFETY = ENTRY + 1 until HOME

/** The spaces of the track, counted clockwise from the upper left corner, and those along each side. */
private const val AROUND = 60
private const val ALONG = 15

/** A color, by the side of the board that is its own, clockwise from the far one. */
internal enum class Side(picture: Int) {
    RED(86),
    BLUE(87),
    YELLOW(88),
    GREEN(89),
    ;

    val title = Dye.valueOf(name).title
    val pawn = Token(picture, "$title pawn")

    private val circle = ordinal * ALONG + 4

    /** Which space of the track a [spot] on it is. */
    fun square(spot: Int): Int = (circle + spot).mod(AROUND)

    fun spot(square: Int): Int = (square - circle - BEHIND).mod(AROUND) + BEHIND

    /** Where a pawn that goes [by] so many from [spot] comes to, around past its circle if it goes back that far. */
    fun after(spot: Int, by: Int): Int = (spot + by).let { if (it < BEHIND) it + AROUND else it }

    /** How far a pawn that lands on [spot] slides, which it does on every color but its own. */
    fun slide(spot: Int): Int {
        if (spot !in TRACK) return 0
        val square = square(spot)

        return if (square / ALONG == ordinal) 0 else SLIDES[square % ALONG] ?: 0
    }

    /** What the spaces that are its own are called, and where they are on the printed board. */
    fun label(spot: Int): String = when (spot) {
        START -> "$title Start"
        HOME -> "$title Home"
        in SAFETY -> "$title safety zone ${spot - ENTRY}"
        else -> "Space ${square(spot) + 1}"
    }

    fun place(spot: Int, isTaken: Boolean): Cell = when (spot) {
        START -> bare(15, 6, 10, 10).around(ordinal)
        HOME -> bare(7, 25, 10, 10).around(ordinal)
        in SAFETY -> space(2, spot - ENTRY, ordinal, isTaken)
        else -> square(spot).let { space(it % ALONG, 0, it / ALONG, isTaken) }
    }
}

/** How long the slides of each side are, by where along it they start. */
private val SLIDES = mapOf(1 to 3, 9 to 4)

/** How many cells of the printed board its picture is across, without the table under it, and a space, after the edge around them all. */
private const val ACROSS = 68
private const val SPACE = 4
private const val EDGE = 2

/** One that [isTaken] has room for a pawn to stand up from it, over what is behind. */
private fun space(column: Int, row: Int, turns: Int, isTaken: Boolean): Cell {
    val flat = bare(EDGE + column * SPACE, EDGE + row * SPACE, SPACE, SPACE).around(turns)

    return if (isTaken) bare(flat.column - 1, flat.row - 2, SPACE + 2, SPACE + 2) else flat
}

/** On the side so many clockwise from the far one, where this is on that. */
private fun Cell.around(turns: Int): Cell = (0 until turns).fold(this) { it, _ -> bare(ACROSS - it.row - it.rows, it.column, it.rows, it.columns) }
