package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A pool cue in the hands of the player at [seat], whose own screen moves it. */
@Serializable
@SerialName("poolCue")
data class PoolCue(
    val seat: Seat,

    /** Which way it points, in thousandths of a degree clockwise from the top of the table. */
    val toward: Int = 0,

    /** How far it is drawn back, in thousandths of all the way, or was last seen to be as it struck. */
    val drawn: Int = 0,

    /** Where on the cue ball its tip is, to the right of the middle and over it, in thousandths of that ball's radius. */
    val aside: Int = 0,
    val above: Int = 0,

    /** Where the cue ball is, or was once it is struck, as a [PoolTable] tells it. */
    val x: Int = 0,
    val y: Int = 0,

    /** What its player has named to call, where not what is plain to see. */
    val ball: Int? = null,
    val pocket: Int? = null,

    /** How fast it went as it struck, in millimeters a second, or 0 until then. It is then told as it was, with all that was called, until the balls it set rolling lie still. */
    val fast: Int = 0,
) : Piece {
    val isStruck: Boolean get() = fast > 0

    val at: Vector get() = Vector(x.toDouble() / PoolTable.FINE, y.toDouble() / PoolTable.FINE)

    /** Which way it points, one long. */
    val way: Vector get() = (toward * PI / HALF_TURN).let { Vector(sin(it), cos(it)) }

    /** With the cue ball put down there. */
    fun with(at: Vector): PoolCue = copy(x = PoolTable.fine(at.x), y = PoolTable.fine(at.y))

    /** Where its tip is on the cue ball, to the right of the middle and over it, in shares of as far as it may be. */
    val tip: Vector get() = Vector(aside.toDouble() / FARTHEST, above.toDouble() / FARTHEST)

    /** To go from one place to another. */
    fun sent(from: Vector, to: Vector): PoolCue = with(from).copy(toward = toward(atan2(to.x - from.x, to.y - from.y)))

    /** As it strikes so [fast], so many radians clockwise [astray] of where it was aimed. */
    fun shot(fast: Int, astray: Double): PoolCue = copy(fast = fast, toward = toward(toward * PI / HALF_TURN + astray))

    /** With its tip put there. */
    fun tipped(at: Vector): PoolCue = copy(aside = (at.x * FARTHEST).roundToInt(), above = (at.y * FARTHEST).roundToInt())

    /** Whether a hand can hold a cue so. */
    val isHeldRight: Boolean
        get() = toward in 0 until 2 * HALF_TURN && drawn in 0..ALL && hypot(aside.toDouble(), above.toDouble()) <= FARTHEST + 1 &&
            (pocket == null || pocket in PoolTable.Pocket.entries.indices) && (fast == 0 || fast in SLOWEST..FASTEST)

    companion object {
        const val HALF_TURN = 180_000
        const val ALL = 1000

        /** How far from the middle of the ball a tip may strike before it slips off. */
        const val FARTHEST = 500

        /** The [fast] of a touch that barely moves the cue ball, below which it is no shot, and of the hardest break. */
        const val SLOWEST = 200
        const val FASTEST = 6800

        /** The [toward] of an angle in radians clockwise from the top. */
        fun toward(radians: Double): Int = (radians / PI * HALF_TURN).roundToInt().mod(2 * HALF_TURN)
    }
}
