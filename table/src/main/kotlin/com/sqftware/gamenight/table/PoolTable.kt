package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val INCH = 0.0254

/**
 * A pool table with the [balls] that are on it, as those of the World Pool-Billiard Association are eight feet long, seen with the end that is broken from at the
 * bottom. This is the [tick] of that number of the shot, in which its [hits] were heard.
 * Whoever shoots may put the cue ball down [inHand] anywhere up to there, if anywhere, and has to call one of [calls], if any. [hasLine] is whether it is
 * shown where the cue points, and [first] the only ball that may be hit first, where that is marked. Of what a finger strays from its line as it strikes, so many
 * hundredths send the shot astray, [strays].
 */
@Serializable
@SerialName("poolTable")
data class PoolTable(
    val balls: List<Ball>,
    override val tick: Int = 0,
    val hits: List<Hit> = emptyList(),
    val inHand: Reach? = null,
    val calls: List<Int> = emptyList(),
    override val hasLine: Boolean = true,
    val first: Int? = null,
    override val strays: Int = 100,
) : Piece, CueTable {
    /**
     * The ball of that [number], 0 for the cue ball, with its middle at [x] and [y], and [z] over where it is as it lies on the cloth, all in [FINE]s of a meter from
     * the middle of the table: to the right, up it as it is seen, and up. Since the last view it went from one of its [bends] to the next, straight between them.
     */
    @Serializable
    @SerialName("PoolBall")
    data class Ball(
        val number: Int,
        val x: Int,
        val y: Int,
        val z: Int = 0,
        override val turned: List<Int> = Spun.MADE,
        override val spin: List<Int> = Spun.STILL,
        val bends: List<Bend> = emptyList(),
    ) : Spun {
        /** In meters. */
        val at: Vector get() = Vector(x.toDouble() / FINE, y.toDouble() / FINE)
    }

    /** Where a ball met something so many milliseconds [after] the last view. */
    @Serializable
    @SerialName("PoolBend")
    data class Bend(val after: Int, val x: Int, val y: Int)

    /** Something met that is heard, so many milliseconds [after] the last view, and how [loud] from 1 to 100, by how hard it was. */
    @Serializable
    @SerialName("PoolHit")
    data class Hit(val on: On, val after: Int, val loud: Int)

    @Serializable
    @SerialName("PoolHitOn")
    enum class On {
        CUE,

        /** Of balls that lie against each other, as racked. */
        RACK,
        BALL,
        CUSHION,
        POCKET,
    }

    /** How far [up] the table the cue ball may be put down, in meters: short of the line that a break is shot from behind, or anywhere. */
    @Serializable
    @SerialName("PoolReach")
    enum class Reach(val up: Double) { BEHIND_LINE(HEAD_STRING - 0.001), ANYWHERE(LONG / 2 - BALL) }

    override val isInHand: Boolean get() = inHand != null

    private fun within(at: Vector, reach: Reach) = Vector(at.x.coerceIn(BALL - WIDE / 2, WIDE / 2 - BALL), at.y.coerceIn(BALL - LONG / 2, reach.up))

    private fun isClear(at: Vector, by: Double) = balls.none { it.number != 0 && (at - it.at).length < 2 * BALL + by }

    /** Whether the cue ball may be put down there, to as near as a [Ball] is told. */
    fun isFree(at: Vector): Boolean = inHand != null && (within(at, inHand) - at).length < 2.0 / FINE && isClear(at, 0.0)

    /** Clear of the other balls. */
    override fun holding(at: Vector): Vector {
        val held = within(at, inHand ?: return at)
        if (isClear(held, CLEAR)) return held

        // Around whatever it is over, ever farther out
        return (1..ROUNDS).firstNotNullOf { out ->
            (0 until WAYS).map { held + Vector(out * BALL / 4, 0.0).spun(2 * PI * it / WAYS) }.filter { within(it, inHand) == it && isClear(it, CLEAR) }.minByOrNull { (it - at).length }
        }
    }

    override fun sighted(cue: PoolCue): Pair<Vector, Int?> {
        val way = cue.way
        val met = balls.filter { it.number != 0 }.mapNotNull { ball -> meets(ball.at - cue.at, way, 2 * BALL)?.let { it to ball.number } }.minByOrNull { it.first }
        val cushion = toCushion(cue.at, way, short = BALL)

        return if (met != null && met.first <= cushion) cue.at + way * met.first to met.second else cue.at + way * cushion to null
    }

    /**
     * The ball and the pocket that a shot with [cue] calls: what its player named, and otherwise what is plain to see, the one it has to hit first, or else the one it
     * will or the only one there is to call, and the pocket that sends it nearest. Null where none is to be called, or none of those may be.
     */
    fun called(cue: PoolCue): Call? {
        if (calls.isEmpty()) return null
        val (ghost, met) = sighted(cue)
        val number = (listOf(cue.ball) + if (first == null) listOf(met, calls.singleOrNull()) else listOf(first)).firstOrNull { it in calls } ?: return null
        val ball = balls.firstOrNull { it.number == number } ?: return null
        val way = if (met == number) (ball.at - ghost).to(1.0) else cue.way
        val pocket = cue.pocket ?: Pocket.entries.maxBy { (it.mouth - ball.at).to(1.0) dot way }.ordinal

        return Call(number, Pocket.entries[pocket])
    }

    /** Once another ball is in its way, nothing that its player named before that is still called. */
    override fun turned(was: PoolCue, now: PoolCue): PoolCue =
        if (sighted(was).second == sighted(now).second) now else now.copy(ball = null, pocket = null)

    /** With what is called by then. */
    override fun struck(cue: PoolCue, fast: Int, astray: Double): PoolCue =
        called(cue).let { cue.shot(fast, astray).copy(ball = it?.ball, pocket = it?.pocket?.ordinal) }

    data class Call(val ball: Int, val pocket: Pocket)

    /** The ball that is marked on the table while a shot is aimed: what that [calls][call], or else the one it has to hit first. */
    fun marked(call: Call?): Ball? = balls.firstOrNull { it.number == (call?.ball ?: first) }

    /** A hole in the table, by where it is as it is seen: its middle, and how far around that it reaches, in meters. */
    enum class Pocket(val at: Vector, val radius: Double) {
        LOWER_LEFT(Vector(-CORNER_X, -CORNER_Y), CORNER_HOLE),
        LEFT(Vector(-SIDE_X, 0.0), SIDE_HOLE),
        UPPER_LEFT(Vector(-CORNER_X, CORNER_Y), CORNER_HOLE),
        UPPER_RIGHT(Vector(CORNER_X, CORNER_Y), CORNER_HOLE),
        RIGHT(Vector(SIDE_X, 0.0), SIDE_HOLE),
        LOWER_RIGHT(Vector(CORNER_X, -CORNER_Y), CORNER_HOLE);

        /** The middle of the way in between its cushions, which is what to aim for. */
        val mouth: Vector get() = if (at.y != 0.0) Vector(sign(at.x) * (WIDE / 2 - CORNER_MOUTH / 2 * DIAGONAL), sign(at.y) * (LONG / 2 - CORNER_MOUTH / 2 * DIAGONAL)) else Vector(sign(at.x) * WIDE / 2, 0.0)
    }

    companion object {
        /** As many as there are of a meter where a ball lies. */
        const val FINE = 10_000

        /** With the cue ball. */
        const val BALLS = 16

        // All in meters
        const val BALL = 1.125 * INCH

        /** From one cushion's nose to the other's. */
        const val WIDE = 46 * INCH
        const val LONG = 92 * INCH

        /** Where the line is that a break is shot from behind, and the spot that the front ball of the rack lies on. */
        const val HEAD_STRING = -LONG / 4
        const val FOOT_SPOT = LONG / 4

        /** How high the nose of a cushion is over the cloth, and how far it stands out from the rail. */
        const val NOSE = 0.635 * 2 * BALL
        const val DEEP = 2 * INCH

        /** From one tip of the cushions to the other across a pocket. */
        const val CORNER_MOUTH = 4.5625 * INCH
        const val SIDE_MOUTH = 5.0625 * INCH

        /** How far the sides of a pocket turn from the way of the cushion they end, in degrees. */
        const val CORNER_CUT = 38.0
        const val SIDE_CUT = 76.0

        private const val CORNER_HOLE = 2.4 * INCH
        private const val SIDE_HOLE = 2.3 * INCH

        /** How far the cloth goes on past the mouth of a pocket before its hole. */
        private const val CORNER_SHELF = 1.625 * INCH
        private const val SIDE_SHELF = 0.1875 * INCH

        /** As far to the side as up of something one long that goes at 45 degrees. */
        private const val DIAGONAL = 0.7071067811865476
        private const val CORNER_OUT = (CORNER_SHELF + CORNER_HOLE - CORNER_MOUTH / 2) * DIAGONAL
        private const val CORNER_X = WIDE / 2 + CORNER_OUT
        private const val CORNER_Y = LONG / 2 + CORNER_OUT
        private const val SIDE_X = WIDE / 2 + SIDE_SHELF + SIDE_HOLE

        /** How far the cue ball is put down from another at least, and how many ways and how far out a place for it is looked for. */
        private const val CLEAR = 0.0005
        private const val WAYS = 24
        private const val ROUNDS = 200

        /** How far it is from there to a cushion that [way], [short] of its nose by so much. */
        internal fun toCushion(from: Vector, way: Vector, short: Double): Double {
            fun until(at: Double, goes: Double, half: Double) = if (goes == 0.0) Double.MAX_VALUE else (half - short - at * sign(goes)) / abs(goes)

            return maxOf(minOf(until(from.x, way.x, WIDE / 2), until(from.y, way.y, LONG / 2)), 0.0)
        }

        fun fine(meters: Double): Int = (meters * FINE).roundToInt()

        /** All of the sizes that its pictures go by, as the shaders of a browser and of Android have them. */
        internal val sizes: String by lazy {
            val sizes = mapOf(
                "R" to BALL, "HALF_WIDE" to WIDE / 2, "HALF_LONG" to LONG / 2, "DEEP" to DEEP, "CORNER_MOUTH" to CORNER_MOUTH, "SIDE_MOUTH" to SIDE_MOUTH, "CORNER_X" to CORNER_X,
                "CORNER_Y" to CORNER_Y, "CORNER_HOLE" to CORNER_HOLE, "SIDE_X" to SIDE_X, "SIDE_HOLE" to SIDE_HOLE, "HEAD_STRING" to HEAD_STRING, "FOOT_SPOT" to FOOT_SPOT, "CUE" to PoolView.CUE,
            )
            val faces = mapOf("CORNER_FACE" to CORNER_CUT, "SIDE_FACE" to SIDE_CUT).mapValues { (_, degrees) -> (degrees * PI / 180).let { cos(it) to sin(it) } }

            sizes.entries.joinToString("") { (name, size) -> "const float $name = $size;\n" } +
                faces.entries.joinToString("") { (name, way) -> "const vec2 $name = vec2(${way.first}, ${way.second});\n" }
        }
    }
}
