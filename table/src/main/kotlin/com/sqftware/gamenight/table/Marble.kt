package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** A ball rolling on a table seen from above: where it is, and how fast it rolls, in whatever its game measures them in. */
@Serializable
data class Marble(val at: Vector, val roll: Vector) {
    fun pushed(by: Vector) = copy(roll = roll + by)

    /** Off something that is to [that] way of it and [deep] into it, which it comes away from with so much of its speed as it [bounces]. */
    fun bounced(that: Vector, deep: Double, bounces: Double) = Marble(at - that * deep, roll - that * ((1 + bounces) * maxOf(roll dot that, 0.0)))
}

/**
 * The marbles at [one] and [other] pushed apart if they are less than [apart] from middle to middle, each passing the other so much of how
 * fast they came together as they [bounce]. It answers that speed, which is none where they do not touch.
 */
fun MutableList<Marble>.strike(one: Int, other: Int, apart: Double, bounce: Double): Double {
    val (a, b) = this[one] to this[other]
    val between = b.at - a.at
    val deep = apart - between.length
    if (deep <= 0) return 0.0

    val way = between.to(1.0)
    val speed = maxOf((a.roll - b.roll) dot way, 0.0)
    val passed = way * ((1 + bounce) / 2 * speed)
    this[one] = Marble(a.at - way * (deep / 2), a.roll - passed)
    this[other] = Marble(b.at + way * (deep / 2), b.roll + passed)

    return speed
}
