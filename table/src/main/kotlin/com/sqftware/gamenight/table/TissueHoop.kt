package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A tissue held taut in a hoop on three legs over a round base, as Thin Ice has it, with a channel of water around the base in which [ALL] marbles lie
 * until they are picked up. All is told in [FINE]s of a centimeter from the middle of the base, to the right, away and up. The tissue sags so far at each
 * point of a grid [ACROSS] points a side, a centimeter apart, by rows from the near left, in two of the [DIGITS] each in [sag], and is so wet there, from
 * dry to soaked through, in one each in [wet]. The points of a grid twice as fine, [FINER] a side, that have [torn] are told by their number in it. The
 * [marbles] are all that are out of the channel but the one in the [Tweezers], each in the [slot] of its number until then. This is the [tick] of that
 * number of the tissue, of which there were [tissues] before it. Its [knocks] of one marble on another there and [rips] of the tissue were
 * each so many milliseconds into the tick, as was each marble's [clatter] on the base.
 */
@Serializable
@SerialName("tissueHoop")
data class TissueHoop(
    val sag: String,
    val wet: String,
    val torn: List<Int> = emptyList(),
    val marbles: List<Marble> = emptyList(),
    val tick: Int = 0,
    val tissues: Int = 0,
    val knocks: List<Hit> = emptyList(),
    val clatter: List<Hit> = emptyList(),
    val rips: List<Int> = emptyList(),
) : Piece {
    /** The marble of that [number], with its middle at [x], [y] and [z]. */
    @Serializable
    @SerialName("TissueMarble")
    data class Marble(val number: Int, val x: Int, val y: Int, val z: Int)

    /** A marble that met something so many milliseconds [at] into the tick, so [loud], from 1 to 100, by how fast it did. */
    @Serializable
    @SerialName("TissueHit")
    data class Hit(val at: Int, val loud: Int)

    /** How far down the tissue is at that point of the grid, in centimeters. */
    fun sagAt(point: Int): Double = (VALUE[sag[2 * point].code] * DIGITS.length + VALUE[sag[2 * point + 1].code]) / FINE.toDouble()

    /** How wet the tissue is at that point of the grid, from 0 to 1. */
    fun wetAt(point: Int): Double = VALUE[wet[point].code] / (DIGITS.length - 1.0)

    companion object {
        const val FINE = 100
        const val ALL = 48
        const val ACROSS = 21
        const val FINER = 41

        // In centimeters
        /** The hoop inside and out, how high it holds the tissue over the base, a marble's radius, and where those in the channel lie. */
        const val HOOP = 10.0
        const val RIM = 11.3
        const val HELD = 17.5
        const val MARBLE = 0.68
        const val CHANNEL = 10.8

        /** How far from the middle a marble may lie on the tissue, in centimeters. */
        const val ON_TISSUE = HOOP - MARBLE - 0.1

        /** What the tissue is told in, as digits are in a number. */
        const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"
        private val VALUE = IntArray(128).also { DIGITS.forEachIndexed { at, digit -> it[digit.code] = at } }

        /** Blue, green or yellow, as each marble by its number is, in a mix as at the table. */
        const val COLORS = "BYBGGYGGBYGBYGBYBYBBYYBBGYBBGGBGYYGGYYGBBYGYGGYB"

        /** So many centimeters, as all is told. */
        fun fine(centimeters: Double): Int = (centimeters * FINE).roundToInt()

        /** Where the marble of that number lies in the channel, in centimeters to the right and away. */
        fun slot(number: Int): Vector = (2 * PI * number / ALL).let { Vector(CHANNEL * cos(it), CHANNEL * sin(it)) }

        /** So many centimeters down at each point, and how wet, from 0 to 1, as a tissue hoop tells them. */
        fun sagged(down: DoubleArray): String = buildString {
            for (each in down) fine(each).coerceIn(0, DIGITS.length * DIGITS.length - 1).let { append(DIGITS[it / DIGITS.length]).append(DIGITS[it % DIGITS.length]) }
        }

        fun soaked(wet: DoubleArray): String = buildString { for (each in wet) append(DIGITS[(each * (DIGITS.length - 1)).roundToInt().coerceIn(0, DIGITS.length - 1)]) }
    }
}

/**
 * Long flat tweezers of plastic that pick up one marble at a time, held by the player at [seat], whose own screen moves them: their tips are at [x], [y] and
 * [z], as a [TissueHoop] tells it, around the marble of that number, if any, or else they lie beside the toy. One just let go of is still told, with how
 * hard it was [dropped][drop], from 0 for one set down still to [HARD]. Its holders have picked up marbles with them so many times ([grips]).
 */
@Serializable
@SerialName("tweezers")
data class Tweezers(val seat: Seat, val x: Int = 0, val y: Int = 0, val z: Int = 0, val marble: Int? = null, val drop: Int? = null, val grips: Int = 0) : Piece {
    val isCarrying: Boolean get() = marble != null && drop == null

    /** Whether a marble let go of here lies on the tissue, rather than goes back into the water. */
    val isOverTissue: Boolean get() = hypot(x.toDouble(), y.toDouble()) <= TissueHoop.ON_TISSUE * TissueHoop.FINE

    /** As they pick up the marble of that [number] from the water. */
    fun gripping(number: Int): Tweezers = TissueHoop.slot(number).let { copy(x = TissueHoop.fine(it.x), y = TissueHoop.fine(it.y), z = TissueHoop.fine(TissueHoop.MARBLE), marble = number, drop = null, grips = grips + 1) }

    /** As they are put down, by the player at [seat], if they are handed to another. */
    fun laidDown(seat: Seat = this.seat): Tweezers = Tweezers(seat, grips = grips)

    companion object {
        const val HARD = 1000
    }
}

/**
 * How a [TissueHoop] is seen, wherever it is drawn or a finger is on it: from an eye [DISTANT] centimeters from the point [AIM] over the middle of the
 * base, toward which it looks down [PITCH] degrees, in a picture so [WIDE] and so [HIGH] with that point at [MIDDLE_X] and [MIDDLE_Y], where a centimeter
 * across as far away as one is [FOCAL] wide. There is room over and under the toy for the tweezers to lie.
 */
object TissueView {
    const val WIDE = 1000f
    const val HIGH = 1200f
    const val MIDDLE_X = 500f
    const val MIDDLE_Y = 560f
    const val FOCAL = 4425f
    const val PITCH = 40f
    const val DISTANT = 140f
    const val AIM = 9f
}
