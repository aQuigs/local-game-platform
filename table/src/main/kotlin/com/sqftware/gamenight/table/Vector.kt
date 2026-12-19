package com.sqftware.gamenight.table

import kotlin.math.hypot
import kotlin.math.sqrt

/** From a middle, or on from anywhere: so far to the right and so far down. */
data class Vector(val x: Double, val y: Double) {
    val length get() = hypot(x, y)

    /** So long, the same way, or any way at all if it is no way. */
    fun to(length: Double) = if (this.length == 0.0) Vector(0.0, length) else this * (length / this.length)

    /** Clockwise, by so many quarters, of which there may be fewer than none. */
    fun turned(quarters: Int): Vector = when (quarters.mod(4)) {
        0 -> this
        1 -> Vector(-y, x)
        2 -> Vector(-x, -y)
        else -> Vector(y, -x)
    }

    infix fun dot(other: Vector) = x * other.x + y * other.y

    operator fun plus(other: Vector) = Vector(x + other.x, y + other.y)

    operator fun minus(other: Vector) = this + other * -1.0

    operator fun times(by: Double) = Vector(x * by, y * by)

    companion object {
        val NONE = Vector(0.0, 0.0)
    }
}

/** A point or a way in a game's space, in its own units: to the right, away, and up. */
data class Vector3(val x: Double, val y: Double, val z: Double) {
    val length get() = sqrt(this dot this)

    infix fun dot(other: Vector3) = x * other.x + y * other.y + z * other.z

    operator fun plus(other: Vector3) = Vector3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vector3) = this + other * -1.0

    operator fun times(by: Double) = Vector3(x * by, y * by, z * by)

    companion object {
        val NONE = Vector3(0.0, 0.0, 0.0)
    }
}
