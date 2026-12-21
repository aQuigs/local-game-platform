package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A desk between two players, and the [ball] that the one at its [near] edge flicks across it, or where there [isGoal], up through the
 * fingers that the other holds up behind the far edge. A fingertip holds it upright until it is kicked, which tips it.
 */
@Serializable
@SerialName("desk")
data class Desk(val near: Seat, val ball: Football, val isGoal: Boolean = false) : Piece {
    /**
     * A sheet of paper folded into a flat triangle. Its middle is to the right of the middle of the near edge, away from that and up from the desk, in
     * tenths of a millimeter. It is [turned] counterclockwise as seen from above, and [tipped] over away from that edge and [rolled] over to the right, in degrees.
     */
    @Serializable
    data class Football(val x: Int, val y: Int, val z: Int = 0, val turned: Int = 0, val tipped: Int = 0, val rolled: Int = 0) {
        /** Whether it lies flat on the desk, with its middle no higher than it is thick. */
        val isFlat: Boolean get() = z in 0..(THICK * 10_000).toInt()
    }

    companion object {
        // All in meters
        const val WIDE = 0.5
        const val LONG = 0.8

        /** How far away the fingers are that make the goal. */
        const val GOAL = LONG + 0.012

        /** Of either short side of the ball, which are at a right angle, and how thick it is. */
        const val LEG = 0.056
        const val THICK = 0.0065

        /** Around the ball about its middle, its two sharp points a little blunt. */
        val outline: List<Pair<Double, Double>> = listOf(0.0 to 0.0, 0.93 to 0.0, 0.93 to 0.07, 0.07 to 0.93, 0.0 to 0.93).map { (x, y) -> (x - 1 / 3.0) * LEG to (y - 1 / 3.0) * LEG }
    }
}
