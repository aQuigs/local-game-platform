package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/**
 * A round thing that its host's physics moves, as a view tells of it. What has a pattern is seen to turn as it rolls, flies and is hit, which no screen can work
 * out from where it goes. So the physics spins it, by the friction of a [Round] wherever it touches anything, and every view says how it is [turned] from how it
 * was made, as a unit quaternion's w, x, y and z in [TURNED]s, and its [spin] about the way that points, in [SPIN]s of a radian a second, by which a screen
 * turns it on until the next view ([spunBetween]).
 */
interface Spun {
    val turned: List<Int>
    val spin: List<Int>

    companion object {
        const val TURNED = 1000
        const val SPIN = 10

        /** How long there is between two views of what moves, in milliseconds. */
        const val TICK = 66

        /** How one is turned that lies as it was made, and the spin of one that does not. */
        val MADE = listOf(TURNED, 0, 0, 0)
        val STILL = listOf(0, 0, 0)
    }
}

/** How something is turned from how it was made, or a turn of it, as a unit quaternion. */
@Serializable
data class Quaternion(val w: Double, val x: Double, val y: Double, val z: Double) {
    /** As a [Spun] has it. */
    val told: List<Int> get() = listOf(w, x, y, z).map { (it * Spun.TURNED).roundToInt() }

    val inverse: Quaternion get() = Quaternion(w, -x, -y, -z)

    /** How many radians it turns something the short way. */
    val angle: Double get() = 2 * atan2(sqrt(x * x + y * y + z * z), abs(w))

    /** This turn after [first]. */
    operator fun times(first: Quaternion) = Quaternion(
        w * first.w - x * first.x - y * first.y - z * first.z,
        w * first.x + x * first.w + y * first.z - z * first.y,
        w * first.y + y * first.w + z * first.x - x * first.z,
        w * first.z + z * first.w + x * first.y - y * first.x,
    )

    /** So much [by] of this turn, the short way. */
    fun part(by: Double): Quaternion {
        val axis = Vector3(x, y, z) * if (w < 0) -1.0 else 1.0
        val long = axis.length

        return if (long < 1e-9) NONE else about(axis * (1 / long), angle * by)
    }

    /** Turned further about the way [ax], [ay] and [az] point, by as many radians as they are long. */
    fun turned(ax: Double, ay: Double, az: Double): Quaternion {
        val angle = sqrt(ax * ax + ay * ay + az * az)
        if (angle == 0.0) return this

        val along = sin(angle / 2) / angle

        // Made whole again, or rounding would skew it over thousands of steps
        return (Quaternion(cos(angle / 2), ax * along, ay * along, az * along) * this).whole()
    }

    private fun whole(): Quaternion {
        val long = sqrt(w * w + x * x + y * y + z * z)

        return Quaternion(w / long, x / long, y / long, z / long)
    }

    fun turned(by: Vector3): Quaternion = turned(by.x, by.y, by.z)

    companion object {
        val NONE = Quaternion(1.0, 0.0, 0.0, 0.0)

        /** Every which way, as things alike lie that were put down together, each [number] its own. */
        fun strewn(number: Int): Quaternion = NONE.turned(2.4 * number, 0.0, 0.0).turned(0.0, 1.0 + 1.7 * number, 0.0)

        /** So many radians about an axis that is one long. */
        fun about(axis: Vector3, angle: Double): Quaternion = (axis * sin(angle / 2)).run { Quaternion(cos(angle / 2), x, y, z) }

        /** As a [Spun] has it [told], or none if that makes no sense. */
        fun of(told: List<Int>): Quaternion? =
            if (told.size == 4 && told.any { it != 0 }) told.map { it.toDouble() }.let { (w, x, y, z) -> Quaternion(w, x, y, z).whole() } else null
    }
}

/** How fast something spins, in radians a second about the way this points, as a [Spun] has it. */
val Vector3.toldAsSpin: List<Int> get() = listOf(x, y, z).map { (it * Spun.SPIN).roundToInt() }

/** That way as a [Spun] has it, or not at all if that makes no sense. */
val Spun.spins: Vector3 get() = if (spin.size == 3) Vector3(spin[0].toDouble(), spin[1].toDouble(), spin[2].toDouble()) * (1.0 / Spun.SPIN) else Vector3.NONE

/** How slowly something may spin, in radians a second, to be turned between views the shortest way. */
private const val SLOWLY = 0.5

/**
 * How it is turned so far [by] from one view to the next, as `spunBetween` in the page's spin.js has it: spinning on as its host says it spun at the first, for
 * a tick, and turned besides at an even pace by whatever more it takes to land on the next. So the turns of one that spins fast show as they are, where the
 * shortest way from one to the next may be backward.
 */
fun spunBetween(from: Spun, to: Spun, by: Float): List<Int> {
    val fast = from.spins.length
    if (fast == 0.0 && from.turned == to.turned) return to.turned

    val start = Quaternion.of(from.turned) ?: return to.turned
    val end = Quaternion.of(to.turned) ?: return to.turned
    val needed = end * start.inverse
    if (fast < SLOWLY) return (needed.part(by.toDouble()) * start).told

    val axis = from.spins * (1 / fast)
    // How far it turns about its spin from the one to the other, by as many more whole turns as its spin comes nearest
    val about = 2 * atan2(needed.x * axis.x + needed.y * axis.y + needed.z * axis.z, needed.w)
    val turns = ((fast * Spun.TICK / 1000 - about) / (2 * PI)).roundToInt()
    val aside = needed * Quaternion.about(axis, about).inverse

    return (aside.part(by.toDouble()) * Quaternion.about(axis, (about + turns * 2 * PI) * by) * start).told
}

/** How it spins so far [by] from one view to the next. */
fun spinBetween(from: Spun, to: Spun, by: Float): List<Int> = (from.spins + (to.spins - from.spins) * by.toDouble()).toldAsSpin

/** What a solid ball's mass times its radius squared is multiplied by for its moment of inertia. */
private const val SOLID = 2.0 / 5

/** A solid ball so large, in whatever its game measures in, as friction turns it. */
class Round(private val radius: Double) {
    /** How fast its surface goes on the side that faces [toward], a unit long, as its middle goes at [speed] and it [spins]. */
    fun surface(toward: Vector3, speed: Vector3, spins: Vector3): Vector3 = speed + (spins cross toward) * radius

    /**
     * How much more it spins for touching what lies [toward] it, with its surface [sliding] over that so fast: enough to stop the sliding, or as much as that
     * grips it at the [most], for each unit of its mass. Of two balls that touch, each has half of the sliding to stop.
     */
    fun spunBy(toward: Vector3, sliding: Vector3, most: Double): Vector3 {
        val across = sliding cross toward
        val fast = across.length

        return if (fast == 0.0) Vector3.NONE else across * (minOf(fast * SOLID / (1 + SOLID), most) / (fast * SOLID * radius))
    }

    /** How much faster its middle goes for the friction that has it [spun] so much more by what lies [toward] it. */
    fun spedBy(toward: Vector3, spun: Vector3): Vector3 = (spun cross toward) * (SOLID * radius)
}
