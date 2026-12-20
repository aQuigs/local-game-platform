package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A toy of molded plastic for two: a long base with a court at each end that slopes down from the middle to a tray, a lever on a pedestal
 * past each tray that flings a ball at the hoop over that court, and a cage of lattice over most of each court, open toward its
 * player, with the two hoops back to back between them under a handle. A basket drops through the net, a funnel, down a chute under the floor,
 * and rolls out onto the other court.
 * Its [balls] lie where their middles are, in whole millimeters across from the middle, along toward the second seat's end, and up from the
 * table, each turned from how it was molded as a unit quaternion's w, x, y and z say, in [TURNED]s, and spinning about the way its spin points,
 * in [SPIN]s of a radian a second. [snaps] count how often each end's lever has snapped up, and [hits] what a ball has been heard to hit. It
 * [isRolling] while a ball is down a chute, or rolling out from one until it lies in its tray.
 */
@Serializable
@SerialName("hoops")
data class Hoops(val balls: List<Ball>, val snaps: List<Int> = listOf(0, 0), val hits: Hits = Hits(), val isRolling: Boolean = false) : Piece {
    @Serializable
    @SerialName("HoopsBall")
    data class Ball(val x: Int, val y: Int, val z: Int, val state: BallState = BallState.FREE, val turned: List<Int> = listOf(TURNED, 0, 0, 0), val spin: List<Int> = listOf(0, 0, 0))

    /** In the cup of a lever, in a hand putting it in one, loose in the toy, on the table or in a hand otherwise, or through a hoop, sinking down its funnel and then down a chute under the floor, where nobody sees it. */
    @Serializable
    @SerialName("HoopsBallState")
    enum class BallState { CUP, LOADING, FREE, CHUTE }

    /** How often a ball has been heard to hit a [rim], or knock into its funnel as it drops through, the [cage] or a backboard, a [court] as it lands, and, rolling out from a chute, the [tray] it comes to. */
    @Serializable
    @SerialName("HoopsHits")
    data class Hits(val rim: Int = 0, val cage: Int = 0, val court: Int = 0, val tray: Int = 0) {
        operator fun plus(other: Hits) = Hits(rim + other.rim, cage + other.cage, court + other.court, tray + other.tray)
    }

    // As in tools/hothoops.html, which draws the toy, in millimeters; each end is the first's turned about the middle
    companion object {
        /** Half as wide and as long as the base, how high its side walls stand and how thick they are, and how high its end walls stand. */
        const val HALF_WIDE = 85
        const val HALF_LONG = 245
        const val WALL_HIGH = 64
        const val WALL = 8
        const val END_HIGH = 44

        /** How far from the middle each court ends and its tray begins, and how high the floor is at the middle and at the end wall, sloping evenly between. */
        const val TRAY_END = 160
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

        /** A cage, from its open end, how far from the middle, to the middle of the top bar there and its roof's top at the middle. */
        const val CAGE_FROM = 115
        const val CAGE_LOW = 253
        const val CAGE_HIGH = 280

        /** A hoop: how far from the middle and how high the middle of its rim, the lip of a funnel of net, is, the rim's radius, and how thick it is from its middle. */
        const val RIM_Y = 55
        const val RIM_Z = 175
        const val RIM = 30
        const val RIM_TUBE = 2

        /** How wide its funnel is at its foot, from the middle, and how far it reaches down from the rim to the elbow under it. */
        const val NET_FOOT = 21
        const val NET_DOWN = 50

        /** A ball's radius, and how many parts of one a ball's turn is told in, and of a radian a second its spin. */
        const val BALL = 19
        const val TURNED = 1000
        const val SPIN = 10

        private val rest = BLADE_REST * PI / 180

        /** How far a ball in a lever's cup is, at rest, from the pivot across the table and how high its middle is. */
        val CUP_OUT: Double = (BLADE - CUP_IN) * cos(rest)
        val CUP_HIGH: Double = PIVOT_HIGH + (BLADE - CUP_IN) * sin(rest) + BALL

        /** How high a cage's roof is so far [along], from where the cage starts to the middle. */
        fun roof(along: Double): Double = CAGE_LOW + (CAGE_HIGH - CAGE_LOW) * (CAGE_FROM - abs(along)) / CAGE_FROM

        /** How high the floor of the court or the tray is so far [along]. */
        fun floor(along: Double): Double = TRAY_LOW + (COURT_HIGH - TRAY_LOW) * (HALF_LONG - WALL - abs(along)) / (HALF_LONG - WALL)

        /** Which way along an [end]'s lever shoots: the first's toward the second's end, and the second's back. */
        fun ahead(end: Int): Int = if (end == 0) 1 else -1
    }
}
