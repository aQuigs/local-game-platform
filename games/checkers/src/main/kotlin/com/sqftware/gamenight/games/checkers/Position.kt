package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard

private const val SIZE = 8

/** With the first seat at its near side. */
internal val board = SquareBoard(SIZE)

/** One hop of a checker, [over] another if it jumps. */
internal data class Step(val from: Square, val to: Square, val over: Square? = null)

private const val ROWS_OF_MEN = 3

/** Whose man starts on a square, if anyone's. */
internal val Square.starter: Seat? get() = when {
    !isDark -> null
    row < ROWS_OF_MEN -> Seat(0)
    row >= SIZE - ROWS_OF_MEN -> Seat(1)
    else -> null
}

/** Which way the men of [seat] go. */
internal fun forward(seat: Seat): Int = if (seat.index == 0) 1 else -1

/** The row in which the men of [seat] become kings. */
internal fun kingRow(seat: Seat): Int = if (seat.index == 0) SIZE - 1 else 0

/** Where each checker is. */
internal typealias Position = Map<Square, Checker>

/** Which ways the checker on [from] may go: only [forward], unless it is a king. */
internal fun Position.waysFrom(from: Square, forward: Int): List<Pair<Int, Int>> =
    (if (getValue(from).crowned) listOf(forward, -forward) else listOf(forward)).flatMap { up -> listOf(-1, 1).map { across -> across to up } }

/** Every hop of the checker on [from]. */
internal fun Position.stepsFrom(from: Square, forward: Int): List<Step> {
    val checker = getValue(from)

    return waysFrom(from, forward).mapNotNull { (across, up) ->
        val next = from.toward(across, up)
        val beyond = from.toward(across, up, by = 2)
        val inTheWay = get(next)

        when {
            inTheWay == null -> Step(from, next).takeIf { next in board }
            inTheWay.color == checker.color -> null
            else -> Step(from, beyond, next).takeIf { beyond in board && beyond !in this }
        }
    }
}
