package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A toy of molded plastic for two: a long base with a court at each end that slopes down from the middle to a tray, a lever on a pedestal
 * past each tray that flings a ball at the hoop over that court, and a cage of lattice over the inner half of each court, with the two hoops
 * back to back between them under a handle. A basket drops through the net, down a chute under the floor, and rolls out onto the other court.
 * Its [balls] lie where their middles are, in whole millimeters across from the middle, along toward the second seat's end, and up from the
 * table. [snaps], [hits], [bounces] and [baskets] count how often a lever has snapped up, a ball has been heard to hit plastic, as another
 * ball, a rim, a backboard, the cage or a wall, to bounce on a court or a tray, and to drop through a net.
 */
@Serializable
@SerialName("hoops")
data class Hoops(val balls: List<Ball>, val snaps: Int = 0, val hits: Int = 0, val bounces: Int = 0, val baskets: Int = 0) : Piece {
    @Serializable
    @SerialName("HoopsBall")
    data class Ball(val x: Int, val y: Int, val z: Int, val state: BallState = BallState.FREE)

    /** In the cup of a lever, loose in the toy, down a chute under the floor, where nobody sees it, or out on the table. */
    @Serializable
    @SerialName("HoopsBallState")
    enum class BallState { CUP, FREE, CHUTE, OUT }

    // As in tools/hothoops.html, which draws the toy, in millimeters; each end is the first's turned about the middle
    companion object {
        /** Half as wide and as long as the base, how high its side walls stand and how thick they are, and how high its end walls stand. */
        const val HALF_WIDE = 85
        const val HALF_LONG = 245
        const val WALL_HIGH = 64
        const val WALL = 8
        const val END_HIGH = 44

        /** How far from the middle each court ends and its tray begins, how high a court is there and at the middle, and how high a tray's floor is. */
        const val TRAY_END = 195
        const val COURT_LOW = 28
        const val COURT_HIGH = 46
        const val TRAY_LOW = 24

        /** Half as wide and as high as a pedestal, how far from the middle it ends, and how far and how high its lever's pivot is. */
        const val PEDESTAL_HALF = 42
        const val PEDESTAL_HIGH = 40
        const val PEDESTAL_END = 300
        const val HINGE = 278
        const val PIVOT_HIGH = 58

        /** A lever's blade, as long as from its pivot to its end, at rest so many degrees up from level and pressed all the way, as wide, and how far from its end its cup is. */
        const val BLADE = 92
        const val BLADE_REST = 16
        const val PRESSED = -6
        const val BLADE_WIDE = 28
        const val CUP_IN = 14

        /** How far a lever swivels either way, in degrees. */
        const val SWIVEL = 15

        /** A cage, from how far from the middle it starts to its top there and at the middle. */
        const val CAGE_FROM = 150
        const val CAGE_LOW = 205
        const val CAGE_HIGH = 238

        /** A hoop: how far from the middle and how high the middle of its rim is, the rim's radius, and how thick it is from its middle. */
        const val RIM_Y = 46
        const val RIM_Z = 140
        const val RIM = 30
        const val RIM_TUBE = 3

        /** A ball's radius. */
        const val BALL = 19

        private val rest = BLADE_REST * PI / 180

        /** How far a ball in a lever's cup is, at rest, from the pivot across the table and how high its middle is. */
        val CUP_OUT: Double = (BLADE - CUP_IN) * cos(rest)
        val CUP_HIGH: Double = PIVOT_HIGH + (BLADE - CUP_IN) * sin(rest) + BALL

        /** How high a cage's roof is so far [along], from where the cage starts to the middle. */
        fun roof(along: Double): Double = CAGE_LOW + (CAGE_HIGH - CAGE_LOW) * (CAGE_FROM - abs(along)) / CAGE_FROM

        /** How high the floor of the court or the tray is so far [along]. */
        fun floor(along: Double): Double = if (abs(along) > TRAY_END) TRAY_LOW.toDouble() else COURT_LOW + (COURT_HIGH - COURT_LOW) * (TRAY_END - abs(along)) / TRAY_END

        /** Which way along an [end]'s lever shoots: the first's toward the second's end, and the second's back. */
        fun ahead(end: Int): Int = if (end == 0) 1 else -1
    }
}
