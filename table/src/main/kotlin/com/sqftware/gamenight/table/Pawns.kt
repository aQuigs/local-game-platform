package com.sqftware.gamenight.table

import kotlin.math.roundToInt

/** In the order of the seats, and of their pictures. */
private val COLORS = listOf("Red", "Blue", "Yellow", "Green", "Orange", "Black", "Purple", "White", "Brown", "Pink")

/** A point of a board, so many of its cells across and down it. */
typealias Foot = Pair<Double, Double>

/** This [place] on it, or as few cells nearer its middle as leave it in the very place of none that are [placed], since of two there only one would be drawn. */
fun PrintedBoard.clearOf(placed: List<PilePlace>, place: PilePlace.Cell): PilePlace.Cell =
    generateSequence(place) { it.copy(column = it.column + if (it.column < columns / 2) 1 else -1) }.first { it !in placed }

/**
 * A pawn for each of up to ten seats on a [board] that is a picture, [size] of its cells large, with its pictures
 * on [sheet]. Any number can be in one place there, as each stands a little aside: by its [spots], so many cells to the right and down.
 */
class Pawns(private val board: PrintedBoard, sheet: TokenSheet, private val size: Int, private val spots: List<Pair<Int, Int>>, called: String = "pawn") {
    private val tokens = COLORS.mapIndexed { index, color -> Token(sheet.picture(index), "$color $called") }

    /**
     * Where each seat's pawn is with its foot at its point of the board: right there where it is alone, and by its spot where others share it.
     */
    fun places(feet: List<Foot>): List<PilePlace.Cell> = feet.withIndex().fold(emptyList()) { placed, (index, foot) ->
        val (aside, below) = if (feet.count { it == foot } > 1) spots[index] else 0 to 0

        placed + board.clearOf(placed, place(foot.first + aside to foot.second + below))
    }

    /** Where one is with its foot at this point, alone. */
    fun place(foot: Foot): PilePlace.Cell = bare((foot.first - size / 2.0).roundToInt().coerceIn(0, board.columns - size), (foot.second - size).roundToInt().coerceIn(0, board.rows - size), size, size)

    /** A pile for each seat's pawn in its place by its foot, which is another in each place, for the pawn to be seen to go there, and to glide there [via] others. */
    fun piles(feet: List<Foot>, via: (Seat) -> List<PilePlace.Cell> = { emptyList() }, label: (Seat) -> String): List<PileView> = piles(tokens, feet, { via(Seat(it)) }) { label(Seat(it)) }

    /** Likewise for any [tokens] that stand as pawns do. */
    fun piles(tokens: List<Token>, feet: List<Foot>, via: (Int) -> List<PilePlace.Cell>, label: (Int) -> String): List<PileView> = places(feet).mapIndexed { index, place ->
        PileView(PileId("${tokens[index].name} at ${place.column}, ${place.row}"), label(index), PileLayout.STACK, listOf(tokens[index]), place, kind = PieceKind.TOKEN, via = via(index))
    }

    /** That of a [seat]. */
    fun pawn(seat: Seat): Token = tokens[seat.index]

    /** Whose each is. */
    fun facts(seats: List<Seat>) = seats.map { Fact(tokens[it.index].name, seats = setOf(it)) }
}
