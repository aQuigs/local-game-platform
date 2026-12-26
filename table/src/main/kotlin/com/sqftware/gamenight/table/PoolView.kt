package com.sqftware.gamenight.table

import kotlin.math.sqrt

/** How a [PoolTable] is seen and its cue lies on either screen, the page's as `pooling.js` has it, in meters from the middle of the table as it has them. */
object PoolView {
    /** From behind the cue, and as whoever shot stands up to see where the balls go, which is all over the table however near a side of it they stood. */
    val AIMING = CueView.Sight(back = 0.66, up = 0.5, ahead = 0.35, degrees = 62.0, down = 0.36, inward = 0.0)
    val WATCHING = CueView.Sight(back = 1.25, up = 1.15, ahead = 0.8, degrees = 62.0, down = 0.4, inward = 0.5)

    /** From how high the whole table is looked down on, and half of how wide and how long what is then to be seen of it is. */
    const val ABOVE = 5.2
    const val HALF_WIDE = 0.735
    const val HALF_LONG = 1.325

    /** How long the cue is as it is drawn, and how far from the cue ball its tip is before it is drawn back. */
    const val CUE = 1.47
    const val GAP = 0.012

    /** How much the cue slopes at the least and at the most, in meters up for each along the table, and how high its middle is over the nose of a cushion and how far from a ball's, at least. */
    const val SLOPE = 0.05
    const val STEEPEST = 0.55
    const val CLEARS = 0.06
    const val BESIDE = PoolTable.BALL + 0.011

    /** How far behind the cue ball the cue still goes over others, in meters. */
    const val REACHES = 1.4

    /** How much of the face of the cue ball the circle takes that a tip can strike it in, drawn larger than it is, and how much of a finger's way the tip goes on it, to be put there finely. */
    const val FACE = 0.8
    const val SLIDES = 0.4

    /** Where the tip that was [at] a place on the face of the cue ball is once a finger has gone [by] so much, to the right of the middle and over it, in shares of as far as it may be. */
    fun slid(at: Vector, by: Vector): Vector = (at + by * SLIDES).let { if (it.length > 1) it.to(1.0) else it }

    /** Where the tip of the [cue] is, held over those of the [balls] that are behind the cue ball and drawn back [by] so many meters, and which way its butt is from there, one long. */
    fun stick(balls: List<PoolTable.Ball>, cue: PoolCue, by: Double): Pair<Vector3, Vector3> {
        val (from, way) = cue.at to cue.way
        val (aside, above) = cue.aside / 1000.0 to cue.above / 1000.0
        val high = PoolTable.BALL * (1 + above)
        val over = balls.filter { it.number != 0 }.maxOfOrNull { ball ->
            val off = from - ball.at
            val (behind, across) = off dot way to (off cross way) + PoolTable.BALL * aside

            if (behind <= 0 || behind > REACHES || across > BESIDE || across < -BESIDE) 0.0 else (PoolTable.BALL + sqrt(BESIDE * BESIDE - across * across) - high) / behind
        } ?: 0.0
        val slope = maxOf((CLEARS - high) / maxOf(PoolTable.toCushion(from, way * -1.0, short = 0.0), PoolTable.BALL), over).coerceIn(SLOPE, STEEPEST)
        val butt = CueView.butt(way, slope)
        val touches = Vector3(way.y * aside, -way.x * aside, above) * PoolTable.BALL
        val deep = PoolTable.BALL * sqrt(1 - aside * aside - above * above)

        return Vector3(from.x, from.y, PoolTable.BALL) + touches + butt * (deep + GAP + by) to butt
    }
}
