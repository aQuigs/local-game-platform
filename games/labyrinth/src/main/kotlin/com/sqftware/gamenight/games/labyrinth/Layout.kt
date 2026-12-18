package com.sqftware.gamenight.games.labyrinth

import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.stock
import kotlin.math.abs

/** The number by the finish, which reaching it scores. */
internal const val FINISH = 60

/** A hole, and the numbers printed by it, as the line passes it once or more. */
internal class Hole(val at: Vector, val numbers: List<Int>)

/** How far each wall stands out from the line through its middle, as it is a bar with round ends. */
internal const val WALL = 3.0

/** A wall, by the middles of the round ends of its bar. */
internal class Wall(val from: Vector, val to: Vector)

/** The point of the bar from [from] to [to] nearest [at], and how far along the bar that is, from 0 to 1. */
internal fun nearest(from: Vector, to: Vector, at: Vector): Pair<Vector, Double> {
    val way = to - from
    val along = (((at - from) dot way) / (way dot way)).coerceIn(0.0, 1.0)

    return from + way * along to along
}

/** A line printed on a board, by the points it turns at, from its start. */
internal class Line(private val points: List<Vector>) {
    val start: Vector = points.first()

    private val reached = points.zipWithNext { from, to -> (to - from).length }.runningFold(0.0, Double::plus)

    val length: Double = reached.last()

    /** How far along it is the point nearest [at], of those no further than [within] from [from] along it, so that it never jumps to where the line comes back on the other side of a wall. */
    fun along(at: Vector, from: Double, within: Double): Double = points.indices.drop(1).filter { reached[it] >= from - within && reached[it - 1] <= from + within }.map { end ->
        val start = reached[end - 1]
        val (point, part) = nearest(points[end - 1], points[end], at)
        val there = (start + part * (reached[end] - start)).coerceIn(from - within, from + within)

        (at - point).length to there
    }.minByOrNull { it.first }?.second ?: from

    /** As [along], from wherever on it. */
    fun along(at: Vector): Double = along(at, length / 2, length)
}

/** BRIO's board, as `board.txt` says it is, which the pictures of it are drawn from too. */
internal object Layout {
    private val lines = stock("labyrinth/board.txt").filterNot { it.startsWith("#") }.map { it.split(' ') }

    private fun of(kind: String): List<List<Double>> = lines.filter { it.first() == kind }.map { line -> line.drop(1).map(String::toDouble) }

    private fun List<Double>.at(from: Int = 0) = Vector(this[from], this[from + 1])

    /** Each from end to end, as measured. */
    val walls: List<Wall> = of("wall").map { ends ->
        val (from, to) = ends.at() to ends.at(2)
        val inset = (to - from).to(WALL)

        Wall(from + inset, to - inset)
    }

    val line: Line = Line(of("line").map { it.at() })

    private val printed = of("number").map { it.first().toInt() to it.at(1) }

    /**
     * How far along the line each number is, from 1 on: the first place it is printed at past the number before, as some are printed twice. One
     * printed only before that, beside a hole the line comes back to, is halfway on to the next. The last is at the finish.
     */
    private val numbers: List<Double> = run {
        val past = (1 until FINISH).runningFold(0.0) { last, number -> printed.filter { it.first == number }.map { line.along(it.second) }.filter { it > last }.minOrNull() ?: last }.drop(1) + line.length

        past.mapIndexed { index, at -> if (index > 0 && at == past[index - 1]) (at + past[index + 1]) / 2 else at }
    }

    /** Each number belongs to the hole it is printed nearest, but the one at the finish, which has none. */
    val holes: List<Hole> = of("hole").map { it.at() }.let { holes ->
        val by = printed.filter { it.first != FINISH }.groupBy({ (_, at) -> holes.minBy { (it - at).length } }, { it.first })

        holes.map { Hole(it, by[it].orEmpty().distinct().sorted()) }
    }

    /** The last number passed so far [along] the line, or 0 for none. */
    fun passed(along: Double): Int = numbers.count { it <= along }

    /** What falling into [hole] scores, by its number for that far [along] the line, as a hole the line passes twice has two. */
    fun scored(hole: Hole, along: Double): Int = hole.numbers.minBy { abs(numbers[it - 1] - along) }
}
