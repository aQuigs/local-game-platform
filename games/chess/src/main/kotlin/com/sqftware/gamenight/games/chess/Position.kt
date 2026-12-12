package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import kotlin.math.abs

internal val board = SquareBoard(8)

/** A man moved from one square to another. A king that castles moves two. */
internal data class Step(val from: Square, val to: Square)

internal val PieceColor.other get() = if (this == PieceColor.WHITE) PieceColor.BLACK else PieceColor.WHITE

/** Which way the pawns of a color go, and the row the rest of its men start in, as counted from white's side. */
private val PieceColor.forward get() = if (this == PieceColor.WHITE) 1 else -1
private val PieceColor.home get() = if (this == PieceColor.WHITE) 0 else 7
internal val PieceColor.lastRow get() = other.home

private val straight = listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)
private val diagonal = listOf(1 to 1, 1 to -1, -1 to -1, -1 to 1)
private val leaps = listOf(1, -1).flatMap { x -> listOf(1, -1).flatMap { y -> listOf(x to 2 * y, 2 * x to y) } }

/** Which ways a man goes as far as it can, and which ways one step. A pawn is like no other. */
private val ChessRole.slides get() = when (this) {
    ChessRole.QUEEN -> straight + diagonal
    ChessRole.ROOK -> straight
    ChessRole.BISHOP -> diagonal
    else -> emptyList()
}
private val ChessRole.steps get() = when (this) {
    ChessRole.KING -> straight + diagonal
    ChessRole.KNIGHT -> leaps
    else -> emptyList()
}

/**
 * Where each man stands, with white's first rank as the first row, and whose [turn] it is. Of the kings and rooks, those on the squares
 * [unmoved] have yet to move, and a pawn that has just gone two squares can be taken on the one it has [passed]. Two alike allow the same moves.
 */
data class Position(val men: Map<Square, Chessman>, val turn: PieceColor = PieceColor.WHITE, val unmoved: Set<Square> = emptySet(), val passed: Square? = null) {
    private val movers get() = men.filterValues { it.color == turn }.keys

    /** Every move there is, were it not for the mover's own king. */
    internal val open: List<Step> by lazy { movers.flatMap(::stepsFrom) }

    /** Those that do not leave that in check. */
    internal val legal: List<Step> by lazy { open.filterNot { after(it).isInCheck(turn) } }

    /** Every move that the men would have with none in their way, and any pawn something to take. */
    internal val imagined: List<Step> get() = movers.flatMap { from ->
        val man = men.getValue(from)
        val taking = if (man.role == ChessRole.PAWN) listOf(-1, 1).map { from.toward(it, turn.forward) }.filter { it in board }.map { Step(from, it) } else emptyList()

        (copy(men = mapOf(from to man), passed = null).stepsFrom(from) + taking).filter { men[it.to]?.color != turn }
    }

    val isCheck: Boolean get() = isInCheck(turn)

    /** Whether neither side has the men for a checkmate, however badly the other plays. */
    val isDead: Boolean get() {
        val rest = men.filterValues { it.role != ChessRole.KING }

        return rest.isEmpty() || rest.size == 1 && rest.values.single().role in setOf(ChessRole.BISHOP, ChessRole.KNIGHT) ||
            rest.values.all { it.role == ChessRole.BISHOP } && rest.keys.distinctBy { it.isDark }.size == 1
    }

    private fun isInCheck(color: PieceColor): Boolean {
        val king = men.entries.firstOrNull { it.value == Chessman(ChessRole.KING, color) }?.key ?: return false

        return isAttacked(king, color.other)
    }

    private fun isAttacked(square: Square, by: PieceColor): Boolean = men.any { (from, man) ->
        man.color == by && when (man.role) {
            ChessRole.PAWN -> square.row == from.row + by.forward && abs(square.column - from.column) == 1
            else -> square in reachedBy(from, man)
        }
    }

    /** Every square that a man, not a pawn, could move to or protects. */
    private fun reachedBy(from: Square, man: Chessman): List<Square> {
        val slid = man.role.slides.flatMap { (across, up) ->
            val line = from.line(across, up).takeWhile { it in board }.toList()

            line.take(line.indexOfFirst { it in men }.let { if (it < 0) line.size else it + 1 })
        }

        return slid + man.role.steps.map { (across, up) -> from.toward(across, up) }.filter { it in board }
    }

    private fun stepsFrom(from: Square): List<Step> {
        val man = men.getValue(from)
        val to = when (man.role) {
            ChessRole.PAWN -> pawnSteps(from, man.color)
            ChessRole.KING -> reachedBy(from, man) + castled(from, man.color)
            else -> reachedBy(from, man)
        }

        return to.filter { men[it]?.color != man.color }.map { Step(from, it) }
    }

    private fun pawnSteps(from: Square, color: PieceColor): List<Square> {
        val ahead = from.line(0, color.forward)
            .take(if (from.row == color.home + color.forward) 2 else 1)
            .takeWhile { it in board && it !in men }
        val taking = listOf(-1, 1).map { from.toward(it, color.forward) }.filter { it in men || it == passed }

        return ahead.toList() + taking
    }

    /** Where the king goes to castle. Whether it would end in check is seen to with every other move. */
    private fun castled(king: Square, color: PieceColor): List<Square> {
        if (king !in unmoved || isInCheck(color)) return emptyList()

        return unmoved.filter { it.row == king.row && it != king }.mapNotNull { rook ->
            val way = if (rook.column > king.column) 1 else -1
            val between = king.line(way, 0).takeWhile { it != rook }

            king.toward(way, 0, by = 2).takeIf { between.none { it in men } && !isAttacked(king.toward(way, 0), color.other) }
        }
    }

    /** Where the man stands that [step] takes, if it takes one. */
    internal fun taken(step: Step): Square? = when {
        step.to in men -> step.to
        step.to == passed && men.getValue(step.from).role == ChessRole.PAWN -> Square(step.to.column, step.from.row)
        else -> null
    }

    internal fun after(step: Step): Position {
        val man = men.getValue(step.from)
        val moved = men - setOfNotNull(step.from, taken(step)) + (step.to to man)
        val isTwo = man.role == ChessRole.PAWN && abs(step.to.row - step.from.row) == 2
        val over = Square(step.from.column, (step.from.row + step.to.row) / 2)

        return Position(moved.withRookOf(step, man), turn.other, (unmoved - step.from - step.to).thatMayCastle, over.takeIf { isTwo })
    }

    /** As if no pawn had passed, unless one can be taken for it. */
    internal val settled: Position get() = if (passed == null || legal.any { it.to == passed && men.getValue(it.from).role == ChessRole.PAWN }) this else copy(passed = null)

    /** A rook goes to the other side of a king that castles. */
    private fun Map<Square, Chessman>.withRookOf(step: Step, man: Chessman): Map<Square, Chessman> {
        val way = step.to.column - step.from.column
        if (man.role != ChessRole.KING || abs(way) != 2) return this

        val corner = Square(if (way > 0) 7 else 0, step.from.row)

        return this - corner + (Square(step.from.column + way / 2, step.from.row) to getValue(corner))
    }

    /** But for a king without its rooks, and rooks without their king. */
    private val Set<Square>.thatMayCastle get() = groupBy { it.row }.values.filter { row -> row.size > 1 && row.any { it.column == KING } }.flatten().toSet()

    companion object {
        /** The column that kings start in. */
        private const val KING = 4

        private val rank = listOf(ChessRole.ROOK, ChessRole.KNIGHT, ChessRole.BISHOP, ChessRole.QUEEN, ChessRole.KING, ChessRole.BISHOP, ChessRole.KNIGHT, ChessRole.ROOK)

        val START: Position = run {
            val men = listOf(PieceColor.WHITE, PieceColor.BLACK).flatMap { color ->
                rank.mapIndexed { column, role -> Square(column, color.home) to Chessman(role, color) } + rank.indices.map { Square(it, color.home + color.forward) to Chessman(ChessRole.PAWN, color) }
            }.toMap()

            Position(men, unmoved = men.filterValues { it.role == ChessRole.KING || it.role == ChessRole.ROOK }.keys)
        }
    }
}
