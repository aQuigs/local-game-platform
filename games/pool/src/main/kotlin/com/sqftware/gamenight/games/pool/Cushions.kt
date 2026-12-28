package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Vector
import kotlin.math.PI
import kotlin.math.sqrt

/** An edge of a cushion as it is seen from above, with the table to the left of its way from one end [to] the other. */
internal class Edge(val from: Vector, val to: Vector) {
    val long = (to - from).length
    val way = (to - from).to(1.0)
    val out = Vector(way.y, -way.x)

    /** An edge runs the other way with the table to its left. */
    fun mirrored(x: Double, y: Double) = Edge(Vector(to.x * x, to.y * y), Vector(from.x * x, from.y * y))
}

/** All of them: along the rails, and into the pockets. */
internal val Edges: List<Edge> = run {
    fun into(degrees: Double) = (degrees * PI / 180).let { Vector(cos(it), sin(it)) * (PoolTable.DEEP / sin(it)) }
    val (toCorner, toSide) = into(PoolTable.CORNER_CUT) to into(PoolTable.SIDE_CUT)
    val corner = PoolTable.CORNER_MOUTH / sqrt(2.0)
    // The upper right quarter: half the cushion at the top, and the one on the right above the side pocket
    val top = Vector(PoolTable.WIDE / 2 - corner, PoolTable.LONG / 2)
    val right = Vector(PoolTable.WIDE / 2, PoolTable.LONG / 2 - corner)
    val side = Vector(PoolTable.WIDE / 2, PoolTable.SIDE_MOUTH / 2)
    val quarter = listOf(
        Edge(side + Vector(toSide.y, -toSide.x), side),
        Edge(side, right),
        Edge(right, right + Vector(toCorner.y, toCorner.x)),
        Edge(top + toCorner, top),
        Edge(top, Vector(0.0, PoolTable.LONG / 2)),
    )
    val upper = quarter + quarter.map { it.mirrored(-1.0, 1.0) }

    upper + upper.map { it.mirrored(1.0, -1.0) }
}

/** The tips of the cushions beside the pockets, where one edge ends and another begins. */
internal val Tips: Set<Vector> = Edges.map { it.from }.intersect(Edges.map { it.to }.toSet())
