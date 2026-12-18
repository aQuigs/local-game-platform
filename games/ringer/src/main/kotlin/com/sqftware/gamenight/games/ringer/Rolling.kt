package com.sqftware.gamenight.games.ringer

import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Vector
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

/** How long a tick is, in seconds, and in how many steps it is worked out: enough that no marble rolls through another between two. */
internal const val TICK = 0.066
private const val STEPS = 40
private const val STEP = TICK / STEPS

// No source measures any of these, so they are judgment: in meters a second, and what is left of a speed
/** How much speed a marble loses each second, rolling on painted concrete. */
private const val SLOWING = 0.35

/** Of how fast two marbles come together, once they part, and of how fast one comes at the border. */
private const val GLASS = 0.9
private const val WOOD = 0.4

/** How fast two must come together, or one come at the border, to be heard. */
private const val LOUD = 0.15

/** A finger that goes so fast sends a shooter so fast, and the farther apart fingers are the less apart shots are, so that a soft one is not too soft. */
private const val MEDIUM_FINGER = 3_000.0
private const val MEDIUM = 1.45
private const val EVENER = 0.6
private const val HARDEST = 4.0

/** How fast a finger that went [fast] sends a shooter, as a [Move.Shoot] has it. */
internal fun sent(fast: Int) = minOf(MEDIUM * (fast / MEDIUM_FINGER).pow(EVENER), HARDEST)

/** A marble so large: where it is and how fast it rolls, in meters east and north of the middle of the ring, and meters a second. One that [isHeld] in a rack stays put. */
data class Marble(val radius: Double, val at: Vector, val speed: Vector = Vector.NONE, val isHeld: Boolean = false) {
    val isRolling: Boolean get() = speed != Vector.NONE

    private val weight get() = if (isHeld) 0.0 else 1 / radius.pow(3)

    internal fun rolled(time: Double): Marble {
        val fast = speed.length
        val left = fast - SLOWING * time

        return copy(at = at + speed * time, speed = if (left > 0) speed * (left / fast) else Vector.NONE)
    }

    /** Back off the border, if it is over it, and whether it was. */
    internal fun offBorder(): Marble? {
        val reach = Ring.COURT - radius
        if (abs(at.x) <= reach && abs(at.y) <= reach) return null

        fun off(along: Double, speed: Double) = if (abs(along) <= reach) along to speed else along.sign * (2 * reach - abs(along)) to if (speed * along > 0) -speed * WOOD else speed

        val (x, across) = off(at.x, speed.x)
        val (y, along) = off(at.y, speed.y)

        return copy(at = Vector(x, y), speed = Vector(across, along))
    }

    /** Both, once they part, if they meet, and how fast they came together. */
    internal fun met(other: Marble): Triple<Marble, Marble, Double>? {
        val dx = other.at.x - at.x
        val dy = other.at.y - at.y
        val touching = radius + other.radius
        if (abs(dx) >= touching || abs(dy) >= touching || dx * dx + dy * dy >= touching * touching || weight + other.weight == 0.0) return null

        val between = Vector(dx, dy)
        val way = between.to(1.0)
        val deep = touching - between.length
        val share = weight / (weight + other.weight)
        val coming = maxOf((speed - other.speed) dot way, 0.0)
        val push = (1 + GLASS) * coming

        return Triple(
            copy(at = at - way * (deep * share), speed = speed - way * (push * share)),
            other.copy(at = other.at + way * (deep * (1 - share)), speed = other.speed + way * (push * (1 - share))),
            coming,
        )
    }
}

/** What a tick of rolling comes to: the marbles, how often two were heard to hit each other and one the border, which came together, by their positions, and which met the border. */
internal class Roll(val marbles: List<Marble?>, val strikes: Int, val knocks: Int, val met: Set<Pair<Int, Int>>, val bordered: Set<Int>)

/** These, of which some are gone, once they have rolled for a tick. */
internal fun List<Marble?>.rolled(): Roll {
    val marbles = toMutableList()
    val on = indices.filter { this[it] != null }
    var strikes = 0
    var knocks = 0
    val met = mutableSetOf<Pair<Int, Int>>()
    val bordered = mutableSetOf<Int>()

    repeat(STEPS) {
        for (i in on) {
            val rolled = marbles[i]!!.takeIf { it.isRolling }?.rolled(STEP) ?: continue

            marbles[i] = rolled.offBorder()?.also {
                bordered += i
                // Of the speed toward the border, which is all that it changed
                if ((rolled.speed - it.speed).length / (1 + WOOD) >= LOUD) knocks++
            } ?: rolled
        }
        for (n in on.indices) {
            for (m in 0 until n) {
                val i = on[n]
                val j = on[m]
                val one = marbles[i]!!
                val other = marbles[j]!!
                if (!one.isRolling && !other.isRolling) continue

                val (parted, otherParted, coming) = one.met(other) ?: continue
                marbles[i] = parted
                marbles[j] = otherParted
                // Two put down touching have not met
                if (coming > 0) met += j to i
                if (coming >= LOUD) strikes++
            }
        }
    }

    return Roll(marbles, strikes, knocks, met, bordered)
}
