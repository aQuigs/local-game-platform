package com.sqftware.gamenight.games.chess

import com.sqftware.gamenight.table.ChessRole
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable

internal val board = SquareBoard(8)

/** A man moved from one square to another. A king that castles with a [rook] moves two, or onto that rook where the men started shuffled. */
@Serializable
internal data class Step(val from: Square, val to: Square, val rook: Square? = null)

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
 * Where the men behind the pawns started [shuffled][isShuffled], as in Chess960, a king castles by moving onto its rook, since it may not move two.
 */
@Serializable
data class Position(val men: Map<Square, Chessman>, val turn: PieceColor = PieceColor.WHITE, val unmoved: Set<Square> = emptySet(), val passed: Square? = null, val isShuffled: Boolean = false) {
    /** Every move that does not leave the mover's own king in check. */
    internal val legal: List<Step> by lazy { men.filterValues { it.color == turn }.keys.flatMap(::stepsFrom).filterNot { after(it).isInCheck(turn) } }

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
        val to = if (man.role == ChessRole.PAWN) pawnSteps(from, man.color) else reachedBy(from, man)
        val castles = if (man.role == ChessRole.KING) castles(from, man.color) else emptyList()

        return to.filter { men[it]?.color != man.color }.map { Step(from, it) } + castles
    }

    private fun pawnSteps(from: Square, color: PieceColor): List<Square> {
        val ahead = from.line(0, color.forward)
            .take(if (from.row == color.home + color.forward) 2 else 1)
            .takeWhile { it in board && it !in men }
        val taking = listOf(-1, 1).map { from.toward(it, color.forward) }.filter { it in men || it == passed }

        return ahead.toList() + taking
    }

    /**
     * Where the king moves to castle with each rook it may. Nothing but the two can stand where either goes or crosses, and no square the king
     * crosses or lands on can be attacked.
     */
    private fun castles(king: Square, color: PieceColor): List<Step> {
        if (king !in unmoved || isInCheck(color)) return emptyList()

        return unmoved.filter { it.row == king.row && it != king }.mapNotNull { rook ->
            val (kingTo, rookTo) = castledTo(king, rook)
            val crossed = king.rowTo(kingTo) - king
            val cleared = (crossed + rook.rowTo(rookTo)).toSet() - king - rook

            Step(king, if (isShuffled) rook else kingTo, rook).takeIf { cleared.none { it in men } && crossed.none { isAttacked(it, color.other) } }
        }
    }

    /** Where the man stands that [step] takes, if it takes one. */
    internal fun taken(step: Step): Square? = when {
        step.rook != null -> null
        step.to in men -> step.to
        step.to == passed && men.getValue(step.from).role == ChessRole.PAWN -> Square(step.to.column, step.from.row)
        else -> null
    }

    internal fun after(step: Step): Position {
        val man = men.getValue(step.from)
        val moved = when (val rook = step.rook) {
            null -> men - setOfNotNull(step.from, taken(step)) + (step.to to man)
            else -> {
                val (kingTo, rookTo) = castledTo(step.from, rook)
                men - step.from - rook + (kingTo to man) + (rookTo to men.getValue(rook))
            }
        }
        val isTwo = man.role == ChessRole.PAWN && abs(step.to.row - step.from.row) == 2
        val over = Square(step.from.column, (step.from.row + step.to.row) / 2)

        return copy(men = moved, turn = turn.other, unmoved = (unmoved - step.from - step.to).thatMayCastle(moved), passed = over.takeIf { isTwo })
    }

    /** As if no pawn had passed, unless one can be taken for it. */
    internal val settled: Position get() = if (passed == null || legal.any { it.to == passed && men.getValue(it.from).role == ChessRole.PAWN }) this else copy(passed = null)

    /** The squares that [step] is seen going from and to: where a king castles without moving, its rook's. */
    internal fun path(step: Step): List<Square> {
        val (kingTo, rookTo) = step.rook?.let { castledTo(step.from, it) } ?: return listOf(step.from, step.to)

        return if (kingTo == step.from) listOf(step.rook, rookTo) else listOf(step.from, kingTo)
    }

    /** But for a king without its rooks, and rooks without their king. */
    private fun Set<Square>.thatMayCastle(moved: Map<Square, Chessman>) = groupBy { it.row }.values.filter { row -> row.size > 1 && row.any { moved[it]?.role == ChessRole.KING } }.flatten().toSet()

    companion object {
        val START: Position = lined(listOf(ChessRole.ROOK, ChessRole.KNIGHT, ChessRole.BISHOP, ChessRole.QUEEN, ChessRole.KING, ChessRole.BISHOP, ChessRole.KNIGHT, ChessRole.ROOK))

        /** As in Chess960: the men behind the pawns in an order drawn at random, the same for both sides, with a bishop on each color and the king between the rooks. */
        fun shuffled(random: Random): Position {
            val rank = MutableList<ChessRole?>(8) { null }
            fun place(role: ChessRole, columns: IntProgression = rank.indices) {
                rank[columns.filter { rank[it] == null }.random(random)] = role
            }

            place(ChessRole.BISHOP, rank.indices step 2)
            place(ChessRole.BISHOP, 1..rank.lastIndex step 2)
            listOf(ChessRole.QUEEN, ChessRole.KNIGHT, ChessRole.KNIGHT).forEach { place(it) }
            listOf(ChessRole.ROOK, ChessRole.KING, ChessRole.ROOK).forEach { rank[rank.indexOf(null)] = it }

            return lined(rank.requireNoNulls(), isShuffled = true)
        }

        /** Each side's men behind its pawns in the order of [rank], from white's left. */
        private fun lined(rank: List<ChessRole>, isShuffled: Boolean = false): Position {
            val men = listOf(PieceColor.WHITE, PieceColor.BLACK).flatMap { color ->
                rank.mapIndexed { column, role -> Square(column, color.home) to Chessman(role, color) } + rank.indices.map { Square(it, color.home + color.forward) to Chessman(ChessRole.PAWN, color) }
            }.toMap()

            return Position(men, unmoved = men.filterValues { it.role == ChessRole.KING || it.role == ChessRole.ROOK }.keys, isShuffled = isShuffled)
        }
    }
}

/** Where a king and the rook it castles with end, as in standard chess: the king on the g-file or the c-file, on the rook's side, with the rook beside it toward the middle. */
private fun castledTo(king: Square, rook: Square): Pair<Square, Square> {
    val isShort = rook.column > king.column

    return Square(if (isShort) 6 else 2, king.row) to Square(if (isShort) 5 else 3, king.row)
}

/** The squares of a row from this one to [other], both of them too. */
private fun Square.rowTo(other: Square): List<Square> = (minOf(column, other.column)..maxOf(column, other.column)).map { Square(it, row) }
