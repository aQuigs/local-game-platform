package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

private const val RIM = 300.0
private const val RADIUS = 18.0

/** Half the width of a head, and how far its nose is from the middle of the pond at rest. */
private const val HALF = 55.0
private const val NOSE = 145.0

/** How far out a head is at each step of a chomp: at rest, up over the marbles, all the way out, slapped down there, and on its way home. */
private val REACH = listOf(0, 50, 100, 100, 50)

/** Where it slaps down, from the middle of the pond, and how far to either side it eats. */
private val BITE = 45.0..185.0
private const val HALF_MOUTH = 45.0
private val middle = Vector(0.0, 115.0)

/** How far a tick what it hits rolls on, and at most how far each way all the rest do as it hits the pond. */
private const val KNOCK = 26.0
private const val SHAKE = 6.0

private const val STEPS = 4
private const val BOUNCE = 0.9
private const val DRAG = 0.98

/** How fast two marbles must come together to be heard. */
private const val LOUD = 5.0

/** How much faster one at the rim rolls to the middle each tick, as down a dish. */
private const val SLOPE = 0.25

/** What eats at one of the four sides of a [Pond], clockwise from the bottom, so many steps into a chomp, with the marbles in its mouth and those it has eaten. */
@Serializable
data class Eater(val side: Int, val step: Int = 0, val mouth: List<Int> = emptyList(), val tray: List<Int> = emptyList()) {
    val isOut: Boolean get() = step > 0
    val slaps: Boolean get() = step == 3

    /** All that it has got so far. */
    val got: List<Int> get() = tray + mouth

    internal val isUp get() = step in 1..2
    internal val reach get() = REACH[step]

    internal fun next() = if (step == REACH.lastIndex) Eater(side, tray = got) else if (isOut) copy(step = step + 1) else this

    fun bites(marble: Marble): Boolean = marble.at.turned(-side).run { abs(x) <= HALF_MOUTH && y in BITE }

    /** [marble] as this slaps down beside it, perhaps on the edge of it. */
    internal fun shaken(marble: Marble, random: Random): Marble {
        val at = marble.at.turned(-side)
        val isHit = abs(at.x) < HALF_MOUTH + 2 * RADIUS && at.y in BITE.start - 2 * RADIUS..BITE.endInclusive + 2 * RADIUS

        return marble.pushed(random.push(SHAKE) + if (isHit) (at - middle).to(KNOCK).turned(side) else Vector.NONE)
    }

    /** Where it would eat a marble that rests in front of its nose. */
    internal val bait get() = Vector(0.0, 80.0).turned(side)

    /** Where each marble is that it has eaten: in its mouth, or in two rows to the right of it and then over those. */
    internal val eaten get() = mouth.map { it to Vector(0.0, NOSE - reach + HALF_MOUTH).turned(side) } +
        tray.mapIndexed { index, marble -> marble to Vector(170.0 + index % 5 * 41 + index / 10 * 20, 356.0 + index / 5 % 2 * 37 + index / 10 * 18).turned(side) }
}

/**
 * What goes on in a [Pond]: the marbles that still [roll], by their numbers, and those that eat them, after so many [ticks]. [hungry] counts the ticks
 * with a head out since a marble was eaten, and [strikes] how often two marbles have been heard to hit each other.
 */
@Serializable
data class Feeding(val eaters: List<Eater>, val roll: Map<Int, Marble>, val seed: Long, val ticks: Int = 0, val hungry: Int = 0, val strikes: Int = 0) {
    /** Whether everything has been eaten, and nobody's head is still out. */
    val isOver: Boolean get() = roll.isEmpty() && eaters.none { it.isOut }

    /** What is called out as it starts: the seconds until it does, then [go] for another. */
    fun called(go: String): String? = (COUNT - ticks).let { left -> if (left > 0) "${(left + SECOND - 1) / SECOND}" else go.takeIf { left > -SECOND } }

    /** Once the one at [eater] has set out to chomp, unless it is out already or there is nothing left to eat. */
    fun chomped(eater: Int): Feeding = if (eaters[eater].isOut || roll.isEmpty()) this else copy(eaters = eaters.with(Seat(eater), eaters[eater].copy(step = 1)))

    /** A tick later. */
    fun next(): Feeding {
        val random = Random(seed + ticks)
        val moved = eaters.map { it.next() }
        var struck = strikes
        val rolled = roll.rolled(resting = (0..3) - moved.filter { it.isOut }.map { it.side }.toSet()) { struck++ }
        val fed = moved.map { eater -> if (eater.slaps) eater.copy(mouth = rolled.filterValues(eater::bites).keys.toList()) else eater }
        val left = rolled - fed.flatMap { it.mouth }.toSet()
        val shaken = fed.filter { it.slaps }.fold(left) { marbles, eater -> marbles.mapValues { (_, marble) -> eater.shaken(marble, random) } }
        val unfed = if (left.size < rolled.size) 0 else if (fed.any { it.isOut }) hungry + 1 else hungry
        val reached = if (unfed < HUNGRY) shaken else shaken.mapValues { (_, marble) -> marble.rollingTo(fed.map { it.bait }.minBy { (it - marble.at).length }) }

        return Feeding(fed, reached, seed, ticks + 1, unfed % HUNGRY, struck)
    }

    /** What is seen of it, in the [look] of its game, where the head of each eater is [ownedBy] a seat. */
    fun pond(look: PondLook = PondLook.HIPPOS, isGold: (marble: Int) -> Boolean = { false }, ownedBy: (eater: Int) -> Seat): Pond {
        val marbles = (roll.mapValues { it.value.at } + eaters.flatMap { it.eaten }).sortedByKey().map { (marble, at) -> Pond.Marble(at.x.roundToInt(), at.y.roundToInt(), isGold(marble)) }
        val heads = eaters.mapIndexed { index, eater -> eater.side to Pond.Head(ownedBy(index), eater.reach, eater.isUp) }.toMap()

        return Pond(marbles, List(4) { heads[it] ?: Pond.Head() }, strikes, eaten = marbles.size - roll.size, look)
    }

    companion object {
        val TICK: Duration = 66.milliseconds

        /** How many ticks there are to a second. */
        const val SECOND: Int = 15

        /** How many there are before anyone may eat. */
        const val COUNT: Int = 3 * SECOND

        /** How many there are with a head out and nothing eaten before what is left comes into reach. */
        private const val HUNGRY = 10 * SECOND

        /** So many [marbles] on their way in from the rim to those that eat at these [sides], as many from each corner, clear of the heads. */
        fun starting(sides: List<Int>, marbles: Int, seed: Long): Feeding {
            val random = Random(seed)
            val apart = 60 / ((marbles + 3) / 4)

            return Feeding(sides.map(::Eater), (0 until marbles).associateWith { fromRim(quarter = it % 4, degrees = 21 + it / 4 * apart, random) }, seed)
        }
    }
}

private fun Random.push(most: Double) = Vector(nextDouble(-most, most), nextDouble(-most, most))

private fun Marble.turned(quarters: Int) = Marble(at.turned(quarters), roll.turned(quarters))

/** As fast as has it stop there, if nothing is in its way. */
private fun Marble.rollingTo(there: Vector) = copy(roll = (there - at) * (1 - DRAG))

/** Off something that is to [that] way of it and [deep] into it. */
private fun Marble.bounced(that: Vector, deep: Double) = bounced(that, deep, BOUNCE)

/** On its way in from the rim. */
private fun fromRim(quarter: Int, degrees: Int, random: Random): Marble {
    val from = (degrees * PI / 180).let { Vector(cos(it), sin(it)).turned(quarter) }

    return Marble(from * (RIM - RADIUS), from * -random.nextDouble(8.0, 20.0) + random.push(6.0))
}

/**
 * These once they have rolled for a tick, around the heads that rest at the [resting] sides, of which the first is at the bottom and the
 * others go on clockwise. Each time two strike each other hard enough to be heard, [onStrike] is told.
 */
private fun Map<Int, Marble>.rolled(resting: List<Int>, onStrike: () -> Unit): Map<Int, Marble> {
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
