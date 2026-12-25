package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** How a [PoolTable] is seen and a [PoolCue] handled on either screen, the page's as `pooling.js` has it, in meters from the middle of the table as it has them. */
object PoolView {
    /**
     * How a cue ball is looked at along the way of its shot, from so far [back] of it and [up] over the cloth toward a place so far [ahead] of it, with so many [degrees]
     * seen from top to bottom and what is looked at so far down the picture, [down], in its heights. All of that is moved [inward], by so much of the way to the middle of
     * the table.
     */
    @Serializable
    data class Sight(val back: Double, val up: Double, val ahead: Double, val degrees: Double, val down: Double, val inward: Double)

    /** From behind the cue, and as whoever shot stands up to see where the balls go, which is all over the table however near a side of it they stood. */
    val AIMING = Sight(back = 0.66, up = 0.5, ahead = 0.35, degrees = 62.0, down = 0.36, inward = 0.0)
    val WATCHING = Sight(back = 1.25, up = 1.15, ahead = 0.8, degrees = 62.0, down = 0.4, inward = 0.5)

    /** From how high the whole table is looked down on, and half of how wide and how long what is then to be seen of it is. */
    const val ABOVE = 5.2
    const val HALF_WIDE = 0.735
    const val HALF_LONG = 1.325

    /** How far a finger turns the cue as it crosses the whole picture fast, in radians, how fast that is, in widths of it a second, and how much less a slow one turns it. */
    const val TURNS = 0.9
    const val FAST = 1.2
    const val FINELY = 0.15

    /** How near the cue ball, at least, a finger is taken to be that turns the cue about it as seen from above, in meters. */
    const val ARM = 0.25

    /** How far from the cue ball the tip is before the cue is drawn back, and how much farther it then can be. */
    const val GAP = 0.012
    const val DRAWS = 0.30

    /** How much the cue slopes at the least and at the most, in meters up for each along the table, and how high its middle is over the nose of a cushion and how far from a ball's, at least. */
    const val SLOPE = 0.05
    const val STEEPEST = 0.55
    const val CLEARS = 0.06
    const val BESIDE = PoolTable.BALL + 0.011

    /** How far behind the cue ball the cue still goes over others, in meters. */
    const val REACHES = 1.4

    /** Once the balls have rolled for so many ticks, the cue is drawn away by so much in each. */
    const val LEAVES = 3
    const val LEAVING = 0.2

    /** How much of the face of the cue ball the circle takes that a tip can strike it in, drawn larger than it is for a finger to put one there, and how near the middle one is put on it. */
    const val FACE = 0.8
    const val MIDDLE = 45

    /** How much of its height the cue that a finger draws back can go down. */
    const val TRAVELS = 0.75

    /**
     * How far the cue goes for each dp of a finger that pushes it, in millimeters, and how far off its aim it strikes for each that the finger is off its line by then, in
     * radians: little, as a hand on a cue is steadier than a finger on glass.
     */
    const val BY_FINGER = 1.8
    const val ASTRAY = 0.00035

    /** How many dp a finger draws the cue back, at least, and pushes it on again, for that to be a stroke: one that lifts slips a few. */
    const val BACKSWING = 12.0

    /**
     * How far to the right a finger that is [now] there is of the line it drew the cue [back] along, from where it [began], as it pushes it on, all in dp, to the right and
     * down. So a thumb, which goes in a bow, is straight as long as it comes back the way it went.
     */
    fun off(began: Vector, back: Vector, now: Vector): Double {
        val pushed = ((back.y - now.y) / maxOf(back.y - began.y, 1.0)).coerceIn(0.0, 1.0)

        return now.x - back.x - (began.x - back.x) * pushed
    }

    /**
     * How fast the cue strikes for a finger that pushes it so [fast], in dp a second, and is [now] so many dp down, from where it [began] and drew the cue [back] to. Null
     * if that is no stroke.
     */
    fun stroke(began: Double, back: Double, now: Double, fast: Double): Int? =
        (fast * BY_FINGER).roundToInt().coerceAtMost(PoolCue.FASTEST).takeIf { back - maxOf(began, now) >= BACKSWING && it >= PoolCue.SLOWEST }

    /** Where the tip is put on the face of the cue ball by a finger so far to the right of its middle and down from it, in shares of as far as it may be: how far aside and above. */
    fun tipAt(x: Double, y: Double): Pair<Int, Int> {
        val far = hypot(x, y) * PoolCue.FARTHEST
        val by = if (far < MIDDLE) 0.0 else minOf(PoolCue.FARTHEST.toDouble(), PoolCue.FARTHEST * PoolCue.FARTHEST / far)

        return (x * by).roundToInt() to (-y * by).roundToInt()
    }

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
        val long = hypot(1.0, slope)
        val butt = Vector3(-way.x / long, -way.y / long, slope / long)
        val touches = Vector3(way.y * aside, -way.x * aside, above) * PoolTable.BALL
        val deep = PoolTable.BALL * sqrt(1 - aside * aside - above * above)

        return Vector3(from.x, from.y, PoolTable.BALL) + touches + butt * (deep + GAP + by) to butt
    }

    /** How much of its way a finger turns the cue that goes so [fast], in widths of the picture a second. */
    fun finely(fast: Double): Double = FINELY + (1 - FINELY) * (fast / FAST).coerceIn(0.0, 1.0)

    /** How far a finger that goes from there to there turns the cue about a cue ball that lies at [ball], in radians clockwise, as seen from above. */
    fun swept(ball: Vector, from: Vector, to: Vector): Double {
        val (was, now) = from - ball to to - ball
        val near = maxOf(was.length, now.length, 1e-6)

        return atan2(now cross was, was dot now).let { if (it > PI / 2 || it < -PI / 2) 0.0 else it } * minOf(near / ARM, 1.0)
    }
}
