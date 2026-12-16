package com.sqftware.gamenight.table

import kotlin.math.roundToInt

/** In the order of the seats, and of their pictures. */
private val DYES = listOf(Dye.RED, Dye.BLUE, Dye.YELLOW, Dye.GREEN, Dye.ORANGE, Dye.BLACK)

/**
 * A pawn for each of up to six seats on a [board] that is a picture, [size] of its cells large, with its pictures
 * on [sheet]. Any number can be in one place there, as each stands a little aside: by its [spots], so many cells to the right and down.
 */
class Pawns(private val board: PrintedBoard, sheet: TokenSheet, private val size: Int, private val spots: List<Pair<Int, Int>>) {
    private val tokens = DYES.mapIndexed { index, dye -> Token(sheet.picture(index), "${dye.title} pawn") }

    /** Where that of [seat] is when its foot would be at this point of the board, were it alone. */
    fun place(seat: Seat, across: Double, down: Double): PilePlace.Cell {
        val (aside, below) = spots[seat.index]
        // Each seat's is wider than the last's, with its pawn in the middle of it, since of two in the very same place only one would be drawn
        val columns = size + 2 * seat.index

        return bare((across + aside - columns / 2.0).roundToInt().coerceIn(0, board.columns - columns), (down + below - size).roundToInt().coerceAtLeast(0), columns, size)
    }

    /** Another pile in each place, for the pawn to be seen to go there. */
    fun pile(seat: Seat, place: PilePlace.Cell, label: String): PileView {
        val pawn = tokens[seat.index]

        return PileView(PileId("${pawn.name} at ${place.column}, ${place.row}"), label, PileLayout.STACK, listOf(pawn), place, kind = PieceKind.TOKEN)
    }

    /** Whose each is. */
    fun facts(seats: List<Seat>) = seats.map { Fact(tokens[it.index].name, seats = setOf(it)) }
}
