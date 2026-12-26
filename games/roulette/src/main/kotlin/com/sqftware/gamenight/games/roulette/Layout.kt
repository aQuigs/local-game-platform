package com.sqftware.gamenight.games.roulette

import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.bare
import kotlinx.serialization.Serializable

/** The pocket marked 00, which no other number can stand for. */
internal const val DOUBLE_ZERO = 37

internal const val NUMBERS = 36

private val reds = setOf(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36)

/** Some numbers that a bet is on. */
@Serializable
data class Bet(val numbers: Set<Int>) {
    constructor(vararg numbers: Int) : this(numbers.toSet())

    /** What it pays to one, which is fair but for the zeros, in whole chips. */
    val pays: Int get() = NUMBERS / numbers.size - 1

    /** Whether it is on half of the numbers, as red is. */
    val isEven: Boolean get() = pays == 1

    internal companion object {
        val red = Bet(reds)
        val black = Bet((1..NUMBERS).toSet() - reds)
    }
}

internal fun name(pocket: Int) = if (pocket == DOUBLE_ZERO) "00" else "$pocket"

internal fun isRed(pocket: Int) = pocket in reds

internal fun isZero(pocket: Int) = pocket == 0 || pocket == DOUBLE_ZERO

/** A place on the felt to bet. */
internal class Spot(val label: String, val bet: Bet, val cell: PilePlace.Cell) {
    val pile = PileId(label)
}

/**
 * Where everything lies on [com.sqftware.gamenight.table.PrintedBoard.ROULETTE], as tools/roulette.html draws it: rows of three numbers,
 * where a chip on a line between some is on all of them, and one at the right end of a row on that whole row.
 */
internal class Layout(val hasDoubleZero: Boolean) {
    /** The pockets of the wheel, clockwise from 0. */
    private val around = if (hasDoubleZero) {
        listOf(0, 28, 9, 26, 30, 11, 7, 20, 32, 17, 5, 22, 34, 15, 3, 24, 36, 13, 1, DOUBLE_ZERO, 27, 10, 25, 29, 12, 8, 19, 31, 18, 6, 21, 33, 16, 4, 23, 35, 14, 2)
    } else {
        listOf(0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26)
    }

    val board = if (hasDoubleZero) PrintedBoard.ROULETTE else PrintedBoard.ROULETTE_SINGLE

    fun wheelAt(pocket: Int, strikes: List<RouletteWheel.Strike>) = RouletteWheel(around.indexOf(pocket), name(pocket), hasDoubleZero, strikes)

    private val lines = List(NUMBERS / ACROSS) { down -> List(ACROSS) { across -> down * ACROSS + across + 1 } }

    val spots: List<Spot> = zeros() + lines.flatMapIndexed(::line) + outside()

    val bets: Map<PileId, Bet> = spots.associate { it.pile to it.bet }

    /** A row of numbers, and what lies between it and the one under it. */
    private fun line(down: Int, numbers: List<Int>): List<Spot> {
        val under = lines.getOrNull(down + 1)
        val top = TOP + ROW * (down + 1) + EDGE
        val within = Band(top, if (under == null) ROW - EDGE else ROW - 2 * EDGE)

        return within.bets(numbers) + (under?.let { Band(top + ROW - 2 * EDGE, 2 * EDGE).between(numbers, it) } ?: emptyList())
    }

    /** All that is printed around the number of the [pocket], lines and all. */
    fun box(pocket: Int): PilePlace.Cell = when {
        !isZero(pocket) -> bare(LEFT + (pocket - 1) % ACROSS * WIDE, TOP + ROW * (1 + (pocket - 1) / ACROSS), WIDE, ROW)
        !hasDoubleZero -> bare(LEFT, TOP, RIGHT - LEFT, ROW)
        else -> bare(if (pocket == 0) LEFT else MIDDLE, TOP, MIDDLE - LEFT, ROW)
    }

    /** One strip across the numbers, which is either within a row of them or on the line between two. */
    private class Band(private val top: Int, private val rows: Int) {
        fun cell(column: Int, columns: Int) = bare(column, top, columns, rows)

        fun on(across: Int) = centers[across].let { cell(it.first, it.last - it.first) }

        fun beside(across: Int) = centers[across].last.let { cell(it, centers[across + 1].first - it) }

        fun end() = cell(centers.last().last, END)

        fun bets(numbers: List<Int>): List<Spot> =
            numbers.mapIndexed { across, number -> spot(on(across), number) } +
                numbers.zipWithNext().mapIndexed { across, (one, other) -> spot(beside(across), one, other) } +
                spot(end(), *numbers.toIntArray())

        fun between(over: List<Int>, under: List<Int>): List<Spot> =
            over.zip(under).mapIndexed { across, (one, other) -> spot(on(across), one, other) } +
                over.zip(under).zipWithNext().mapIndexed { across, (left, right) -> spot(beside(across), left.first, right.first, left.second, right.second) } +
                spot(end(), *(over + under).toIntArray())
    }

    /** The head of the table, and the line between it and the first row. */
    private fun zeros(): List<Spot> {
        val head = Band(TOP, ROW - EDGE)
        val line = Band(TOP + ROW - EDGE, 2 * EDGE)

        return if (hasDoubleZero) {
            listOf(
                spot(head.cell(LEFT, MIDDLE - LEFT - EDGE * 2), 0),
                spot(head.cell(MIDDLE - EDGE * 2, EDGE * 4), 0, DOUBLE_ZERO),
                spot(head.cell(MIDDLE + EDGE * 2, RIGHT - MIDDLE - EDGE * 2), DOUBLE_ZERO),
                spot(line.on(0), 0, 1),
                spot(line.beside(0), 0, 1, 2),
                spot(line.on(1), 0, DOUBLE_ZERO, 2),
                spot(line.beside(1), DOUBLE_ZERO, 2, 3),
                spot(line.on(2), DOUBLE_ZERO, 3),
                spot(line.end(), 0, DOUBLE_ZERO, 1, 2, 3),
            )
        } else {
            listOf(spot(head.cell(LEFT, RIGHT - LEFT), 0)) + line.between(List(ACROSS) { 0 }, lines.first())
        }
    }

    private fun outside(): List<Spot> {
        val all = (1..NUMBERS).toList()
        val columns = List(ACROSS) { across -> Spot("Column ${across + 1}", Bet(all.filter { (it - 1) % ACROSS == across }.toSet()), bare(LEFT + across * WIDE, TOP + ROW * 13, WIDE, ROW)) }
        val dozens = listOf("1st 12", "2nd 12", "3rd 12").zip(all.chunked(NUMBERS / 3)).mapIndexed { at, (label, numbers) -> Spot(label, Bet(numbers.toSet()), bare(DOZENS, TOP + ROW * (1 + 4 * at), LEFT - DOZENS, ROW * 4)) }
        val halves = listOf(
            "1 to 18" to Bet((1..NUMBERS / 2).toSet()),
            "Even" to Bet(all.filter { it % 2 == 0 }.toSet()),
            "Red" to Bet.red,
            "Black" to Bet.black,
            "Odd" to Bet(all.filter { it % 2 == 1 }.toSet()),
            "19 to 36" to Bet((NUMBERS / 2 + 1..NUMBERS).toSet()),
        ).mapIndexed { at, (label, bet) -> Spot(label, bet, bare(HALVES, TOP + ROW * (1 + 2 * at), DOZENS - HALVES, ROW * 2)) }

        return columns + dozens + halves
    }

    companion object {
        private const val ACROSS = 3

        // Where the print starts and ends, how large the box of a number is, and how near its edge a chip is on the line
        private const val TOP = 4
        private const val HALVES = 4
        private const val DOZENS = 23
        private const val LEFT = 42
        private const val WIDE = 38
        private const val RIGHT = LEFT + ACROSS * WIDE
        private const val MIDDLE = (LEFT + RIGHT) / 2
        private const val ROW = 19
        private const val EDGE = 3
        private const val END = 14

        /** The middle of each column of numbers, and the line between two is what is left. */
        private val centers = listOf(LEFT..LEFT + 30, LEFT + 46..LEFT + 68, LEFT + 84..LEFT + 106)

        val wheel = PileId("wheel")
        val hit = PileId("hit")
        val wheelCell = bare(177, 17, 63, 240)
        val rackCell = bare(16, 280, 208, 30)

        private fun spot(cell: PilePlace.Cell, vararg numbers: Int) = Spot(numbers.distinct().joinToString("-", transform = ::name), Bet(numbers.toSet()), cell)
    }
}
