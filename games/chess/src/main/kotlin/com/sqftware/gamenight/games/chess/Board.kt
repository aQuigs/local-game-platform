package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.square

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

    /** [army], and its partner's if it has one. */
    fun side(army: PieceColor): Set<PieceColor> = setOf(army)

    /** Where the men behind the pawns of [army] start. */
    fun home(army: PieceColor): List<Square> = files.getValue(army).map { it.first() }

    /** How far the [print] is turned in front of whoever has [army], for that to start at the foot of it, and where [square] then lies. The armies go clockwise around it. */
    fun turned(army: PieceColor): Int = print?.let { (-armies.indexOf(army)).mod(it.sides) } ?: 0
    fun cell(square: Square, army: PieceColor): PilePlace.Cell
}

/** Where each square of a board with a [print] lies in front of whoever has each army, with a man so wide on it. */
internal fun Board.cellsOn(print: PrintedBoard, man: Int): Map<PieceColor, Map<Square, PilePlace.Cell>> =
    armies.associateWith { army -> squares.associateWith { print.cellAt(it.name, man, man, turned = turned(army)).copy(shade = Shade.OUTLINED) } }

/** Where an army starts: its queen's rook on [first], the men beside that on [along] its first rank, and its pawns [ahead] of them. */
internal class Side(val first: Square, val along: Pair<Int, Int>, val ahead: Pair<Int, Int>)

/** One of straight rows and columns, with a side for each army, whose pawns are promoted so many ranks [on] from its first. */
internal abstract class Rows(final override val squares: List<Square>, private val sides: Map<PieceColor, Side>, private val on: Int) : Board {
    private val all = squares.toSet()

    final override val armies = sides.keys.toList()

    final override val straight = lines(0 to 1, 1 to 0, 0 to -1, -1 to 0)
    final override val diagonal = lines(1 to 1, 1 to -1, -1 to -1, -1 to 1)

    final override val leaps = squares.associateWith { from -> listOf(1, -1).flatMap { x -> listOf(1, -1).flatMap { y -> listOf(from.toward(x, 2 * y), from.toward(2 * x, y)) } }.filter { it in all } }

    final override val files = sides.mapValues { (_, side) -> side.run { List(FILES) { file -> List(4) { rank -> first.toward(along.first, along.second, file).toward(ahead.first, ahead.second, rank) } } } }

    private fun lines(vararg ways: Pair<Int, Int>) = squares.associateWith { from -> ways.map { (across, up) -> from.line(across, up).takeWhile { it in all }.toList() } }

    private val taken = sides.mapValues { (_, side) ->
        side.run { squares.associateWith { from -> listOf(-1, 1).map { from.toward(ahead.first + it * along.first, ahead.second + it * along.second) }.filterTo(mutableSetOf()) { it in all } } }
    }

    private fun rank(army: PieceColor, at: Square) = sides.getValue(army).run { (at.column - first.column) * ahead.first + (at.row - first.row) * ahead.second }

    override fun ahead(army: PieceColor, from: Square): List<List<Square>> {
        val (across, up) = sides.getValue(army).ahead

        return listOf(from.line(across, up).take(if (rank(army, from) == 1) 2 else 1).takeWhile { it in all }.toList())
    }

    override fun takes(army: PieceColor, from: Square): Set<Square> = taken.getValue(army).getValue(from)

    override fun promotes(army: PieceColor, at: Square) = rank(army, at) == on
}

private val usual = SquareBoard(FILES)

/** The usual one. */
internal object Checkered : Rows(
    usual.squares,
    mapOf(PieceColor.WHITE to Side(Square(0, 0), along = 1 to 0, ahead = 0 to 1), PieceColor.BLACK to Side(Square(0, FILES - 1), along = 1 to 0, ahead = 0 to -1)),
    on = FILES - 1,
) {
    override fun cell(square: Square, army: PieceColor) = usual.cell(square, isTurned = army == PieceColor.BLACK)
}

/**
 * One for four armies, each on an arm of a cross, with its queen left of its king, so that each king faces a queen.
 * In teams, the army across is a partner's, so pawns are promoted on the last row before its arm, and not in the middle of the board.
 */
internal class Cross(private val isInTeams: Boolean) : Rows(
    PrintedBoard.CHESS_FOR_FOUR.outlines.keys.map(::square),
    mapOf(
        PieceColor.RED to Side(square("d1"), along = 1 to 0, ahead = 0 to 1),
        PieceColor.BLUE to Side(square("a11"), along = 0 to -1, ahead = 1 to 0),
        PieceColor.YELLOW to Side(square("k14"), along = -1 to 0, ahead = 0 to -1),
        PieceColor.GREEN to Side(square("n4"), along = 0 to 1, ahead = -1 to 0),
    ),
    on = if (isInTeams) 10 else 7,
) {
    override val print = PrintedBoard.CHESS_FOR_FOUR

    private val cells by lazy { cellsOn(print, man = 12) }

    override fun cell(square: Square, army: PieceColor) = cells.getValue(army).getValue(square)

    override fun side(army: PieceColor) = if (isInTeams) setOf(army, armies[(armies.indexOf(army) + 2) % armies.size]) else setOf(army)
}
