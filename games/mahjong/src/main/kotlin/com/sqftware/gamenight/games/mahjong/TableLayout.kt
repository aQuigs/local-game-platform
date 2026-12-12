package com.sqftware.gamenight.games.mahjong

import com.sqftware.gamenight.table.MahjongSuit
import com.sqftware.gamenight.table.MahjongTile
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade

/** The most sets a seat has on the table, and the most tiles of one. */
internal const val SETS = 4
internal const val SET = 4

/** The middle of the table has room for at least so many discards, for them to stay the size they are. */
internal const val ROOM = 40

internal val WINDS = listOf("East", "South", "West", "North")

internal val middlePile = PileId("middle")
internal val thrownPile = PileId("thrown")
internal val dicePile = PileId("dice")

internal fun wallPile(number: Int) = PileId("wall$number")

internal fun setsPile(seat: Seat) = PileId("sets${seat.index}")

internal fun flowersPile(seat: Seat) = PileId("flowers${seat.index}")

/** Tiles as `"c1 b9 o5 w1 d3 f8"`: characters, bamboo, circles, winds, dragons and flowers. */
internal fun tiles(text: String): List<MahjongTile> = text.split(" ").filter { it.isNotEmpty() }.map { MahjongTile(MahjongSuit.entries["cbowdf".indexOf(it.first())], it.drop(1).toInt()) }

/**
 * The table as [viewer] sees it, with the seat that is next to the left. A tile is two columns wide and two rows long. Along its edges are the walls, of so many stacks to a [side], with two columns to each of the near and far
 * ones and a row to each of the others. Inside them is what each seat has laid.
 */
internal class TableLayout(private val side: Int, private val viewer: Seat) {
    private val length = side * 2

    /** How far to the left around the table from the viewer. */
    private val Seat.around get() = (index - viewer.index).mod(4)

    private fun cell(column: Int, row: Int, columns: Int, rows: Int) = PilePlace.Cell(column, row, Shade.BARE, columns, rows)

    /** The place of a stack in a wall, which goes from left to right for the seat it is nearest to. */
    fun wall(owner: Seat, stack: Int) = when (owner.around) {
        0 -> cell(TILE + stack * TILE, side + TILE + 1, TILE, TILE)
        1 -> cell(0, TILE + stack, TILE, 1)
        2 -> cell(length - stack * TILE, 0, TILE, TILE)
        else -> cell(length + TILE, side + 1 - stack, TILE, 1)
    }

    private val Seat.isAtSide get() = around % 2 == 1
    private val Seat.column get() = if (around == 1) TILE else right
    private val Seat.row get() = if (around == 0) near else TILE

    fun sets(owner: Seat) = if (owner.isAtSide) cell(owner.column, TILE * 3, SET * TILE, SETS * TILE) else cell(TILE, owner.row, SETS * SET * TILE, TILE)

    fun flowers(owner: Seat) = if (owner.isAtSide) cell(owner.column, TILE * (3 + SETS), SET * TILE, TILE) else cell(TILE + SETS * SET * TILE, owner.row - if (owner == viewer) TILE else 0, TILE * 2, TILE * 2)

    /** The [sets] of [owner] in the order they lie in. Along a side that is clear of other seats' sets, they start from the middle. */
    fun <T> inPlace(owner: Seat, sets: List<List<T>>) = (if (owner.isAtSide) listOf(0, 1, 2, 3) else listOf(2, 0, 1, 3)).map { sets.getOrNull(it).orEmpty() }

    /** The places with no tile where they lie so, each of them clear of the middle of the table. */
    fun gaps(owner: Seat, sets: List<List<*>>) = (0 until sets.size * SET).filterTo(mutableSetOf()) { place -> (if (owner.around == 3) SET - 1 - place % SET else place % SET) >= sets[place / SET].size }

    /** The place of one of the sets of a hand that won, two to a row in the middle of the table. */
    fun won(index: Int, count: Int): PilePlace.Cell {
        val wide = (right - between) / minOf(count, 2)
        val tall = minOf((near - top) / ((count + 1) / 2), WON)

        return cell(between + index % 2 * wide, top + index / 2 * tall, wide - 1, tall)
    }

    private val right = length + TILE - SET * TILE
    private val between = TILE + SET * TILE

    /** Clear of what the seat across the table has laid, and of the nearest wall, which stands in front of it. */
    private val top = TILE * 2 + 1
    private val near = side

    val middle = cell(between, top, right - between, near - top - THROWN)
    val thrown = cell((length + TILE * 2 - THROWN - 1) / 2, near - THROWN, THROWN + 1, THROWN)

    private companion object {
        const val TILE = 2
        const val THROWN = 5
        const val WON = 4
    }
}
