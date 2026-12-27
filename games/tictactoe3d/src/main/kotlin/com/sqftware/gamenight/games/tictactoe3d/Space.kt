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

/** One of nine on each shelf: the [shelf] from the top, where those of one set come after those of the set to its left, the [row] from the back and the [column] from the left. */
@Serializable
data class Space(val shelf: Int, val row: Int, val column: Int) {
    /** As the outlines of its board call it. */
    val pile: PileId get() = PileId("${shelf + 1}${row + 1}${column + 1}")

    /** Where it is in each dimension: which set it is in, which shelf of that, and where on the shelf. */
    private val at: List<Int> get() = listOf(shelf / SIDE, shelf % SIDE, row, column)

    /** The line from here to that [end], if they are the ends of one: in each dimension they are as far along, or at either side with its middle between them. */
    internal fun lineTo(end: Space): Set<Space>? {
        if (end == this || at.zip(end.at).any { (from, to) -> (to - from) % 2 != 0 }) return null

        return setOf(this, Space((shelf + end.shelf) / 2, (row + end.row) / 2, (column + end.column) / 2), end)
    }
}

/** What a game is played on: three clear shelves over one another, in so many [sets] side by side. A [marble] is so many cells of its [print] wide. */
internal enum class Shelves(val print: PrintedBoard, private val sets: Int, private val marble: Int) {
    ONE_SET(PrintedBoard.SHELVES, sets = 1, marble = 24),
    THREE_SETS(PrintedBoard.SHELF_SETS, sets = 3, marble = 20),
    ;

    val all: List<Space> = (0 until sets * SIDE).flatMap { shelf -> (0 until SIDE).flatMap { row -> (0 until SIDE).map { Space(shelf, row, it) } } }

    val center: Space = all[all.size / 2]

    /** Where marbles go. The center of three sets is in so many lines that whoever had it would nearly always win, however late, so a stud fills it. */
    val spaces: List<Space> = if (sets == 1) all else all - center

    /** Every three in a line, whichever way it goes. */
    val lines: Set<Set<Space>> by lazy { spaces.flatMap { from -> spaces.mapNotNull(from::lineTo) }.filter(spaces::containsAll).toSet() }

    fun title(space: Space): String {
        val shelf = "${listOf("Top", "Middle", "Bottom")[space.shelf % SIDE]} shelf"
        val place = "${listOf("back", "middle", "front")[space.row]} ${listOf("left", "center", "right")[space.column]}"

        return if (sets == 1) "$shelf, $place" else "${listOf("Left", "Middle", "Right")[space.shelf / SIDE]} set, ${shelf.lowercase()}, $place"
    }

    /** Where a marble in a [space] is seen. */
    fun cell(space: Space): PilePlace.Cell {
        val corners = print.outlines.getValue(space.pile.name).corners
        val middle = Point(corners.map { it.x }.average().toInt(), corners.map { it.y }.average().toInt())

        // Most of it stands out of its hollow
        return print.cellAt(middle, marble, marble, up = marble * 3 / 4).copy(shade = Shade.OUTLINED)
    }
}
