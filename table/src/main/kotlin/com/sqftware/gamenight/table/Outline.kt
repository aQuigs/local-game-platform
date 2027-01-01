package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.hypot
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** A point of a [PrintedBoard], in thousandths of how wide that is, from the upper left corner of the square at its foot. */
@Serializable
data class Point(val x: Int, val y: Int) {
    /** Where it lies once the board is [turned] so many of its [sides] clockwise about the middle of that square. */
    fun turned(turned: Int, sides: Int): Point {
        val (across, down) = Vector(x - MIDDLE, y - MIDDLE).spun(2 * PI * turned / sides)

        return Point((MIDDLE + across).roundToInt(), (MIDDLE + down).roundToInt())
    }
}

/** Of the square at the foot of a board. */
private const val MIDDLE = 500.0

/** A space of a board as it is printed, by its [corners]. */
data class Outline(val corners: List<Point>) {
    private val sides = corners.zip(corners.drop(1) + corners.first())

    val middle: Point get() = Point(corners.map { it.x }.average().toInt(), corners.map { it.y }.average().toInt())

    fun turned(turned: Int, sides: Int): Outline = if (turned == 0) this else Outline(corners.map { it.turned(turned, sides) })

    /** How far a point is from it, in thousandths, which is 0 anywhere in it. */
    fun far(x: Float, y: Float): Float {
        val crossed = sides.count { (from, to) -> (from.y > y) != (to.y > y) && x < from.x + (y - from.y) * (to.x - from.x) / (to.y - from.y) }

        return if (crossed % 2 == 1) 0f else sides.minOf { (from, to) ->
            val (across, down) = (to.x - from.x).toFloat() to (to.y - from.y).toFloat()
            val part = (((x - from.x) * across + (y - from.y) * down) / (across * across + down * down)).coerceIn(0f, 1f)

            hypot((x - from.x - across * part).toDouble(), (y - from.y - down * part).toDouble()).toFloat()
        }
    }
}

/** `tools/darktower.py`, `tools/shelves.html`, `tools/parcheesi.py`, `tools/peggame.html`, `tools/threechess.html`, `tools/strategofields.html` and `tools/eelsandescalators.py` make their files. */
private val darktower by lazy { outlinesIn("board/darktower.txt") }
private val shelves by lazy { outlinesIn("board/shelves.txt") }
private val shelfSets by lazy { outlinesIn("board/shelf_sets.txt") }
private val parcheesi by lazy { outlinesIn("board/parcheesi.txt") }
private val peggame by lazy { outlinesIn("board/peggame.txt") }
private val chessForThree by lazy { outlinesIn("board/chess_for_three.txt") }
private val strategoForThree by lazy { outlinesIn("board/stratego_for_three.txt") }
private val strategoForFour by lazy { outlinesIn("board/stratego_for_four.txt") }
private val eels by lazy { outlinesIn("board/eels.txt") }

/** Without the wall and the tower of the castle. */
private val strategoLakeForThree by lazy { strategoForThree - setOf("h8", "h9") }
private val strategoLakeForFour by lazy { strategoForFour - setOf("h8", "h9") }

/** Fourteen squares each way without three by three at each corner, as `tools/fourchess.html` draws them. */
private val chessForFour by lazy {
    val (margin, side) = 10 to 70
    val arms = 3..10

    SquareBoard(14).squares.filter { it.column in arms || it.row in arms }.associate { square ->
        val (left, top) = margin + side * square.column to margin + side * (13 - square.row)

        square.name to Outline(listOf(Point(left, top), Point(left + side, top), Point(left + side, top + side), Point(left, top + side)))
    }
}

private fun outlinesIn(path: String): Map<String, Outline> = stock(path).associate { line ->
    val words = line.split(' ')

    words.first() to Outline(words.drop(1).map { corner -> corner.split(',').map(String::toInt).let { (x, y) -> Point(x, y) } })
}

/** Those of its spaces that are [Shade.OUTLINED], by the name of their pile. */
val PrintedBoard.outlines: Map<String, Outline> get() = when (this) {
    PrintedBoard.DARKTOWER -> darktower
    PrintedBoard.SHELVES -> shelves
    PrintedBoard.SHELF_SETS -> shelfSets
    PrintedBoard.PARCHEESI -> parcheesi
    PrintedBoard.PEGGAME -> peggame
    PrintedBoard.CHESS_FOR_THREE -> chessForThree
    PrintedBoard.CHESS_FOR_FOUR -> chessForFour
    PrintedBoard.STRATEGO_FOR_THREE -> strategoForThree
    PrintedBoard.STRATEGO_FOR_FOUR -> strategoForFour
    PrintedBoard.STRATEGO_LAKE_FOR_THREE -> strategoLakeForThree
    PrintedBoard.STRATEGO_LAKE_FOR_FOUR -> strategoLakeForFour
    PrintedBoard.EELS -> eels
    else -> emptyMap()
}

/**
 * Each way that this board can be turned a quarter through a dimension that no screen has, by what its button says, if it has such a one: where what lies on
 * each space is seen then, by the names of both. Each player turns it in their own view alone: what is in line stays so, but may be plainer to see.
 */
val PrintedBoard.turns: Map<String, Map<String, String>> get() = if (this == PrintedBoard.SHELF_SETS) setTurns else emptyMap()

/** The three sets change places with the columns, the shelves or the rows. Each button says which of those the set on the right becomes, which is their first or their last. */
private val setTurns by lazy {
    mapOf("Left" to (3 to false), "Right" to (3 to true), "Up" to (1 to false), "Down" to (1 to true), "Front" to (2 to true), "Back" to (2 to false)).mapValues { (_, becomes) ->
        val (across, isLast) = becomes

        shelfSets.keys.associateWith { name ->
            val (shelf, row, column) = name.map { it.digitToInt() - 1 }
            val at = mutableListOf(shelf / 3, shelf % 3, row, column)
            val (set, other) = at[0] to at[across]
            at[0] = if (isLast) 2 - other else other
            at[across] = if (isLast) set else 2 - set

            "${at[0] * 3 + at[1] + 1}${at[2] + 1}${at[3] + 1}"
        }
    }
}

/** Where what lies on the space of this [name] is seen [after] these turns. */
fun PrintedBoard.seenAt(name: String, after: List<String>): String = after.fold(name) { at, turn -> turns[turn]?.get(at) ?: at }

/** So many cells of this board with a [point] of it in their middle, or [up] of them above it. */
fun PrintedBoard.cellAt(point: Point, columns: Int, rows: Int, up: Int = rows / 2): PilePlace.Cell {
    fun cells(thousandths: Int) = thousandths * this.columns / 1_000

    return bare((cells(point.x) - columns / 2).coerceIn(0, this.columns - columns), this.rows - this.columns + cells(point.y) - up, columns, rows)
}

/** The printed [space] of this name, once the board is [turned] so many of its sides clockwise. */
fun PrintedBoard.outline(space: String, turned: Int): Outline = outlines.getValue(space).turned(turned, sides)

/** The same as for a point for the middle of that. */
fun PrintedBoard.cellAt(space: String, columns: Int, rows: Int, up: Int = rows / 2, turned: Int = 0): PilePlace.Cell = cellAt(outline(space, turned).middle, columns, rows, up)

/** How many times as large as all of it a part of a board is at most, when that is looked at closely. */
private const val CLOSEST = 2.5f

/** How many cells past the edge of the board that may go, for what can be touched to be clear of the corner with the way back to all of it. */
private const val PAST = 4

/** The part of this board that shows all of [cells] as large as it can, with them in the middle where the edge allows. It has the board's own shape, to fill the same place. */
fun PrintedBoard.closeTo(cells: Collection<PilePlace.Cell>): PilePlace.Cell = closeTo(cells, columns, rows)

/** As a printed board's, of a bare one of the cells of [board], as far across and down as they reach, but as close as [least] cells across it however large it grows. */
fun closeTo(cells: Collection<PilePlace.Cell>, board: Collection<PilePlace.Cell>, least: Int): PilePlace.Cell {
    val (columns, rows) = board.maxOf { it.column + it.columns } to board.maxOf { it.row + it.rows }

    return closeTo(cells, columns, rows, closest = maxOf(columns, rows) / least.toFloat())
}

private fun closeTo(cells: Collection<PilePlace.Cell>, columns: Int, rows: Int, closest: Float = CLOSEST): PilePlace.Cell {
    val (left, right) = cells.minOf { it.column } to cells.maxOf { it.column + it.columns }
    val (top, bottom) = cells.minOf { it.row } to cells.maxOf { it.row + it.rows }
    val part = maxOf(1 / closest, (right - left) / columns.toFloat(), (bottom - top) / rows.toFloat()).coerceAtMost(1f)
    val (across, down) = ceil(columns * part).toInt() to ceil(rows * part).toInt()

    return bare(((left + right - across) / 2).coerceIn(-PAST, columns + PAST - across), ((top + bottom - down) / 2).coerceIn(-PAST, rows + PAST - down), across, down)
}

/** How far this is turned in front of whoever has the army on that [side] of it, counted clockwise, for it to start at the foot. */
fun PrintedBoard.turnedFor(side: Int): Int = (-side).mod(sides)

/** Where [space] then lies, with a piece so wide on it. */
fun PrintedBoard.cellFor(side: Int, space: String, piece: Int): PilePlace.Cell = cellAt(space, piece, piece, turned = turnedFor(side)).copy(shade = Shade.OUTLINED)
