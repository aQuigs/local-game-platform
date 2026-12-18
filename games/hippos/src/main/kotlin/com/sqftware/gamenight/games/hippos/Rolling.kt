package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.strike
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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

internal fun Random.push(most: Double) = Vector(nextDouble(-most, most), nextDouble(-most, most))

internal fun Marble.turned(quarters: Int) = Marble(at.turned(quarters), roll.turned(quarters))

/** As fast as has it stop there, if nothing is in its way. */
internal fun Marble.rollingTo(there: Vector) = copy(roll = (there - at) * (1 - DRAG))

/** Off something that is to [that] way of it and [deep] into it. */
private fun Marble.bounced(that: Vector, deep: Double) = bounced(that, deep, BOUNCE)

/** On its way in from the rim. */
internal fun fromRim(quarter: Int, degrees: Int, random: Random): Marble {
    val from = (degrees * PI / 180).let { Vector(cos(it), sin(it)).turned(quarter) }

    return Marble(from * (RIM - RADIUS), from * -random.nextDouble(8.0, 20.0) + random.push(6.0))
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
                if (marbles.strike(i, j, 2 * RADIUS, BOUNCE) >= LOUD) onStrike()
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
