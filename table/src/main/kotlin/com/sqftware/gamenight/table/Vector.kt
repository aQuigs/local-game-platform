package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** From a middle, or on from anywhere: so far to the right and so far down. */
@Serializable
data class Vector(val x: Double, val y: Double) {
    val length get() = hypot(x, y)

    /** Which way it goes, clockwise from straight to the right, or counterclockwise where that is fewer than none. */
    val degrees: Int get() = (atan2(y, x) * 180 / PI).roundToInt()

    /** So long, the same way, or any way at all if it is no way. */
    fun to(length: Double) = if (this.length == 0.0) Vector(0.0, length) else this * (length / this.length)

    /** Clockwise, by so many quarters, of which there may be fewer than none. */
    fun turned(quarters: Int): Vector = when (quarters.mod(4)) {
        0 -> this
        1 -> Vector(-y, x)
        2 -> Vector(-x, -y)
        else -> Vector(y, -x)
    }

    /** By any angle, which is counterclockwise where it is measured up and not down. */
    fun spun(radians: Double): Vector = Vector(x * cos(radians) - y * sin(radians), x * sin(radians) + y * cos(radians))

    infix fun dot(other: Vector) = x * other.x + y * other.y

    /** How much [other] turns about where this starts, as a push at its end. */
    infix fun cross(other: Vector) = x * other.y - y * other.x

    operator fun plus(other: Vector) = Vector(x + other.x, y + other.y)

    operator fun minus(other: Vector) = this + other * -1.0

    operator fun times(by: Double) = Vector(x * by, y * by)

    companion object {
        val NONE = Vector(0.0, 0.0)
    }
}

/** A point or a way in a game's space, in its own units: to the right, away, and up. */
@Serializable
data class Vector3(val x: Double, val y: Double, val z: Double) {
    val length get() = sqrt(this dot this)

    infix fun dot(other: Vector3) = x * other.x + y * other.y + z * other.z

    /** Square to both, as long as they span. */
    infix fun cross(other: Vector3) = Vector3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

    operator fun plus(other: Vector3) = Vector3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vector3) = this + other * -1.0

    operator fun times(by: Double) = Vector3(x * by, y * by, z * by)

    companion object {
        val NONE = Vector3(0.0, 0.0, 0.0)
    }
}

/** The point of the line from [from] to [to] nearest [at], and how far along it that is, from 0 to 1. */
fun nearest(from: Vector, to: Vector, at: Vector): Pair<Vector, Double> {
    val way = to - from
    val along = (((at - from) dot way) / (way dot way)).coerceIn(0.0, 1.0)

    return from + way * along to along
}

/** What is as good as not coming together at all, as rounding leaves of two that lie against each other. */
private const val TOUCHING = 1e-9

/** How long until something [off] there is only so [near], as it is come to at that [speed], if it ever is. */
fun meets(off: Vector, speed: Vector, near: Double): Double? {
    val closing = off dot speed
    if (closing <= TOUCHING) return null
    val over = (off dot off) - near * near
    if (over <= 0) return 0.0
    val fast = speed dot speed
    val reaches = closing * closing - fast * over

    return if (reaches < 0) null else (closing - sqrt(reaches)) / fast
}
