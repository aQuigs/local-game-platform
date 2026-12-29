package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard

/** How many files each army has. */
internal const val FILES = 8

/** What the rules of chess need to know of a board: where men go from each of its squares, and where the armies start. */
internal interface Board {
    /** In the order they take their turns. */
    val armies: List<PieceColor>

    val squares: List<Square>

    /** What it is printed as, unless it is laid out in squares alone. */
    val print: PrintedBoard? get() = null

    /** What lies each way that a rook goes from each of them, to the edge of the board, the nearest first. */
    val straight: Map<Square, List<List<Square>>>

    /** And each way that a bishop goes. */
    val diagonal: Map<Square, List<List<Square>>>

    /** Where a knight goes. */
    val leaps: Map<Square, List<Square>>

    /** The first four squares of each file of an army, from its player's left: where a man starts, then its pawn, what that passes over if it goes two squares, and where it then stands. */
    val files: Map<PieceColor, List<List<Square>>>

    /** Each way that a pawn of [army] goes from [from], and how far where nothing is in its way. */
    fun ahead(army: PieceColor, from: Square): List<List<Square>>

    /** Where it takes. */
    fun takes(army: PieceColor, from: Square): Set<Square>

    fun promotes(army: PieceColor, at: Square): Boolean

    /** Where the men behind the pawns of [army] start. */
    fun home(army: PieceColor): List<Square> = files.getValue(army).map { it.first() }

    /** How far the [print] is turned in front of whoever has [army], and where [square] then lies. */
    fun turned(army: PieceColor): Int = 0
    fun cell(square: Square, army: PieceColor): PilePlace.Cell
}

/** The usual one, with a side for each of two armies. */
internal object Checkered : Board {
    private val board = SquareBoard(FILES)

    override val armies = listOf(PieceColor.WHITE, PieceColor.BLACK)
    override val squares = board.squares

    override val straight = lines(0 to 1, 1 to 0, 0 to -1, -1 to 0)
    override val diagonal = lines(1 to 1, 1 to -1, -1 to -1, -1 to 1)

    override val leaps = squares.associateWith { from -> listOf(1, -1).flatMap { x -> listOf(1, -1).flatMap { y -> listOf(from.toward(x, 2 * y), from.toward(2 * x, y)) } }.filter { it in board } }

    override val files = armies.associateWith { army -> List(FILES) { file -> List(4) { Square(file, army.home + it * army.forward) } } }

    private fun lines(vararg ways: Pair<Int, Int>) = squares.associateWith { from -> ways.map { (across, up) -> from.line(across, up).takeWhile { it in board }.toList() } }

    /** Which way the pawns of a color go, and the row the rest of its men start in, as counted from white's side. */
    private val PieceColor.forward get() = if (this == PieceColor.WHITE) 1 else -1
    private val PieceColor.home get() = if (this == PieceColor.WHITE) 0 else FILES - 1

    override fun ahead(army: PieceColor, from: Square) =
        listOf(from.line(0, army.forward).take(if (from.row == army.home + army.forward) 2 else 1).takeWhile { it in board }.toList())

    override fun takes(army: PieceColor, from: Square) = listOf(-1, 1).map { from.toward(it, army.forward) }.filterTo(mutableSetOf()) { it in board }

    override fun promotes(army: PieceColor, at: Square) = at.row == FILES - 1 - army.home

    override fun cell(square: Square, army: PieceColor) = board.cell(square, isTurned = army == PieceColor.BLACK)
}
