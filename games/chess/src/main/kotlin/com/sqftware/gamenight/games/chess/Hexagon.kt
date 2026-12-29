package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.cellAt

/** How many ranks each army has of its own. */
private const val RANKS = 4

/** How wide a man is, in cells of the board. */
private const val MAN = 13

/** One of the four ways along the ranks and files, as seen by the army that a square belongs to. */
private enum class Way { AHEAD, RIGHT, BACK, LEFT }

/** A square as its [army] counts it, from its player's left and up from their side, out of three that go clockwise around the board. */
private data class Spot(val army: Int, val file: Int, val rank: Int) {
    /** As it is printed: each file goes on into another army's, and has one letter all along, and each rank is one from a side to the next. */
    val square: Square get() {
        val isLeft = file < FILES / 2

        return when (army) {
            0 -> Square(file, rank)
            1 -> Square(if (isLeft) 11 - file else 7 - file, 7 - rank)
            else -> Square(if (isLeft) 7 - file else file + 4, 11 - rank)
        }
    }
}

/**
 * On its way over the board from one square to the next. Past the last rank of an army's own, the left half of its files goes on into those of the
 * army on its left, and the right half into those on its right, down toward that army.
 */
private data class Going(val at: Spot, val way: Way) {
    fun turned(quarters: Int) = copy(way = Way.entries[(way.ordinal + quarters).mod(Way.entries.size)])

    fun on(): Going? = with(at) {
        if (way == Way.AHEAD && rank == RANKS - 1) return Going(Spot((army + if (file < FILES / 2) 1 else 2) % 3, FILES - 1 - file, rank), Way.BACK)

        val next = when (way) {
            Way.AHEAD -> copy(rank = rank + 1)
            Way.RIGHT -> copy(file = file + 1)
            Way.BACK -> copy(rank = rank - 1)
            Way.LEFT -> copy(file = file - 1)
        }

        Going(next, way).takeIf { next.file in 0 until FILES && next.rank >= 0 }
    }

    /** One square on and one to the right, at once. Six squares meet in the very middle, where it goes straight across, to one of the other color. */
    fun aslant(): Going? = with(at) {
        when {
            rank == RANKS - 1 && file == FILES / 2 - 1 && way == Way.AHEAD -> Going(Spot((army + 2) % 3, file + 1, rank), Way.RIGHT)
            rank == RANKS - 1 && file == FILES / 2 && way == Way.LEFT -> Going(Spot((army + 1) % 3, file - 1, rank), Way.BACK)
            else -> on()?.turned(1)?.on()?.turned(-1)
        }
    }
}

/**
 * One for three armies, as in George Dekle's Three-Man Chess: three halves of the usual board, joined into a hexagon. White, red and black go clockwise,
 * each with its queen left of its king.
 */
internal object Hexagon : Board {
    override val armies = listOf(PieceColor.WHITE, PieceColor.RED, PieceColor.BLACK)
    override val print = PrintedBoard.CHESS_FOR_THREE

    private val spots = armies.indices.flatMap { army -> (0 until RANKS).flatMap { rank -> List(FILES) { Spot(army, it, rank) } } }.associateBy { it.square }

    override val squares = spots.keys.toList()

    override val straight = spots.mapValues { (_, spot) -> spot.lines(Going::on) }
    override val diagonal = spots.mapValues { (_, spot) -> spot.lines(Going::aslant) }

    /** Two squares one way and then one to the side, which comes to more near the middle than one and then two would. */
    override val leaps = spots.mapValues { (_, spot) -> spot.ways.mapNotNull { it.on()?.on() }.flatMap { on -> listOf(1, -1).mapNotNull { on.turned(it).on()?.at?.square } }.distinct() }

    override val files = armies.withIndex().associate { (army, color) -> color to List(FILES) { file -> List(RANKS) { Spot(army, file, it).square } } }

    /** Those that share a corner with each, one way and then to the side or the other way about, which are all of its own color. */
    private val corners = spots.mapValues { (_, spot) -> spot.ways.associate { it.way to it.corners() } }

    private val Spot.ways get() = Way.entries.map { Going(this, it) }

    private fun Spot.lines(next: (Going) -> Going?) = ways.map { way -> generateSequence(next(way), next).map { it.at.square }.toList() }

    private fun Going.corners(): Set<Square> =
        listOf(1, -1).flatMap { side -> listOfNotNull(on()?.turned(side)?.on(), turned(side).on()?.turned(-side)?.on()) }.mapTo(mutableSetOf()) { it.at.square }

    private fun isAt(army: PieceColor, at: Square) = spots.getValue(at).army == armies.indexOf(army)

    /** Out of its own ranks, a pawn goes any way but back into them. */
    override fun ahead(army: PieceColor, from: Square): List<List<Square>> {
        if (!isAt(army, from)) return straight.getValue(from).mapNotNull { line -> line.firstOrNull()?.takeUnless { isAt(army, it) }?.let(::listOf) }

        return listOf(straight.getValue(from)[Way.AHEAD.ordinal].take(if (spots.getValue(from).rank == 1) 2 else 1))
    }

    override fun takes(army: PieceColor, from: Square): Set<Square> {
        val corners = corners.getValue(from)

        return if (isAt(army, from)) corners.getValue(Way.AHEAD) else corners.values.flatten().filterNotTo(mutableSetOf()) { isAt(army, it) }
    }

    /** Along the side of either other army, and along the one between them. */
    override fun promotes(army: PieceColor, at: Square): Boolean {
        val (other, file, rank) = spots.getValue(at)

        return when ((other - armies.indexOf(army)).mod(3)) {
            0 -> false
            1 -> rank == 0 || file == 0
            else -> rank == 0 || file == FILES - 1
        }
    }

    override fun turned(army: PieceColor) = (-armies.indexOf(army)).mod(3)

    override fun cell(square: Square, army: PieceColor): PilePlace.Cell = cells.getValue(army).getValue(square)

    // For every view needs all of them
    private val cells by lazy { armies.associateWith { army -> squares.associateWith { print.cellAt(it.name, MAN, MAN, turned = turned(army)).copy(shade = Shade.OUTLINED) } } }
}
