package com.sqftware.gamenight.games.hippos

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

internal const val RIM = 300.0
internal const val RADIUS = 18.0

/** Half the width of a head, and how far its nose is from the middle of the pond at rest. */
private const val HALF = 55.0
internal const val NOSE = 145.0

private const val STEPS = 4
private const val BOUNCE = 0.9
private const val DRAG = 0.98

/** How fast two marbles must come together to be heard. */
private const val LOUD = 5.0

/** How much faster one at the rim rolls to the middle each tick, as down a dish. */
private const val SLOPE = 0.25

/** From the middle of the pond, or on from anywhere: so far to the right and so far down. */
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

internal fun Random.push(most: Double) = Vector(nextDouble(-most, most), nextDouble(-most, most))

/** A marble, where it is and how far it rolls in a tick. */
data class Marble(val at: Vector, val roll: Vector) {
    fun turned(quarters: Int) = Marble(at.turned(quarters), roll.turned(quarters))

    fun pushed(by: Vector) = copy(roll = roll + by)

    /** As fast as has it stop there, if nothing is in its way. */
    fun rollingTo(there: Vector) = copy(roll = (there - at) * (1 - DRAG))

    /** Off something that is to [that] way of it and [deep] into it. */
    fun bounced(that: Vector, deep: Double) = Marble(at - that * deep, roll - that * ((1 + BOUNCE) * maxOf(roll dot that, 0.0)))

    companion object {
        /** On its way in from the rim. */
        fun fromRim(quarter: Int, degrees: Int, random: Random): Marble {
            val from = (degrees * PI / 180).let { Vector(cos(it), sin(it)).turned(quarter) }

            return Marble(from * (RIM - RADIUS), from * -random.nextDouble(8.0, 20.0) + random.push(6.0))
        }
    }
}

/**
 * These once they have rolled for a tick, around the heads that rest at the [resting] sides, of which the first is at the bottom and the
 * others go on clockwise. Each time two strike each other hard enough to be heard, [onStrike] is told.
 */
internal fun Map<Int, Marble>.rolled(resting: List<Int>, onStrike: () -> Unit): Map<Int, Marble> {
    val marbles = values.toMutableList()

    repeat(STEPS) {
        for (i in marbles.indices) {
            marbles[i] = resting.fold(marbles[i].run { copy(at = at + roll * (1.0 / STEPS)) }.offRim()) { marble, side -> marble.turned(-side).offHead().turned(side) }
            for (j in 0 until i) {
                val (one, other) = marbles[i] to marbles[j]
                val between = other.at - one.at
                val deep = 2 * RADIUS - between.length
                if (deep <= 0) continue

                val way = between.to(1.0)
                val speed = maxOf((one.roll - other.roll) dot way, 0.0)
                val passed = way * ((1 + BOUNCE) / 2 * speed)
                if (speed >= LOUD) onStrike()

                marbles[i] = Marble(one.at - way * (deep / 2), one.roll - passed)
                marbles[j] = Marble(other.at + way * (deep / 2), other.roll + passed)
            }
        }
    }

    return keys.zip(marbles.map { it.copy(roll = it.roll * DRAG - it.at * (SLOPE / RIM)) }).toMap()
}

private fun Marble.offRim() = (at.length - (RIM - RADIUS)).let { deep -> if (deep > 0) bounced(at.to(1.0), deep) else this }

/** Off the nose or a side of the head at the bottom, whichever it is less far into. */
private fun Marble.offHead(): Marble {
    val aside = HALF + RADIUS - abs(at.x)
    val along = at.y - (NOSE - RADIUS)

    return if (aside <= 0 || along <= 0) this else if (along < aside) bounced(Vector(0.0, 1.0), along) else bounced(Vector(-at.x.sign, 0.0), aside)
}
