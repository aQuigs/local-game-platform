package com.sqftware.gamenight.games.tsuro

import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import kotlinx.serialization.Serializable

internal const val SIZE = 6
internal val BOARD = SquareBoard(SIZE)

/** Paths end at two places on each side of a square, numbered clockwise from the left one at its top. */
internal const val ENDS = 8

/** The sides of a square, clockwise from its top. */
internal enum class Side(val across: Int, val up: Int) { TOP(0, 1), RIGHT(1, 0), BOTTOM(0, -1), LEFT(-1, 0) }

internal val Int.side get() = Side.entries[this / 2]

/** The paths of each tile in the order of their pictures, by the two ends of each: every way there is to join eight ends. */
private val PATHS = """
    06 57 12 34|03 16 47 25|04 16 37 25|04 12 37 56|02 14 57 36|06 12 47 35|17 06 25 34|01 67 24 35
    01 37 56 24|05 14 37 26|07 16 45 23|07 13 26 45|03 17 25 46|04 15 37 26|04 13 26 57|05 16 47 23
    06 17 24 35|05 27 16 34|05 12 37 46|06 37 15 24|67 04 15 23|57 06 13 24|27 04 13 56|01 23 45 67
    27 04 16 35|07 14 56 23|02 15 47 36|67 05 14 23|05 14 27 36|67 02 14 35|03 12 47 56|01 27 46 35
    04 16 57 23|06 47 15 23|07 12 56 34
""".trim().split('\n', '|').map { tile ->
    val joined = tile.trim().split(' ').map { it[0].digitToInt() to it[1].digitToInt() }.flatMap { (one, other) -> listOf(one to other, other to one) }.toMap()

    List(ENDS, joined::getValue)
}

/** A path tile by its [number], as it lies so many [quarters] clockwise from how it is pictured. */
@Serializable
data class Tile(val number: Int, val quarters: Int = 0) {
    internal val degrees get() = 90 * quarters

    /** Where the path that starts at [end] comes out. */
    fun across(end: Int): Int = (PATHS[number][(end - 2 * quarters).mod(ENDS)] + 2 * quarters).mod(ENDS)

    companion object {
        val COUNT = PATHS.size
    }
}

/** Where a stone is: at this [end] of the paths of a [square], which is what it goes on across. */
@Serializable
data class Spot(val square: Square, val end: Int) {
    /** The same place, as the square on its other side has it. */
    val beyond: Spot get() = end.side.let { side -> Spot(square.toward(side.across, side.up), (side.ordinal + 2) % 4 * 2 + 1 - end % 2) }

    val isOnBoard get() = square in BOARD
}

/** The marks along the edge that stones start on, clockwise from the top left. */
internal val MARKS: List<Spot> = Side.entries.flatMap { side ->
    BOARD.squares.filter { it.toward(side.across, side.up) !in BOARD }.flatMap { square -> listOf(0, 1).map { Spot(square, side.ordinal * 2 + it) } }
}

enum class Ending { OPEN, EDGE, MET }

/** The way a stone goes: each spot it comes to, from where it stood, as the next square has it. */
@Serializable
data class Walk(val spots: List<Spot>, val ending: Ending) {
    internal val crossed get() = spots.size - 1
}

/** How a stone at [from] goes across the tiles that are [laid][this], up to where the paths end, or to another of the stones [standing]. */
internal fun Map<Square, Tile>.walk(from: Spot, standing: Collection<Spot> = emptyList()): Walk {
    val spots = mutableListOf(from)

    while (true) {
        val here = spots.last()
        val tile = this[here.square] ?: return Walk(spots, if (here.isOnBoard) Ending.OPEN else Ending.EDGE)
        val out = Spot(here.square, tile.across(here.end))

        spots += out.beyond
        if (out in standing) return Walk(spots, Ending.MET)
    }
}
