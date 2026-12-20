package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.bare
import kotlin.math.roundToInt

internal const val CARD_WIDE = 20
internal const val CARD_TALL = 28

/** Where all that is not on the map lies on the bare table around it. */
internal interface Places {
    /** The bank's stacks of resources, and then its development cards. */
    val bank: List<PilePlace.Cell>

    /** The Longest Road and the Largest Army while nobody has them. */
    val specials: List<PilePlace.Cell>
    val dice: PilePlace.Cell

    /** What marks whose turn it is, and the pieces, of the viewing seat, with the development cards it holds and those it has played. */
    val stone: PilePlace.Cell
    val pieces: PilePlace.Cell
    val held: PilePlace.Cell
    val played: PilePlace.Cell

    /** What only some scenarios have the viewing seat win, and what they have it keep for later. */
    val won: PilePlace.Cell
    val kept: PilePlace.Cell

    /** What the mover asks for, and what the viewing seat sets out. */
    val asked: PilePlace.Cell
    val given: PilePlace.Cell

    /** What only Cities & Knights has: the viewing seat's next improvement in each area and the progress cards of that, and each space of the barbarians' way. */
    val markers: List<PilePlace.Cell> get() = emptyList()
    val decks: List<PilePlace.Cell> get() = emptyList()
    val voyage: List<PilePlace.Cell> get() = emptyList()

    /** What only the Fishermen have: the tokens of the viewing seat, those face down and over those spent, what they are good for, the boot of the viewing seat, and the robber while it waits. */
    val fish: PilePlace.Cell get() = won
    val pool: List<PilePlace.Cell> get() = emptyList()
    val favors: List<PilePlace.Cell> get() = emptyList()
    val boot: PilePlace.Cell get() = kept
    val robber: PilePlace.Cell get() = kept
}

private fun card(column: Int, row: Int) = bare(column, row, CARD_WIDE, CARD_TALL)

private fun PrintedBoard.corners(margin: Int) = listOf(margin, columns - CARD_WIDE - margin).map { card(it, margin) }

/** Where the cards of [count] wonders lie side by side in so many rows [over] a map, with a ship of each one's builder at its foot, and what says how many levels it has on that of its quarters. */
internal class CardRow(board: PrintedBoard, over: Int, private val count: Int) {
    private val tall = over - 4
    private val wide = tall * 20 / 31
    private val free = board.columns - count * wide

    fun card(at: Int) = bare(at * wide + free * (at + 1) / (count + 1), 2, wide, tall)

    fun ship(at: Int) = card(at).let { it.copy(row = it.row + tall - 16, rows = 14, shade = Shade.SPACE) }

    fun level(at: Int, level: Int) = card(at).let {
        it.copy(column = it.column + (if (level % 2 == 1) .3 else .7).times(wide).toInt() - 6, row = it.row + (if (level < 3) .17 else .36).times(tall).toInt() - 6, columns = 12, rows = 12, shade = Shade.SPACE)
    }
}

/** Under a map that takes all the width of a phone: a row for the bank, and one for the viewing seat, with so many rows [between] them, whose pieces and stone are so large, over them in the corners. */
internal class Under(board: PrintedBoard, pieces: Pair<Int, Int>, stone: Pair<Int, Int>, between: Int = 0) : Places {
    private val row = board.rows - 2 * (CARD_TALL + 2) - between
    private val own = board.rows - CARD_TALL - 2

    override val bank = List(6) { card(4 + 22 * it, row) }
    override val specials = board.corners(margin = 2)
    override val dice = bare(board.columns - 26, row - 17, 24, 12)
    override val stone = PilePlace.Cell(board.columns - stone.first, row - stone.second, Shade.SPACE, minOf(stone.first, stone.second), minOf(stone.first, stone.second))
    override val pieces = bare(2, row - pieces.second - 2, pieces.first, pieces.second)
    override val held = bare(2, own, 60, CARD_TALL)
    override val played = bare(64, own, 60, CARD_TALL)
    override val won = bare(2, row - pieces.second - 18, 14, 14)
    override val kept = bare(17, row - pieces.second - 18, 14, 14)
    override val asked = bare(136, row, board.columns - 138, CARD_TALL)
    override val given = bare(126, own, board.columns - 128, CARD_TALL)
}

/** Beside a map that is taller than a phone has room for, and that has so many rows of table [over] it, to leave it all the height: the bank left of it, the rest right of it, and the viewing seat's cards in its lower corners. */
internal class Beside(board: PrintedBoard, over: Int) : Places {
    private val right = board.columns - CARD_WIDE - 1
    private val own = board.rows - CARD_TALL - 1
    private val top = over + CARD_TALL + 6
    private val free = (own - top - 90) / 2

    override val bank = List(6) { card(1, top + (CARD_TALL + 1) * it) }
    override val specials = board.corners(margin = 1).map { it.copy(row = it.row + over) }
    override val won = bare(1, own - 34, CARD_WIDE, 16)
    override val kept = bare(1, own - 17, CARD_WIDE, 16)
    override val asked = bare(right, top, CARD_WIDE, free - 2)
    override val given = bare(right, top + free, CARD_WIDE, free - 2)
    override val pieces = bare(right + 1, own - 90, CARD_WIDE - 2, 52)
    override val stone = PilePlace.Cell(right, own - 36, Shade.SPACE, 20, 20)
    override val dice = bare(right, own - 13, 20, 10)
    override val held = bare(1, own, 50, CARD_TALL)
    override val played = bare(board.columns - 51, own, 50, CARD_TALL)
}

/** Under a map likewise, for the Fishermen, with a row for the fish between those for the bank and the viewing seat. */
internal class UnderFish(board: PrintedBoard, private val under: Under = Under(board, pieces = 20 to 40, stone = 26 to 43, between = CARD_TALL + 2)) : Places by under {
    private val row = board.rows - 2 * (CARD_TALL + 2)
    private val wide = board.columns / 8
    private val left = board.columns - 5 * wide - 1

    override val fish = bare(2, row, left - 18, CARD_TALL)
    override val pool = List(2) { bare(left - 15, row + 14 * it, 14, 14) }
    override val favors = List(5) { bare(left + wide * it, row, wide - 1, CARD_TALL) }
    override val boot = bare(2, 32, 16, 16)
    override val robber = bare(board.columns - 16, 32, TOKEN, TOKEN)
}

/** Under a map likewise, for Cities & Knights: a row for the bank, one for the improvements, and one for the viewing seat, with the barbarians' way in the corner to the upper left. */
internal class UnderKnights(board: PrintedBoard) : Places {
    private val row = board.rows - 3 * (CARD_TALL + 2)
    private val areas = row + CARD_TALL + 2
    private val own = areas + CARD_TALL + 2

    override val bank = List(8) { card(4 + (board.columns - 8) / 8 * it, row) }
    override val specials = board.corners(margin = 2).drop(1)
    override val dice = bare(board.columns - 38, row - 15, 36, 12)
    override val stone = PilePlace.Cell(board.columns - 26, row - 43, Shade.SPACE, 26, 26)
    override val pieces = bare(2, row - 58, 30, 56)
    override val held = bare(2, own, 72, CARD_TALL)
    override val played = bare(76, own, 52, CARD_TALL)
    override val won = pieces
    override val kept = pieces
    override val markers = List(3) { bare(2 + 50 * it, areas, CARD_TALL, CARD_TALL) }
    override val decks = markers.map { card(it.column + CARD_TALL + 1, areas) }
    override val asked = bare(152, areas, board.columns - 154, CARD_TALL)
    override val given = bare(130, own, board.columns - 132, CARD_TALL)

    /** On the tile printed in the corner, by where its spaces are there. */
    override val voyage = SPACES.map { (across, down) -> PilePlace.Cell((across * TILE_WIDE).roundToInt() - 3, (down * TILE_TALL).roundToInt() - 3, Shade.SPACE, 9, 9) }

    private companion object {
        const val TILE_WIDE = 38
        const val TILE_TALL = 42

        /** From the start to where they land. */
        val SPACES = listOf(904 to 155, 607 to 162, 308 to 211, 468 to 458, 661 to 667, 756 to 949, 455 to 1006, 160 to 1018).map { (across, down) -> across / 1068.0 to down / 1178.0 }
    }
}
