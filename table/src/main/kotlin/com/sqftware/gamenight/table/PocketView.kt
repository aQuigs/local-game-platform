package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlin.math.hypot

/** How a [PocketBoard] is seen and its cue lies on either screen, as [PoolView] has it for a pool table. */
object PocketView {
    /** From behind the cue. */
    val AIMING = PoolView.Sight(back = 0.40, up = 0.52, ahead = 0.20, degrees = 61.0, down = 0.42, inward = 0.0)

    /** All of the board, from the side that it was shot from. */
    val WATCHING = PoolView.Sight(back = 0.62, up = 1.30, ahead = 0.0, degrees = 61.0, down = 0.44, inward = 1.0)

    /** From how high the whole board is looked down on, and half of how much is then to be seen each way. */
    const val ABOVE = 2.6
    const val HALF = PocketBoard.INNER + PocketBoard.FRAME + 0.006

    /** How high the cue's tip is and how far from what it strikes, how much it slopes, in meters up for each along the board, and how high its middle is over what it lies across, as far to a side of it as [THICK]. */
    const val TIP = 0.0062
    const val GAP = 0.004
    const val SLOPE = 0.20
    const val STEEPEST = 0.55
    const val THICK = 0.0065
    const val OVER_FRAME = 0.030
    const val OVER_RINGS = PocketBoard.TALL + THICK + 0.002

    /** As [PoolView.stick], over the frame and those of the [rings] that are behind the cue ring. */
    fun stick(rings: List<PocketBoard.Ring>, cue: PoolCue, by: Double): Pair<Vector3, Vector3> {
        val (from, way) = cue.at to cue.way
        val over = rings.filter { it.number != 0 && !it.isSunk }.maxOfOrNull { ring ->
            val off = from - ring.at
            val behind = off dot way

            if (behind <= 0 || abs(off cross way) > PocketBoard.RING + THICK) 0.0 else (OVER_RINGS - TIP) / behind
        } ?: 0.0
        val slope = maxOf((OVER_FRAME - TIP) / maxOf(PocketBoard.toFrame(from, way * -1.0, short = 0.0), PocketBoard.CUE_RING), over).coerceIn(SLOPE, STEEPEST)
        val long = hypot(1.0, slope)
        val butt = Vector3(-way.x / long, -way.y / long, slope / long)

        return Vector3(from.x - way.x * PocketBoard.CUE_RING, from.y - way.y * PocketBoard.CUE_RING, TIP) + butt * (GAP + by) to butt
    }
}
