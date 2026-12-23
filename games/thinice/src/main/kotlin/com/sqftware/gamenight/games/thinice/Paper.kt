package com.sqftware.gamenight.games.thinice

import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.TissueHoop.Companion.ACROSS
import com.sqftware.gamenight.table.TissueHoop.Companion.ALL
import com.sqftware.gamenight.table.TissueHoop.Companion.FINE
import com.sqftware.gamenight.table.TissueHoop.Companion.FINER
import com.sqftware.gamenight.table.TissueHoop.Companion.HELD
import com.sqftware.gamenight.table.TissueHoop.Companion.HOOP
import com.sqftware.gamenight.table.TissueHoop.Companion.MARBLE
import com.sqftware.gamenight.table.TissueHoop.Companion.ON_TISSUE
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.strike
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// All in centimeters and seconds, where a marble weighs 1, as the mockup in tools/thinice.html has them, which was matched to films of the toy

/** How long a tick is, in how many steps marbles move in it, and how many times the tissue is evened out in it, each going so far past where it would settle. */
internal const val TICK_MILLIS = 66
private const val TICK = TICK_MILLIS / 1000.0
private const val STEPS = 4
private const val STEP = TICK / STEPS
private const val SWEEPS = 8
private const val PAST = 1.7

/** How far apart the points of the tissue's grid are, and of its finer one. */
private const val APART = 2 * HOOP / (ACROSS - 1)
private const val FINELY = 2 * HOOP / (FINER - 1)

/** The tension of the tissue as it is held, how much more as it stretches, how much slacker where soaked, and where torn. */
private const val TAUT = 0.7
private const val STRETCHES = 30.0
private const val SLACK = 0.6
private const val LOOSE = 0.03

/** How strong it is dry, how much of that is left soaked, how much water takes most of it, and how much more a slit's tip, and its edge under so much weight, bears. */
private const val STRONG = 24.5
private const val SOAKED = 0.1
private const val WEAKENS = 0.15
private const val TIP = 4.5
private const val EDGE = 2.2
private const val UNDER = 0.15

/** How a slit wanders as it runs, how fast torn paper drops away, and how far. */
private const val WANDERS = 0.7
private const val DROPS = 30.0
private const val DROPPED = 6.0

/** How fast a marble rolls downhill, how much of its speed it loses each second, how much it keeps of a knock and of meeting the hoop, and on how shallow a slope one going so slowly stays put. */
private const val ROLLS = 700.0
private const val SLOWS = 7.0
private const val BOUNCE = 0.1
private const val OFF_HOOP = 0.3
private const val STICKS = 0.05
private const val STUCK = 0.6

/** How much water a marble brings from the channel, how much of what it has it gives up each second, how fast that spreads, and how much a point takes before it spreads as if full. */
private const val WATER = 7.0
private const val GIVES = 0.6
private const val SPREADS = 0.35
private const val FULL = 1.6f

/** How hard a marble set down still presses on the tissue, besides its weight, how much more one dropped as hard as any, and how fast that is over. */
private const val PRESS = 0.4
private const val HARDER = 1.2
private const val EASES = 6.0

/**
 * How fast what falls is pulled down, how fast through the hole, how fast one has to come down to be heard and to bounce, as loud as recorded once it
 * fell from the tissue, how much of that and of its speed aside it keeps, and how fast it then goes aside, at least and more.
 */
private const val PULL = 981.0
private const val THROUGH = 10.0
private const val LANDS = 5.0
private const val BOUNCES = 15.0
private const val LOUDEST = 170.0
private const val KEEPS = 0.35
private const val ASIDE = 0.5
private const val KICK = 3.0
private const val KICKED = 5.0
private const val RUBS = 0.985
private const val RESTS = 0.5

/** How much of how fast two marbles meet they keep as they come apart, as glass bounces off glass where the tissue takes it up, once they are down as low as the top of the igloo's wall. */
private const val CLINKS = 0.8
private const val LOW = 4.5

/** How high the picture in the middle of the base is, and out to how far, the igloo's wall around it, out to how far, and the channel beyond. A marble on its way down there between [INSIDE] and [ON_TOP] rolls off the wall to the inside, and none goes past [RIMMED]. */
private const val PICTURE = 7.0
private const val PICTURE_UP = 1.2
private const val WALL = 9.3
private const val WALL_UP = 3.0
private const val CHANNEL_UP = 0.6
private const val INSIDE = 6.3
private const val ON_TOP = 7.6
private const val RIMMED = 11.8
private const val BACK = -0.4

/** How fast a marble meets another to be heard, how fast one has to be going to be still, and how much water and how little spreading leave the tissue still. */
private const val HEARD = 4.0
private const val STILL = 0.05
private const val DRIED = 0.05
private const val SETTLED = 0.001

/** How many points of the finer grid tear for each crackle heard. */
private const val CRACKLE = 7

/** How many of each sound a tick has at most. */
private const val KNOCKS = 3
private const val CLATTER = 12
private const val RIPS = 4

private enum class Where { CHANNEL, TISSUE, FALLING, BASE }

private val inside = BooleanArray(ACROSS * ACROSS) { isIn(it % ACROSS, it / ACROSS, APART) }
private val insideFinely = BooleanArray(FINER * FINER) { isIn(it % FINER, it / FINER, FINELY) }

private fun isIn(across: Int, up: Int, apart: Double) = hypot(-HOOP + across * apart, -HOOP + up * apart) < HOOP - 0.05

/** How strong the tissue is with so many 128ths of water. */
private val strengths = DoubleArray(257) { STRONG * (SOAKED + (1 - SOAKED) * exp(-it / 128.0 / WEAKENS)) }

private fun strength(water: Float) = strengths[min(256, (water * 128).toInt())]

/**
 * A tissue in the hoop, with all the marbles, as it goes on a tick at a time: how far down it is at each point of a grid a centimeter apart, how wet
 * at each point of one twice as fine, and where that has torn, how much it is stretched over all, and where each marble is and how it goes. Only the
 * host works it out, as the tissue numbered [tissue] of a game from [seed], and every screen is shown its [hoop]. A paper that another has been given
 * stays as it is: only a [ticked] or [placed] copy goes on.
 */
internal class Paper private constructor(
    private val seed: Long,
    private val tissue: Int,
    tick: Int,
    private val sag: FloatArray,
    private val water: FloatArray,
    private val torn: BooleanArray,
    private var stretch: Double,
    private val marbles: MutableList<Marble>,
    private val where: Array<Where>,
    private val z: DoubleArray,
    private val falls: DoubleArray,
    private val press: DoubleArray,
    private val carries: DoubleArray,
    private val crack: MutableList<End>,
    private var flow: Double,
    val placed: Int,
) {
    private class End(var across: Double, var up: Double, var way: Double, var isLive: Boolean = true)

    var tick: Int = tick
        private set

    private val knocks = mutableListOf<Int>()
    private val clatter = mutableListOf<TissueHoop.Hit>()
    private val rips = mutableListOf<Int>()

    val isTorn: Boolean get() = crack.isNotEmpty()

    /** Whether nothing moves or falls, nor would tear a whole tissue: that is still only once every marble on it has given up its water. */
    val isStill: Boolean get() = where.indices.none {
        where[it] == Where.FALLING || where[it] == Where.TISSUE && (press[it] > 0 || marbles[it].roll.length > STILL || !isTorn && carries[it] > DRIED)
    } && (isTorn || flow < SETTLED)

    fun isInWater(number: Int) = where[number] == Where.CHANNEL

    /** What every screen is shown of it. */
    val hoop: TissueHoop by lazy { shown() }

    private fun shown() = TissueHoop(
        sag = TissueHoop.sagged(DoubleArray(sag.size) { sag[it].toDouble() }),
        wet = TissueHoop.soaked(DoubleArray(sag.size) { min(1f, water[finely(it % ACROSS * 2, it / ACROSS * 2)]).toDouble() }),
        torn = torn.indices.filter { torn[it] },
        marbles = where.indices.filter { where[it] != Where.CHANNEL }.map { TissueHoop.Marble(it, fine(marbles[it].at.x), fine(marbles[it].at.y), fine(z[it])) },
        tick = tick,
        tissues = tissue,
        placed = placed,
        knocks = knocks.toList(),
        clatter = clatter.toList(),
        rips = rips.toList(),
    )

    private fun copy(placed: Int = this.placed) = Paper(
        seed, tissue, tick, sag.copyOf(), water.copyOf(), torn.copyOf(), stretch, marbles.toMutableList(), where.copyOf(), z.copyOf(), falls.copyOf(),
        press.copyOf(), carries.copyOf(), crack.mapTo(mutableListOf()) { End(it.across, it.up, it.way, it.isLive) }, flow, placed,
    )

    /** With the marble of that [number] set down at [x] and [y], as a [TissueHoop] tells them, [dropped][Tweezers.drop] so hard. */
    fun placed(number: Int, x: Int, y: Int, dropped: Int): Paper = copy(placed = placed + 1).apply {
        marbles[number] = Marble(Vector(x / FINE.toDouble(), y / FINE.toDouble()), Vector(0.0, 0.0))
        where[number] = Where.TISSUE
        carries[number] = WATER
        press[number] = PRESS + HARDER * dropped / Tweezers.HARD
        z[number] = surface(marbles[number].at) + MARBLE
    }

    /** As it is so many ticks on. */
    fun ticked(ticks: Int = 1): Paper = copy().apply { repeat(ticks) { step() } }

    private fun step() {
        knocks.clear()
        clatter.clear()
        rips.clear()
        val random = Random(seed + tissue * 1_000_003L + tick)
        val on = where.indices.filter { where[it] == Where.TISSUE }

        evenOut(on)
        for (step in 1..STEPS) {
            val millis = step * TICK_MILLIS / STEPS

            roll(on, millis)
            if (isTorn) tearOn(random, millis)
            for (each in where.indices) if (where[each] == Where.FALLING) fall(each, random, millis)
            if (where.any { it == Where.FALLING }) scatter(where.indices.filter { where[it] == Where.BASE || where[it] == Where.FALLING && z[it] < LOW }, millis)
        }
        soak(on)
        if (!isTorn) tearFirst(random)
        tick++
    }

    private fun taut() = TAUT + STRETCHES * stretch

    /** The tissue as each point is pulled by its neighbors and pressed by the marbles on it, by guesses that each go so far past where it would settle. Torn paper drops away. */
    private fun evenOut(on: List<Int>) {
        val load = DoubleArray(ACROSS * ACROSS)
        for (each in on) spread(load, inside, ACROSS, APART, marbles[each].at, 1 + press[each])
        val loose = BooleanArray(ACROSS * ACROSS) { isTorn && isTornAround(it % ACROSS, it / ACROSS) }
        val tensions = DoubleArray(ACROSS * ACROSS) { if (loose[it]) LOOSE else taut() * (1 - SLACK * min(1f, water[finely(it % ACROSS * 2, it / ACROSS * 2)])) }

        repeat(SWEEPS) {
            for (point in sag.indices) {
                if (!inside[point] || loose[point]) continue

                var sum = 0.0
                var weight = 0.0
                fun pulled(by: Int) {
                    val pull = (tensions[point] + tensions[by]) / 2
                    if (inside[by]) sum += pull * sag[by]
                    weight += pull
                }
                pulled(point - 1)
                pulled(point + 1)
                pulled(point - ACROSS)
                pulled(point + ACROSS)
                sag[point] += (PAST * ((sum + load[point]) / weight - sag[point])).toFloat()
            }
        }
        for (point in sag.indices) if (inside[point] && loose[point]) sag[point] = min(DROPPED, sag[point] + DROPS * TICK).toFloat()
        // Damped, as the tension it comes of goes on to change the sag it is worked out from
        if (!isTorn) stretch += (stretched() - stretch) / 2
    }

    private fun isTornAround(across: Int, up: Int): Boolean =
        (maxOf(0, 2 * up - 1)..minOf(FINER - 1, 2 * up + 1)).any { b -> (maxOf(0, 2 * across - 1)..minOf(FINER - 1, 2 * across + 1)).any { torn[finely(it, b)] } }

    private fun stretched(): Double {
        fun at(point: Int) = if (inside[point]) sag[point].toDouble() else 0.0
        val slopes = sag.indices.filter { inside[it] }.map { Vector(at(it + 1) - at(it - 1), at(it + ACROSS) - at(it - ACROSS)) * (1 / (2 * APART)) }

        return slopes.sumOf { (it dot it) / 2 } / slopes.size
    }

    private fun surface(at: Vector) = HELD - sample(sag, ACROSS, APART, at)

    /** The marbles on the tissue a step on: downhill but where they stick, off each other and the hoop, and down with it. */
    private fun roll(placed: List<Int>, millis: Int) {
        val on = placed.filter { where[it] == Where.TISSUE }
        for (each in on) {
            val (at, roll) = marbles[each]
            fun down(aside: Vector) = sample(sag, ACROSS, APART, at + aside) - sample(sag, ACROSS, APART, at - aside)
            val slope = Vector(down(Vector(APART / 4, 0.0)), down(Vector(0.0, APART / 4))) * (2 / APART)

            marbles[each] = if (press[each] > 0 || roll.length < STUCK && slope.length < STICKS) Marble(at, Vector(0.0, 0.0)) else marbles[each].pushed((slope * ROLLS - roll * SLOWS) * STEP)
            press[each] = maxOf(0.0, press[each] - STEP * EASES)
        }
        repeat(3) {
            for ((first, one) in on.withIndex()) for (other in on.subList(first + 1, on.size)) {
                val (a, b) = marbles[one].at to marbles[other].at
                if (abs(a.x - b.x) < 2 * MARBLE && abs(a.y - b.y) < 2 * MARBLE && marbles.strike(one, other, 2 * MARBLE, BOUNCE) > HEARD && knocks.size < KNOCKS) knocks += millis
            }
        }
        for (each in on) {
            val moved = marbles[each].at + marbles[each].roll * STEP
            marbles[each] = if (moved.length > ON_TISSUE) Marble(moved.to(ON_TISSUE), marbles[each].roll * OFF_HOOP) else Marble(moved, marbles[each].roll)
            z[each] = surface(marbles[each].at) + MARBLE
        }
    }

    /** A falling marble a step on, which bounces on what it lands on, rolls off the igloo's wall, and is stopped by the base's rim. */
    private fun fall(each: Int, random: Random, millis: Int) {
        var (at, roll) = marbles[each].let { Marble(it.at + it.roll * STEP, it.roll) }
        val out = at.length
        val floor = MARBLE + if (out < PICTURE) PICTURE_UP else if (out < WALL) WALL_UP else CHANNEL_UP

        val was = z[each]
        if (z[each] > floor || falls[each] != 0.0) {
            falls[each] -= PULL * STEP
            z[each] += falls[each] * STEP
        }
        if (z[each] <= floor) {
            // When in the step it came down, as two that land in one step are heard apart
            val into = if (was > z[each]) ((was - floor) / (was - z[each])).coerceIn(0.0, 1.0) else 1.0
            val landed = abs(falls[each])
            z[each] = floor
            if (landed > LANDS) heard(millis - ((1 - into) * TICK_MILLIS / STEPS).roundToInt(), landed)
            if (landed > BOUNCES) {
                falls[each] *= -KEEPS
                roll = roll * ASIDE + Vector(KICK + KICKED * random.nextDouble(), 0.0).spun(2 * PI * random.nextDouble())
            } else {
                falls[each] = 0.0
                roll *= RUBS
                if (roll.length < RESTS) where[each] = Where.BASE
            }
        }
        if (out > INSIDE && out < ON_TOP && z[each] < WALL_UP + MARBLE) at = at.to(INSIDE).also { roll *= BACK }
        if (out > RIMMED) at = at.to(RIMMED).also { roll *= BACK }
        marbles[each] = Marble(at, roll)
    }

    /** Marbles that have come down knocking into each other, which sets going one that lay still. */
    private fun scatter(down: List<Int>, millis: Int) {
        for ((first, one) in down.withIndex()) for (other in down.subList(first + 1, down.size)) {
            val (a, b) = marbles[one].at to marbles[other].at
            if (where[one] == Where.BASE && where[other] == Where.BASE || abs(a.x - b.x) >= 2 * MARBLE || abs(a.y - b.y) >= 2 * MARBLE || abs(z[one] - z[other]) >= 2 * MARBLE) continue

            val met = marbles.strike(one, other, 2 * MARBLE, CLINKS)
            if (met > LANDS) heard(millis, met)
            for (each in listOf(one, other)) if (where[each] == Where.BASE && marbles[each].roll.length > RESTS) where[each] = Where.FALLING
        }
    }

    private fun heard(millis: Int, fast: Double) {
        if (clatter.size < CLATTER) clatter += TissueHoop.Hit(millis, (100 * fast / LOUDEST).roundToInt().coerceIn(1, 100))
    }

    /** The water the marbles on it give up where they are, and all that spreading. */
    private fun soak(on: List<Int>) {
        for (each in on) {
            if (where[each] != Where.TISSUE) continue
            val given = carries[each] * GIVES * TICK
            carries[each] -= given
            spread(water, insideFinely, FINER, FINELY, marbles[each].at, given)
        }

        val flows = FloatArray(water.size)
        flow = 0.0
        for (point in water.indices) {
            if (!insideFinely[point] || water[point] <= 0) continue

            fun into(next: Int) {
                val more = min(water[point], FULL) - min(water[next], FULL)
                if (!insideFinely[next] || more <= 0) return

                val flowing = (more * SPREADS * TICK / (FINELY * FINELY) / 4).toFloat()
                flows[point] -= flowing
                flows[next] += flowing
                flow += flowing
            }
            into(point - 1)
            into(point + 1)
            into(point - FINER)
            into(point + FINER)
        }
        for (point in water.indices) water[point] += flows[point]
    }

    /** How much weight is on each point of the finer grid, and how hard it is pulled there with that. */
    private fun loads() = DoubleArray(FINER * FINER).also { load -> for (each in where.indices) if (where[each] == Where.TISSUE) spread(load, insideFinely, FINER, FINELY, marbles[each].at, 1 + press[each]) }

    private fun stress(point: Int, load: DoubleArray) = (if (torn[point]) LOOSE else taut() * (1 - SLACK * min(1f, water[point]))) * (1 + load[point])

    /** The first point, if any, where it gives way, from which a slit sets off both ways. Only one that bears a marble can. */
    private fun tearFirst(random: Random) {
        val load = loads()
        val point = water.indices.firstOrNull { insideFinely[it] && load[it] > 0 && stress(it, load) > strength(water[it]) } ?: return
        val way = random.nextDouble() * PI

        torn[point] = true
        crack += listOf(End((point % FINER).toDouble(), (point / FINER).toDouble(), way), End((point % FINER).toDouble(), (point / FINER).toDouble(), way + PI))
        rips += TICK_MILLIS
    }

    /** The slit a step on, at each end while the paper ahead is weak enough, and along its edges where marbles weigh on them, and what falls through. */
    private fun tearOn(random: Random, millis: Int) {
        val load = loads()
        val was = torn.count { it }
        var tore = 0
        for (end in crack.filter { it.isLive }) {
            end.way += (random.nextDouble() - 0.5) * WANDERS
            end.across += cos(end.way)
            end.up += sin(end.way)
            val (across, up) = end.across.roundToInt() to end.up.roundToInt()
            val point = finely(across, up)

            when {
                across !in 0 until FINER || up !in 0 until FINER || !insideFinely[point] -> end.isLive = false
                torn[point] -> Unit
                TIP * stress(point, load) > strength(water[point]) -> torn[point] = true.also { tore++ }
                else -> end.isLive = false
            }
        }
        val giving = water.indices.filter { point ->
            insideFinely[point] && !torn[point] && load[point] > UNDER && (torn[point - 1] || torn[point + 1] || torn[point - FINER] || torn[point + FINER]) &&
                EDGE * stress(point, load) > strength(water[point])
        }
        for (point in giving) torn[point] = true
        if ((was + tore + giving.size) / CRACKLE > was / CRACKLE && rips.size < RIPS) rips += millis

        for (each in where.indices) if (where[each] == Where.TISSUE && isHoleUnder(marbles[each].at)) {
            where[each] = Where.FALLING
            falls[each] = -THROUGH
        }
    }

    private fun isHoleUnder(at: Vector): Boolean {
        val (across, up) = floor((at.x + HOOP) / FINELY).toInt() to floor((at.y + HOOP) / FINELY).toInt()

        return (across..across + 1).any { a -> (up..up + 1).any { b -> a in 0 until FINER && b in 0 until FINER && torn[finely(a, b)] } }
    }

    companion object {
        fun fresh(seed: Long, tissue: Int) = Paper(
            seed, tissue, 0, FloatArray(ACROSS * ACROSS), FloatArray(FINER * FINER), BooleanArray(FINER * FINER), 0.0, MutableList(ALL) { Marble(TissueHoop.slot(it), Vector(0.0, 0.0)) },
            Array(ALL) { Where.CHANNEL }, DoubleArray(ALL) { CHANNEL_UP + MARBLE }, DoubleArray(ALL), DoubleArray(ALL), DoubleArray(ALL), mutableListOf(), 0.0, 0,
        )
    }
}

private fun finely(across: Int, up: Int) = up * FINER + across

private fun fine(centimeters: Double) = (centimeters * FINE).roundToInt()

/** What a field of a grid so many points a side, so far apart, is at a point, as the four around it have it. */
private fun sample(field: FloatArray, side: Int, apart: Double, at: Vector): Double {
    val across = ((at.x + HOOP) / apart).coerceIn(0.0, side - 1.001)
    val up = ((at.y + HOOP) / apart).coerceIn(0.0, side - 1.001)
    val point = floor(up).toInt() * side + floor(across).toInt()
    val (u, v) = across - floor(across) to up - floor(up)

    return field[point] * (1 - u) * (1 - v) + field[point + 1] * u * (1 - v) + field[point + side] * (1 - u) * v + field[point + side + 1] * u * v
}

/** So much more of a field at a point, shared among the four around it that are [inside]. */
private fun spread(field: DoubleArray, inside: BooleanArray, side: Int, apart: Double, at: Vector, amount: Double) =
    shared(side, apart, at) { point, share -> if (inside[point]) field[point] += amount * share }

private fun spread(field: FloatArray, inside: BooleanArray, side: Int, apart: Double, at: Vector, amount: Double) =
    shared(side, apart, at) { point, share -> if (inside[point]) field[point] += (amount * share).toFloat() }

private fun shared(side: Int, apart: Double, at: Vector, put: (point: Int, share: Double) -> Unit) {
    val (across, up) = (at.x + HOOP) / apart to (at.y + HOOP) / apart
    val (a, b) = floor(across).toInt() to floor(up).toInt()
    val (u, v) = across - a to up - b

    fun put(across: Int, up: Int, share: Double) {
        if (across in 0 until side && up in 0 until side) put(up * side + across, share)
    }
    put(a, b, (1 - u) * (1 - v))
    put(a + 1, b, u * (1 - v))
    put(a, b + 1, (1 - u) * v)
    put(a + 1, b + 1, u * v)
}

/** How many papers worked out are kept, for the next few asked for. */
private const val KEPT = 8

/**
 * A tissue as the marble of that [number] was set on it at [x] and [y], [dropped][Tweezers.drop] so hard, [after] so many ticks of it as it was laid
 * [before], or else the fresh one numbered [tissue] of a game from [seed]. Two are alike that were laid alike. Only the paper as it was laid is kept:
 * that of any tick since is worked out from it as it is asked for, so that a game that keeps all its states keeps only one paper for each marble.
 */
data class Laid(val seed: Long, val tissue: Int, val before: Laid? = null, val after: Int = 0, val number: Int = 0, val x: Int = 0, val y: Int = 0, val drop: Int = 0) {
    /** The tick of the tissue it was laid at, and the marbles on it by then. */
    val tick: Int = (before?.tick ?: 0) + after
    val numbers: Set<Int> = before?.let { it.numbers + number }.orEmpty()

    private val laid: Paper by lazy { before?.at(after)?.placed(number, x, y, drop) ?: Paper.fresh(seed, tissue) }

    /** The paper so many [ticks] after it was laid. */
    internal fun at(ticks: Int): Paper = synchronized(worked) {
        worked[this to ticks] ?: (worked.entries.filter { it.key.first == this && it.key.second < ticks }.maxByOrNull { it.key.second }?.value ?: laid).let { from ->
            from.ticked(tick + ticks - from.tick).also { worked[this to ticks] = it }
        }
    }

    private val hashed = listOf(seed, tissue, before, after, number, x, y, drop).hashCode()

    override fun hashCode() = hashed

    private val told: String by lazy { before?.let { "$it, $number at $x $y by $drop after $after" } ?: "tissue $tissue of $seed" }

    override fun toString() = told

    private companion object {
        /** The last few papers worked out, by what they were laid as and the ticks since, for those asked for over and over: alike for alike games, as a twin's. */
        val worked = object : LinkedHashMap<Pair<Laid, Int>, Paper>(KEPT, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Laid, Int>, Paper>) = size > KEPT
        }
    }
}
