package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A square wooden board with a pocket in each corner and the flat [rings] that slide on it, sized as the classic Swedish ones are, seen with the first of its sides at the
 * bottom. This is the [tick] of that number of the shot, in which its [hits] were heard. At its [sides], clockwise, sit those seats, of these [teams]. Whoever shoots may put the
 * cue ring down on the line of one of the sides [from], if any, and shoot it no farther than so many thousandths of a degree from straight ahead, [widest].
 * [hasLine] is whether it is shown where the cue points, and [strays] as a [PoolTable] has it.
 */
@Serializable
@SerialName("pocketBoard")
data class PocketBoard(
    val rings: List<Ring>,
    val sides: List<Seat?>,
    val teams: List<List<Seat>>,
    override val tick: Int = 0,
    val hits: List<Hit> = emptyList(),
    val from: List<Int> = emptyList(),
    val widest: Int = WIDEST,
    override val hasLine: Boolean = true,
    override val strays: Int = 100,
) : Piece, CueTable {
    /**
     * The ring of that [number], 0 for the cue ring, of a [team], with its middle at [x] and [y], and [z] over the board, all in [FINE]s of a meter from the middle of that:
     * to the right, up it as it is seen, and up. Since the last view it went from one of its [bends] to the next, straight between them. It turns unseen.
     */
    @Serializable
    @SerialName("PocketRing")
    data class Ring(val number: Int, val team: Int?, val x: Int, val y: Int, val z: Int = 0, val bends: List<PoolTable.Bend> = emptyList()) {
        /** In meters. */
        val at: Vector get() = Vector(x.toDouble() / FINE, y.toDouble() / FINE)

        /** One that only tips on its way over a pocket is not. */
        val isSunk: Boolean get() = z <= -fine(LIP)
    }

    /** Something met that is heard, as a [PoolTable.Hit]. */
    @Serializable
    @SerialName("PocketHit")
    data class Hit(val on: On, val after: Int, val loud: Int)

    @Serializable
    @SerialName("PocketHitOn")
    enum class On { CUE, RING, RIM, POCKET }

    /** How many rings of a [team] have yet to be sunk. */
    fun left(team: Int): Int = rings.count { it.team == team && !it.isSunk }

    private val lying get() = rings.filter { it.number != 0 && !it.isSunk }

    override val isInHand: Boolean get() = from.isNotEmpty()

    /** Whose of its [sides] the line is, of those that the cue ring may be put down on if any, that is nearest [at]. */
    fun side(at: Vector): Int = from.ifEmpty { sides.indices }.minBy { side -> (at - onLine(side, 0.0)).let { off -> abs(off dot ahead(side)) + maxOf(abs(off dot aside(side)) - ASIDE, 0.0) } }

    /** Whether the cue ring may be put down there, to as near as a [Ring] is told. */
    fun isFree(at: Vector): Boolean = isInHand && (holding(at) - at).length < 2.0 / FINE

    /** On a line that it is shot from, clear of the corners and the other rings. */
    override fun holding(at: Vector): Vector {
        if (!isInHand) return at
        val side = side(at)
        val along = (at - onLine(side, 0.0)) dot aside(side)
        // Each ring near the line keeps so much of it for itself
        val taken = lying.mapNotNull { ring ->
            val off = ring.at - onLine(side, 0.0)
            val far = off dot ahead(side)
            val near = CUE_RING + RING + CLEAR

            if (abs(far) >= near) null else (off dot aside(side)).let { it - sqrt(near * near - far * far) to it + sqrt(near * near - far * far) }
        }
        val wanted = along.coerceIn(-ASIDE, ASIDE)
        val free = (taken.flatMap { it.toList() } + wanted).filter { place -> abs(place) <= ASIDE && taken.none { (start, end) -> place > start + ROUNDS && place < end - ROUNDS } }

        return onLine(side, free.minByOrNull { abs(it - along) } ?: wanted)
    }

    /** Forward from the line it is held at. */
    override fun turned(was: PoolCue, now: PoolCue): PoolCue {
        if (!isInHand) return now
        val straight = side(now.at) * QUARTER
        val off = (now.toward - straight + PoolCue.HALF_TURN).mod(2 * PoolCue.HALF_TURN) - PoolCue.HALF_TURN

        return now.copy(toward = (straight + off.coerceIn(-widest, widest)).mod(2 * PoolCue.HALF_TURN))
    }

    /** Whether the [cue] is held as it may be. */
    fun isHeldRight(cue: PoolCue): Boolean = cue.isHeldRight && isFree(cue.at) && turned(cue, cue) == cue

    override fun struck(cue: PoolCue, fast: Int, astray: Double): PoolCue = turned(cue, cue.copy(fast = fast, toward = PoolCue.toward(cue.toward * PI / PoolCue.HALF_TURN + astray)))

    /** Where something there is seen in the far side of the board from a line that the cue ring lies on, which is what it is shot at to come back to that. */
    fun mirrored(there: Vector, from: Vector): Vector = ahead(side(from)).let { there + it * (2 * (INNER - CUE_RING - (there dot it))) }

    /** Not past a pocket, which it would fall into. */
    override fun sighted(cue: PoolCue): Pair<Vector, Int?> {
        val way = cue.way
        val ring = lying.mapNotNull { ring -> meets(ring.at - cue.at, way, CUE_RING + RING)?.let { it to ring.number } }.minByOrNull { it.first }
        val pocket = POCKETS.mapNotNull { meets(it - cue.at, way, HOLE) }.minOrNull()
        val rim = toFrame(cue.at, way, CUE_RING)
        val end = listOfNotNull(ring?.first, pocket, rim).min()

        return cue.at + way * end to ring?.takeIf { it.first == end }?.second
    }

    override fun stick(cue: PoolCue, by: Double) = PocketView.stick(rings, cue, by)

    companion object {
        const val FINE = PoolTable.FINE

        /** The most there are, with the cue ring. */
        const val RINGS = 31

        /** Of a turn, in thousandths of a degree. */
        const val QUARTER = PoolCue.HALF_TURN / 2

        /** As far as a shot forward goes to a side. */
        const val WIDEST = 80_000

        // All in meters, from the middle of the board, as measured in a photo of one
        /** Where its rim starts, and how wide that is. */
        const val INNER = 0.405
        const val FRAME = 0.035

        /** Where the middle of a pocket is, as far to the side as up, and how far around that it reaches. */
        const val POCKET = 0.310
        const val HOLE = 0.048

        /** Where the line is that a side shoots from, the middle of the small circle at each end of it, and how far around those and the middle of the board the circles are. */
        const val LINE = 0.271
        const val SPOT_AT = 0.248
        const val SPOT = 0.023
        const val MIDDLE = 0.139

        /** How far around its middle a ring and the cue ring reach, how far their holes, and how high they are. */
        const val RING = 0.0158
        const val CUE_RING = 0.0190
        const val HOLLOW = 0.0068
        const val TALL = 0.0105

        /** How far down a ring over a pocket may be and still leap out of it. */
        const val LIP = TALL / 2

        /** How far down the bottom of a pocket is. */
        const val DEEP = 0.034

        /** How far from the middle of a line the cue ring may lie, short of touching the circle at its end. */
        val ASIDE = SPOT_AT - sqrt((SPOT + CUE_RING) * (SPOT + CUE_RING) - (LINE - SPOT_AT) * (LINE - SPOT_AT)) - 0.0002

        /** How far it is from there to the rim that [way], [short] of it by so much. */
        internal fun toFrame(from: Vector, way: Vector, short: Double): Double = listOf(from.x to way.x, from.y to way.y).minOf { (at, goes) -> if (goes == 0.0) Double.MAX_VALUE else (INNER - short - at * sign(goes)) / abs(goes) }

        /** How far from another ring it is put down, and what is lost as numbers are rounded. */
        const val CLEAR = 0.0005
        private const val ROUNDS = 1e-9

        val POCKETS: List<Vector> = listOf(Vector(-POCKET, -POCKET), Vector(-POCKET, POCKET), Vector(POCKET, POCKET), Vector(POCKET, -POCKET))

        /** Straight ahead from a [side], and to the right there. */
        fun ahead(side: Int): Vector = Vector(0.0, 1.0).turned(-side)

        fun aside(side: Int): Vector = Vector(1.0, 0.0).turned(-side)

        /** So far to the right of the middle of the line of that [side]. */
        fun onLine(side: Int, far: Double): Vector = ahead(side) * -LINE + aside(side) * far

        fun fine(meters: Double): Int = (meters * FINE).roundToInt()

        /** All of the sizes that its pictures go by, as the shaders of a browser and of Android have them. */
        internal val sizes: String by lazy {
            mapOf(
                "INNER" to INNER, "FRAME" to FRAME, "POCKET" to POCKET, "HOLE" to HOLE, "DEEP" to DEEP, "LINE" to LINE, "SPOT_AT" to SPOT_AT, "SPOT" to SPOT, "MIDDLE" to MIDDLE,
                "RING" to RING, "CUE_RING" to CUE_RING, "HOLLOW" to HOLLOW, "TALL" to TALL,
            ).entries.joinToString("") { (name, size) -> "const float $name = $size;\n" }
        }

        /** The way from one place to another, as a [PoolCue] has it. */
        fun toward(from: Vector, to: Vector): Int = PoolCue.toward(atan2(to.x - from.x, to.y - from.y))
    }
}
