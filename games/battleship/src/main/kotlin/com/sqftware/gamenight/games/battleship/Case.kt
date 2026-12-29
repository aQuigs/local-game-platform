package com.sqftware.gamenight.games.battleship

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import kotlin.math.roundToInt

/**
 * Where everything lies on the two pictures of the set, which count in tenths of a square: [PrintedBoard.BATTLESHIP], the open case
 * seen from over its tray, and [PrintedBoard.OCEAN_GRID], the tray from nearly straight above. Each place is measured in hundredths,
 * since a row of holes is 98 deep in the lid, 55 in the tray at a slant and 95 from above.
 */
internal object Case {
    /** The box from one corner to the other, in hundredths, as near as tenths come to it. */
    private fun box(left: Int, top: Int, right: Int, bottom: Int, shade: Shade = Shade.BARE): PilePlace.Cell {
        val (x, y, toX, toY) = listOf(left, top, right, bottom).map { (it / 10f).roundToInt() }

        return PilePlace.Cell(x, y, shade, toX - x, toY - y)
    }

    /** The holes of the lid from [first] to [last]. */
    private fun lid(first: Square, last: Square, shade: Shade = Shade.BARE) = box(198 + 100 * first.column, 106 + 98 * first.row, 298 + 100 * last.column, 204 + 98 * last.row, shade)

    /** The squares of the tray from above from [first] to [last]. */
    private fun above(first: Square, last: Square, shade: Shade = Shade.BARE) = box(92 + 100 * first.column, 103 + 95 * first.row, 192 + 100 * last.column, 198 + 95 * last.row, shade)

    fun hole(square: Square) = lid(square, square, Shade.GRID)

    /** A square of the tray from above. */
    fun square(square: Square) = above(square, square, Shade.GRID)

    /** A ship on the tray from above. */
    fun placed(ship: Ship, lying: Lying) = lying.squares(ship).let { above(it.first(), it.last()) }

    /** The other player's ship, over the holes of the lid where it lay, once the game is over. */
    fun found(ship: Ship, lying: Lying) = lying.squares(ship).let { lid(it.first(), it.last()) }

    /** A ship on the tray, seen at a slant, whose picture goes past its squares at the sides and up to where the pegs in it stand. */
    fun afloat(ship: Ship, lying: Lying): PilePlace.Cell {
        val left = 193 + 100 * lying.first.column
        val top = 1102 + 55 * lying.first.row

        return if (lying.isDown) box(left, top, left + 110, top + 55 * ship.size + 96) else box(left, top, left + 100 * ship.size + 10, top + 140)
    }

    /** A peg in a square of the tray, seen at a slant: one that [isOnDeck] stands on a ship, and higher. */
    fun peg(square: Square, isOnDeck: Boolean): PilePlace.Cell {
        val left = 208 + 100 * square.column
        val top = (if (isOnDeck) 1106 else 1112) + 55 * square.row

        return box(left, top, left + 80, top + 110)
    }

    /** A white peg to fire with, on the heap of them in their bin by the tray. */
    val bin = box(1261, 1505, 1341, 1615)

    /** The line of the chart that is for [ship]. */
    fun chart(ship: Ship) = listOf(194, 303, 408, 514, 614)[ship.ordinal].let { box(1236, it, 1378, it + 62) }

    /** A ship yet to be put down, under the tray from above, where it stays while the others are: the two largest in a row, then the rest. */
    fun waiting(ship: Ship): PilePlace.Cell {
        val row = Ship.entries.filter { (it.ordinal < 2) == (ship.ordinal < 2) }
        val left = 20 + row.takeWhile { it != ship }.sumOf { 100 * it.size + 50 }
        val top = if (ship.ordinal < 2) 1122 else 1252

        return box(left, top, left + 100 * ship.size, top + 95)
    }

    /** [ship] lying across or [isDown], from above or else at a slant. */
    fun model(ship: Ship, isDown: Boolean, isAbove: Boolean) = Token(TokenSheet.FLEET.picture((if (isAbove) 0 else 10) + 2 * ship.ordinal + if (isDown) 1 else 0), ship.word)

    /** Pegs standing in the lid, seen from above, and in the tray, seen at a slant. */
    val redAbove = Token(TokenSheet.FLEET.picture(20), "red peg")
    val whiteAbove = Token(TokenSheet.FLEET.picture(21), "white peg")
    val whiteAslant = Token(TokenSheet.FLEET.picture(22), "white peg")
    val redAslant = Token(TokenSheet.FLEET.picture(23), "red peg")

    val cross = Token(TokenSheet.FLEET.picture(24), "sunk")
}
