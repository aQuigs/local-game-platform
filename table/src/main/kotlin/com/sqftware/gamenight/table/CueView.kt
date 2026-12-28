package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.exact.hypot
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** How a [PoolCue] is handled on either screen and what is shot with it looked at, whatever kind of [CueTable] it is used on: the page's as `cueing.js` has it, in meters. */
object CueView {
    /**
     * How what a cue strikes is looked at along the way of its shot, from so far [back] of it and [up] over the table toward a place so far [ahead] of it, with so many [degrees]
     * seen from top to bottom and what is looked at so far down the picture, [down], in its heights. All of that is moved [inward], by so much of the way to the middle of
     * the table.
     */
    @Serializable
    data class Sight(val back: Double, val up: Double, val ahead: Double, val degrees: Double, val down: Double, val inward: Double)

    /** How far a finger turns the cue as it crosses the whole picture fast, in radians, how fast that is, in widths of it a second, and how much less a slow one turns it. */
    const val TURNS = 0.9
    const val FAST = 1.2
    const val FINELY = 0.15

    /** How near what it strikes, at least, a finger is taken to be that turns the cue about that as seen from above, in meters. */
    const val ARM = 0.25

    /** How much farther than it lies the cue can be drawn back. */
    const val DRAWS = 0.30

    /** Once a shot has gone on for so many ticks, the cue is drawn away by so much in each. */
    const val LEAVES = 3
    const val LEAVING = 0.2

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
     * down. So a thumb, which goes in a bow, is straight as long as it comes back the way it went. Only so much of it counts as [strays] has it, in hundredths.
     */
    fun off(began: Vector, back: Vector, now: Vector, strays: Int): Double {
        val pushed = ((back.y - now.y) / maxOf(back.y - began.y, 1.0)).coerceIn(0.0, 1.0)

        return (now.x - back.x - (began.x - back.x) * pushed) * strays / 100
    }

    /**
     * How fast the cue strikes for a finger that pushes it so [fast], in dp a second, and is [now] so many dp down, from where it [began] and drew the cue [back] to. Null
     * if that is no stroke.
     */
    fun stroke(began: Double, back: Double, now: Double, fast: Double): Int? =
        (fast * BY_FINGER).roundToInt().coerceAtMost(PoolCue.FASTEST).takeIf { back - maxOf(began, now) >= BACKSWING && it >= PoolCue.SLOWEST }

    /** How much of its way a finger turns the cue that goes so [fast], in widths of the picture a second. */
    fun finely(fast: Double): Double = FINELY + (1 - FINELY) * (fast / FAST).coerceIn(0.0, 1.0)

    /** How far a finger that goes from there to there turns the cue about what it strikes, which lies [at] a place, in radians clockwise, as seen from above. */
    fun swept(at: Vector, from: Vector, to: Vector): Double {
        val (was, now) = from - at to to - at
        val near = maxOf(was.length, now.length, 1e-6)

        return atan2(now cross was, was dot now).let { if (it > PI / 2 || it < -PI / 2) 0.0 else it } * minOf(near / ARM, 1.0)
    }

    /** Which way the butt of a cue is from its tip that goes that [way] and slopes so many meters up for each along the table, one long. */
    internal fun butt(way: Vector, slope: Double): Vector3 = hypot(1.0, slope).let { Vector3(-way.x / it, -way.y / it, slope / it) }
}
