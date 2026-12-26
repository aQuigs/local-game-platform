package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Point
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.outlines
import kotlinx.serialization.Serializable

private const val SIDE = 3

/** How wide a marble is, in cells of the board, and how much of it is above the middle of the hollow it sits in. */
private const val MARBLE = 24
private const val ABOVE = 18

/** One of nine on each of three shelves: the [shelf] from the top, the [row] from the back and the [column] from the left. */
@Serializable
data class Space(val shelf: Int, val row: Int, val column: Int) {
    /** As the outlines of its board call it. */
    val pile: PileId get() = PileId("${shelf + 1}${row + 1}${column + 1}")

    val title: String get() = "${listOf("Top", "Middle", "Bottom")[shelf]} shelf, ${listOf("back", "middle", "front")[row]} ${listOf("left", "center", "right")[column]}"

    /** Where a marble in it is seen. */
    val cell: PilePlace.Cell get() {
        val corners = PrintedBoard.SHELVES.outlines.getValue(pile.name).corners
        val middle = Point(corners.map { it.x }.average().toInt(), corners.map { it.y }.average().toInt())

        return PrintedBoard.SHELVES.cellAt(middle, MARBLE, MARBLE, up = ABOVE).copy(shade = Shade.OUTLINED)
    }

    internal fun line(way: Space): Set<Space> = (0 until SIDE).map { Space(shelf + way.shelf * it, row + way.row * it, column + way.column * it) }.toSet()
}

private fun cube(along: IntRange) = along.flatMap { shelf -> along.flatMap { row -> along.map { Space(shelf, row, it) } } }

internal val spaces: List<Space> = cube(0 until SIDE)

internal val center = Space(1, 1, 1)

/** Every three in a line, whichever way it goes. */
internal val lines: Set<Set<Space>> = spaces.flatMap { from -> (cube(-1..1) - Space(0, 0, 0)).map(from::line) }.filter { spaces.containsAll(it) }.toSet()
