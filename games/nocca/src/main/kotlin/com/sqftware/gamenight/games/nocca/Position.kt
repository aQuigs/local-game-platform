package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.other

internal const val COLUMNS = 5
private const val ROWS = 8
private const val HIGHEST = 3

/** With the first seat at its near side. Its first row and its last are the goals. */
internal val board = SquareBoard(COLUMNS, ROWS)

/** The squares between the goals. */
internal val field = board.squares.filter { it.row in 1 until ROWS - 1 }

/** Where [seat] is to get to: the middle of its goal, which is as wide as the board. */
internal fun goal(seat: Seat) = Square(COLUMNS / 2, if (seat.index == 0) ROWS - 1 else 0)

/** The seat with a block on [square] at the start, if any. */
internal fun starting(square: Square): Seat? = when (square.row) {
    1 -> Seat(0)
    ROWS - 2 -> Seat(1)
    else -> null
}

internal data class Step(val from: Square, val to: Square)

/** Whose block each is of every tower, from the bottom, where there are any, and whose [turn] it is. */
data class Position(val towers: Map<Square, List<Seat>>, val turn: Seat) {
    /** Only the top of a tower can move. */
    internal val steps: List<Step> get() =
        towers.filterValues { it.last() == turn }.keys.flatMap { from -> from.around.mapNotNull(::reached).distinct().map { Step(from, it) } }

    /** Where a block comes to by going to [square], if it may. */
    private fun reached(square: Square): Square? =
        if (square.row == goal(turn).row) goal(turn) else square.takeIf { it in field && towers[it].orEmpty().size < HIGHEST }

    internal fun after(step: Step): Position {
        val left = towers.getValue(step.from).dropLast(1)
        val moved = towers + (step.from to left) + (step.to to towers[step.to].orEmpty() + turn)

        return Position(moved.filterValues { it.isNotEmpty() }, turn.other)
    }

    companion object {
        fun start(first: Seat) = Position(field.mapNotNull { square -> starting(square)?.let { square to listOf(it) } }.toMap(), first)
    }
}

private val Square.around get() = (-1..1).flatMap { across -> (-1..1).map { toward(across, it) } } - this
