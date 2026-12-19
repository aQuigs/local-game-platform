package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/**
 * A long board of molded plastic, seen from its near end: two alleys side by side with a low rib between them, two rubber
 * cushions stretched in a V across the far end, a foul line across the right alley, lines across the left one that are worth what is printed
 * on them, and a pit sunk at the near end of the left one. [pucks] lie on it, [inHand] are yet to be played, the first of them next, and the
 * [slides] on its left wall and its right point at a score each. [clacks], [knocks] and [drops] count how often pucks have been heard to hit each
 * other, a wall or the rib, and to drop into the pit, and [bumps] how often they hit a cushion, which older apps heard and nothing counts now.
 */
@Serializable
@SerialName("alley")
data class Alley(
    val pucks: List<Puck>,
    val inHand: List<Dye> = emptyList(),
    val slides: List<Int> = emptyList(),
    val clacks: Int = 0,
    val bumps: Int = 0,
    val knocks: Int = 0,
    val drops: Int = 0,
) : Piece {
    /** A puck of [dye], a plastic ring that rides on a steel ball, whose middle is so far across from the rib and along from the near wall, in tenths of a millimeter. */
    @Serializable
    @SerialName("AlleyPuck")
    data class Puck(val dye: Dye, val x: Int, val y: Int) {
        val isInPit: Boolean get() = x < 0 && y < PIT * FINE
    }

    companion object {
        // All in meters
        /** Inside its walls, and from its near wall to where the cushions start at either wall and to where they meet in the middle. */
        const val WIDE = 0.245
        const val LONG = 0.686
        const val TIP = LONG + WIDE / 2

        /** Half as thick as the rib, which runs from the near wall to as far as the walls. */
        const val RIB = 0.003

        /** How far the pit and the foul line, which is level with the last of the lines printed on the left alley, lie from the near wall. */
        const val PIT = 0.066
        const val FOUL = 0.262

        /** Across a puck, from its middle. */
        const val PUCK = 0.0135

        /** How far behind its cushion each plate at the far end stands, and how far up the alleys the plates meet the side walls, the cushions running at 45 degrees. */
        const val PLATE = 0.018
        val BACK = LONG + PLATE * sqrt(2.0)

        /** As many as there are of a meter where a puck lies. */
        const val FINE = 10_000

        /** What a slide counts up to. */
        const val MOST = 500

        fun isInPit(at: Vector) = at.x < 0 && at.y < PIT

        /**
         * Where a push let go [from] so far along the foul line and [behind] so far short of it starts: so many thousandths of the way from the rib to
         * the right wall, and from the foul line back to the near wall, as far as a puck may lie.
         */
        fun letGo(from: Int, behind: Int = 0): Vector =
            Vector(RIB + PUCK + (WIDE / 2 - RIB - 2 * PUCK) * from / (Move.Shoot.ALONG - 1), FOUL - (FOUL - PUCK) * behind / (Move.Shoot.ALONG - 1))
    }
}
