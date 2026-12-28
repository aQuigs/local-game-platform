package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.bare
import kotlin.math.roundToInt

private const val REACH = 4

internal val Hex.isOnBoard: Boolean get() = distance <= REACH

/** Row by row from the top, as each [Start] lists them. */
internal val holes: List<Hex> = (-REACH..REACH).flatMap { down -> (-REACH..REACH).map { Hex(it, down) } }.filter { it.isOnBoard }

internal val holeOf: Map<PileId, Hex> = holes.associateBy { it.pile }

internal const val SIDES = 6

/** How many marbles each gutter holds. */
internal const val PLACES = 4

private val print = PrintedBoard.ABALONE

private val middle = Vector(print.columns / 2.0, print.rows / 2.0)

/** The middle of a hole on [print], in its cells from its far left corner, at a step of 8 cells along its row and 7 down to the next, which are nearly as far. */
private val Hex.spot get() = middle + Vector(4.0 * across, 7.0 * down)

/** As wide as the next row is far, so that marbles in rows above each other are each in a place of their own. */
private const val MARBLE = 7

/** How far beyond the outer holes a gutter runs. */
private const val GUTTER = 10.3

private val Vector.cell get() = bare((x - MARBLE / 2.0).roundToInt(), (y - MARBLE / 2.0).roundToInt(), MARBLE, MARBLE)

internal val Hex.cell: PilePlace.Cell get() = spot.cell

/** Each side, by the corner holes it runs between, counterclockwise. Turning the board one sixth brings each to where the next was. */
private val sides = (0..SIDES).map { Hex(REACH, 0).turned(it).spot }.zipWithNext()

private val outward = sides.map { (from, to) -> (to - from).turned(1).to(1.0) }

/** The places of the gutter along each side, from its first corner to the next. */
internal val gutterCells: List<List<PilePlace.Cell>> = sides.mapIndexed { side, (from, to) ->
    val step = (to - from) * (1.0 / REACH)

    (0 until PLACES).map { place -> ((from + to) * 0.5 + outward[side] * GUTTER + step * (place - (PLACES - 1) / 2.0)).cell }
}

/** The side that is nearest to whoever sees the board unturned. */
internal const val NEAR_SIDE = 4

/** The side that a marble goes off over, on its way to [off]: the one it is farthest beyond. */
internal fun sideOf(off: Hex): Int = (0 until SIDES).maxBy { outward[it] dot (off.spot - middle) }

/** Every side, from [sideOf] it on, by how far around the board it is from there. */
internal fun sidesNear(off: Hex): List<Int> = sideOf(off).let { over -> (0 until SIDES).sortedBy { minOf((it - over).mod(SIDES), (over - it).mod(SIDES)) } }
