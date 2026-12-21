package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.bare
import kotlin.math.roundToInt

internal const val CARD_WIDE = 20
internal const val CARD_TALL = 28

/** The rows that one of cards takes. */
private const val ROW = CARD_TALL + 2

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

    /** Beside the last of those. */
    val harbormaster: PilePlace.Cell get() = specials.last().run { card(column - CARD_WIDE - 2, row) }

    /** With event cards, those yet to be turned over and those that have been, and where the stone and the dice then are. */
    val turning: Turning

    /** Where gold lies, if not in a row of its own. */
    val coins: Coins? get() = null

    /** The card of each mission. */
    val missions: List<PilePlace.Cell> get() = emptyList()

    /** The robber while it waits to come in. */
    val robber: PilePlace.Cell get() = specials.last().run { bare(column + columns - TOKEN, row + rows + 2, TOKEN, TOKEN) }
}

/** Around the picture of one of the steps on the card of a mission, which are in two rows. */
internal fun step(mission: PilePlace.Cell, step: Int) = PilePlace.Cell(mission.column + 1 + step % 4 * 11, mission.row + 1 + step / 4 * 14, Shade.SPACE, 11, 10)

/** Where the gold of the viewing seat lies, that of the bank, and what is asked for and set out of it. */
internal interface Coins {
    val own: PilePlace.Cell
    val bank: PilePlace.Cell
    val asked: PilePlace.Cell
    val out: PilePlace.Cell
}

/** With the [deck] and the cards [turned] over in place of dice, the rest is clear of those. */
internal class Turning(val deck: PilePlace.Cell, val turned: PilePlace.Cell, val stone: PilePlace.Cell, val dice: PilePlace.Cell)

/** In the lower right corner of a map, over the row [under] it. */
private fun PrintedBoard.turning(under: Int): Turning {
    val row = under - CARD_TALL - 2

    return Turning(card(columns - 2 * CARD_WIDE - 4, row), card(columns - CARD_WIDE - 2, row), stone = PilePlace.Cell(columns - 43, row - 21, Shade.SPACE, 20, 20), dice = bare(columns - 26, row - 14, 24, 12))
}

/** In the middle of a card that lies there. */
internal fun marking(card: PilePlace.Cell) = card.run { bare(column + (columns - TOKEN) / 2, row + (rows - TOKEN) / 2, TOKEN, TOKEN) }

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

/** Under a map that takes all the width of a phone: a row for the bank, and one for the viewing seat, with one [between] them where its scenario has any use for that, whose pieces and stone are so large, over them in the corners. */
internal class Under(board: PrintedBoard, pieces: Pair<Int, Int> = 20 to 40, stone: Pair<Int, Int> = 26 to 43, between: Boolean = false) : Places {
    private val row = board.rows - (if (between) 3 else 2) * ROW
    private val own = board.rows - CARD_TALL - 2

    override val bank = List(6) { card(4 + 22 * it, row) }
    override val specials = board.corners(margin = 2)
    override val dice = bare(board.columns - 26, row - 17, 24, 12)
    override val stone = PilePlace.Cell(board.columns - stone.first, row - stone.second, Shade.SPACE, minOf(stone.first, stone.second), minOf(stone.first, stone.second))
    override val turning = board.turning(row)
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
    override val turning = specials.first().run { Turning(card(column + 2 * CARD_WIDE + 2, row), card(column + CARD_WIDE + 1, row), stone, dice) }
    override val held = bare(1, own, 50, CARD_TALL)
    override val played = bare(board.columns - 51, own, 50, CARD_TALL)
}

/** Likewise beside a map to explore, for which nobody has development cards or an award: the pieces and the gold lie in the lower corners, where those would, and a mission in an upper one. */
internal class Offshore(board: PrintedBoard, private val beside: Beside = Beside(board, over = 0)) : Places by beside {
    override val pieces = beside.held.copy(columns = 62)
    override val missions = listOf(bare(1, 1, 46, 30))
    override val coins = object : Coins {
        override val own = coin(beside.played.column + 22, beside.played.row, 27)
        override val bank = coin(beside.bank.last().column, beside.bank.last().row + 4, 20)
        override val asked = coin(beside.asked.column + 3, beside.asked.row + beside.asked.rows - 14, 14)
        override val out = coin(beside.given.column + 3, beside.given.row + beside.given.rows - 14, 14)
    }

    private fun coin(column: Int, row: Int, wide: Int) = PilePlace.Cell(column, row, Shade.SPACE, wide, wide)
}

/** Where the fish of the viewing seat, those of nobody, face down and spent, and what they are good for lie in the row between those under a map, and its boot over that. */
internal class FishRow(board: PrintedBoard) {
    private val row = board.rows - 2 * ROW
    private val wide = board.columns / 8
    private val left = board.columns - 5 * wide - 1

    val fish = bare(2, row, left - 18, CARD_TALL)
    val pool = List(2) { bare(left - 15, row + 14 * it, 14, 14) }
    val favors = List(5) { bare(left + wide * it, row, wide - 1, CARD_TALL) }
    val boot = bare(2, 32, 16, 16)
}

/** Likewise the coins of the viewing seat, what else it has, those of the bank, and those it asks for and sets out, beside the cards of each. */
internal class GoldRow(board: PrintedBoard) : Coins {
    private val row = board.rows - 2 * ROW

    override val own = coin(3, row, 27)
    override val bank = coin(111, row, 27)
    override val asked = coin(141, row, 14)
    override val out = coin(141, row + 14, 14)

    /** Twice as wide as tall, in the middle of its place. */
    val won = coin(34, row - 11, 50)

    val prisoners = coin(40, row, 27)

    /** What its wagon carries, what it has delivered, and the next card of its baggage train. */
    val load = coin(33, row + 2, 24)
    val delivered = coin(59, row + 2, 24)
    val train = card(86, row)

    private fun coin(column: Int, row: Int, wide: Int) = PilePlace.Cell(column, row, Shade.SPACE, wide, wide)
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
    override val turning = board.turning(row)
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
