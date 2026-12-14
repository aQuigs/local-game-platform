package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.other

internal const val COLUMNS = 5
internal const val ROWS = 8

/** With the first seat at its near side. Its first row and its last are the goals. */
internal val board = SquareBoard(COLUMNS, ROWS)

/** The squares between the goals. */
internal val field = board.squares.filter { it.row in 1 until ROWS - 1 }

/** Where [seat] is to get to: the middle of its goal, which is as wide as the board. */
internal fun goal(seat: Seat) = Square(COLUMNS / 2, if (seat.index == 0) ROWS - 1 else 0)

/** A block of [seat]'s, or of nobody's, that is so many [levels] high, and may make a tower no higher than its [limit], if it has one of its own. */
data class Cube(val seat: Seat?, val levels: Int = 1, val limit: Int? = null)

internal data class Step(val from: Square, val to: Square)

/** The blocks of every tower, from the bottom, where there are any, whose [turn] it is, and how high a tower most blocks may make. */
data class Position(val towers: Map<Square, List<Cube>>, val turn: Seat, val highest: Int) {
    /** Only the top of a tower can move. */
    internal val steps: List<Step> get() =
        towers.filterValues { it.last().seat == turn }.flatMap { (from, tower) -> from.around.mapNotNull { reached(it, tower.last()) }.distinct().map { Step(from, it) } }

    /** Where [cube] comes to by going to [square], if it may. */
    private fun reached(square: Square, cube: Cube): Square? =
        if (square.row == goal(turn).row) goal(turn) else square.takeIf { it in field && towers[it].orEmpty().sumOf(Cube::levels) + cube.levels <= (cube.limit ?: highest) }

    internal fun after(step: Step): Position {
        val tower = towers.getValue(step.from)

        return copy(towers = (towers + (step.from to tower.dropLast(1))).filterValues { it.isNotEmpty() }).with(tower.last(), step.to)
    }

    /** With [cube] put down on [square], and the other seat to go. */
    internal fun with(cube: Cube, square: Square) = copy(towers = towers + (square to towers[square].orEmpty() + cube), turn = turn.other)
}

private val Square.around get() = (-1..1).flatMap { across -> (-1..1).map { toward(across, it) } } - this
