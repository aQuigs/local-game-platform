package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** A square of a [SquareBoard], by how far it is from the left and up from the near side, as the board lies in front of whoever sees it unturned. */
@Serializable
data class Square(val column: Int, val row: Int) {
    val name: String get() = "${'a' + column}${row + 1}"
    val pile: PileId get() = PileId(name)

    /** On a checkered board, which has a dark one at the left of the near side. */
    val isDark: Boolean get() = (column + row) % 2 == 0

    val beside: List<Square> get() = listOf(toward(1, 0), toward(-1, 0), toward(0, 1), toward(0, -1))

    /** The eight that touch it, at a corner too. */
    val around: List<Square> get() = (-1..1).flatMap { across -> (-1..1).map { toward(across, it) } } - this

    fun toward(across: Int, up: Int, by: Int = 1) = Square(column + across * by, row + up * by)

    /** This and all that can be reached from it, by way of others [beside] each other that are [inIt]. */
    fun region(inIt: (Square) -> Boolean): Set<Square> = reached { it.beside.filter(inIt) }

    /** Every square that way from this one, on past the edge of any board. */
    fun line(across: Int, up: Int): Sequence<Square> = generateSequence(toward(across, up)) { it.toward(across, up) }

    /** This one and those in line with it, along one way and back, for as long as each [isIn]. */
    fun along(across: Int, up: Int, isIn: (Square) -> Boolean): List<Square> = line(-across, -up).takeWhile(isIn).toList().reversed() + this + line(across, up).takeWhile(isIn)

    /** The lines [along] every way there is: across, up and both diagonals. */
    fun lines(isIn: (Square) -> Boolean): List<List<Square>> = listOf(1 to 0, 0 to 1, 1 to 1, 1 to -1).map { (across, up) -> along(across, up, isIn) }

    /** As a pile at [place] on a board, with one [piece] on it at most. */
    fun holding(piece: Piece?, kind: PieceKind, place: PilePlace.Cell, glow: Glow? = null) = holding(listOfNotNull(piece), kind, place, glow)

    /** As a pile at [place] on a board, with these [pieces] on it, the lowest first. */
    fun holding(pieces: List<Piece>, kind: PieceKind, place: PilePlace.Cell, glow: Glow? = null) =
        PileView(pile, name, PileLayout.STACK, pieces, place, kind = kind, glow = listOfNotNull(glow).associateBy { 0 })
}

/** A board of so many squares each way, with a seat at either end of it. */
@Serializable
class SquareBoard(private val columns: Int, private val rows: Int = columns) {
    @Transient
    val squares: List<Square> = (0 until rows).flatMap { row -> (0 until columns).map { Square(it, row) } }

    operator fun contains(square: Square): Boolean = square.column in 0 until columns && square.row in 0 until rows

    /** Where [square] lies in front of a seat, to which the board [isTurned] if it sits at the far end. */
    fun cell(square: Square, isTurned: Boolean, shade: Shade = if (square.isDark) Shade.DARK else Shade.LIGHT): PilePlace.Cell =
        if (isTurned) PilePlace.Cell(columns - 1 - square.column, square.row, shade) else PilePlace.Cell(square.column, rows - 1 - square.row, shade)
}

/** This and all that can be reached from it, one after another, by way of what lies [beside] each. */
fun <T> T.reached(beside: (T) -> List<T>): Set<T> {
    val found = linkedSetOf(this)
    val next = ArrayDeque(found)

    while (next.isNotEmpty()) beside(next.removeFirst()).filterTo(next, found::add)

    return found
}

/** The square a player would call this, such as "c4". */
fun square(name: String) = Square(name[0].lowercaseChar() - 'a', name[1].digitToInt() - 1)
