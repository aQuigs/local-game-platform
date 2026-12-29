package com.sqftware.gamenight.games.thinice

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.exp
import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.exact.pow
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Recent
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.TissueHoop.Companion.ACROSS
import com.sqftware.gamenight.table.TissueHoop.Companion.ALL
import com.sqftware.gamenight.table.TissueHoop.Companion.FINE
import com.sqftware.gamenight.table.TissueHoop.Companion.FINER
import com.sqftware.gamenight.table.TissueHoop.Companion.HELD
import com.sqftware.gamenight.table.TissueHoop.Companion.HOOP
import com.sqftware.gamenight.table.TissueHoop.Companion.MARBLE
import com.sqftware.gamenight.table.TissueHoop.Companion.ON_TISSUE
import com.sqftware.gamenight.table.TissueHoop.Companion.fine
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.strike
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

// All in centimeters and seconds, where a marble weighs 1, matched to films of the toy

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
private const val STRONG = 23.5
private const val SOAKED = 0.1
private const val WEAKENS = 0.15
private const val TIP = 4.5
private const val EDGE = 2.2
private const val UNDER = 0.15

/** How a slit wanders as it runs, how fast torn paper drops away, and how far. */
private const val WANDERS = 0.7
private const val DROPS = 30.0
private const val DROPPED = 6.0

/**
 * How fast a marble rolls downhill, how much of its speed it loses each second, how much it keeps of a knock and of meeting the hoop, and on how shallow a
 * slope one going so slowly stays put, as the soft paper holds it back however fast it goes.
 */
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
 * fell from the tissue, how much of that and of its speed aside it keeps, and how fast it then goes aside, at least and more. A hit is heard as loud as
 * the square of how fast it came, so a marble's own later bounces are much quieter than its first, and only so loud in the water of the channel. One
 * rolling on the base slows by so much each second, till it stops as a marble does, more in the water, and clicks on what it meets from so fast.
 */
private const val PULL = 981.0
private const val THROUGH = 10.0
private const val LANDS = 5.0
private const val BOUNCES = 15.0
private const val LOUDEST = 170.0
private const val WATERED = 0.3
private const val KEEPS = 0.45
private const val ASIDE = 0.5
private const val KICK = 6.0
private const val KICKED = 14.0
private const val STOPS = 4.0
private const val WADES = 0.9
private const val CLICKS = 0.5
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

/**
 * How fast a marble meets another on the tissue to be heard, and to be heard as loud as recorded, how near the middles are of two that touch, or all but,
 * and how fast one set down then meets the other, lowered still in the tweezers and dropped from their tips as hard as any. Only that is heard of a marble
 * set down: the tissue takes up the rest.
 */
private const val HEARD = 4.0
private const val KNOCKED = 30.0
private const val TOUCHING = 2 * MARBLE + 0.1
private const val LOWERED = 5.0
private const val THROWN = 70.0

/**
 * How slowly a marble has to be going to lie still, as one jostled among others does by a millimeter or so, and how much water it still carries and how
 * little the water spreads, when the tissue lies still. Water spreading so slowly only creeps on a little at its edge for many seconds, and no tissue
 * played at random has torn once it was so.
 */
private const val STILL = 2.0
private const val DRIED = 0.05
private const val SETTLED = 0.5

/** How many points of the finer grid tear for each crackle heard. */
private const val CRACKLE = 7

/** How many crackles a tick has at most, and how close together in milliseconds two hits are heard as one, so a tick has only a few. */
private const val RIPS = 4
private const val AS_ONE = 20

private enum class Where { CHANNEL, TISSUE, FALLING, BASE }

/** The points beside, before and behind one of the tissue's grid. */
private val Neighbors = intArrayOf(-1, 1, -ACROSS, ACROSS)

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
) {
    private class End(var across: Double, var up: Double, var way: Double, var isLive: Boolean = true)

    var tick: Int = tick
        private set

    private val knocks = mutableListOf<TissueHoop.Hit>()
    private val clatter = mutableListOf<TissueHoop.Hit>()
    private val rips = mutableListOf<Int>()

    /** The marbles on it. */
    private val on: List<Int> get() = where.indices.filter { where[it] == Where.TISSUE }

    /** How many marbles have been set down on it. */
    val placed: Int get() = where.count { it != Where.CHANNEL }

    val isTorn: Boolean get() = crack.isNotEmpty()

    /** Whether nothing moves or falls, and it tears no further, nor would start to: a whole one is still only once every marble on it has given up its water. */
    val isStill: Boolean get() = where.indices.none {
        where[it] == Where.FALLING || where[it] == Where.TISSUE && (press[it] > 0 || marbles[it].roll.length > STILL || !isTorn && carries[it] > DRIED)
    } && if (isTorn) crack.none { it.isLive } else flow < SETTLED

    fun isInWater(number: Int) = where[number] == Where.CHANNEL

    /** Whether a marble set down still presses on it. */
    val isPressing: Boolean get() = on.any { press[it] > 0 }

    /** What every screen is shown of it. */
    val hoop: TissueHoop by lazy { shown() }

    private fun shown() = TissueHoop(
        sag = TissueHoop.sagged(DoubleArray(sag.size) { sag[it].toDouble() }),
        wet = TissueHoop.soaked(DoubleArray(sag.size) { min(1f, water[finely(it % ACROSS * 2, it / ACROSS * 2)]).toDouble() }),
        torn = torn.indices.filter { torn[it] },
        marbles = where.indices.filter { where[it] != Where.CHANNEL }.map { TissueHoop.Marble(it, fine(marbles[it].at.x), fine(marbles[it].at.y), fine(z[it])) },
        tick = tick,
        tissues = tissue,
        knocks = knocks.toList(),
        clatter = clatter.toList(),
        rips = rips.toList(),
    )

    private fun copy() = Paper(
        seed, tissue, tick, sag.copyOf(), water.copyOf(), torn.copyOf(), stretch, marbles.toMutableList(), where.copyOf(), z.copyOf(), falls.copyOf(),
        press.copyOf(), carries.copyOf(), crack.mapTo(mutableListOf()) { End(it.across, it.up, it.way, it.isLive) }, flow,
    )

    /** With the marble of that [number] set down at [x] and [y], as a [TissueHoop] tells them, [dropped][Tweezers.drop] so hard. */
    fun placed(number: Int, x: Int, y: Int, dropped: Int): Paper = copy().apply {
        marbles[number] = Marble(Vector(x / FINE.toDouble(), y / FINE.toDouble()), Vector.NONE)
        where[number] = Where.TISSUE
        carries[number] = WATER
        press[number] = PRESS + HARDER * dropped / Tweezers.HARD
        z[number] = surface(marbles[number].at) + MARBLE
        val touches = on.any { it != number && (marbles[it].at - marbles[number].at).length < TOUCHING }
        if (touches) knocks.hear(0, knock(LOWERED + (THROWN - LOWERED) * dropped / Tweezers.HARD))
    }

    /** As it is so many ticks on. */
    fun ticked(ticks: Int = 1): Paper = copy().apply { repeat(ticks) { step() } }

    private fun step() {
        knocks.clear()
        clatter.clear()
        rips.clear()
        val random = Random(seed + tissue * 1_000_003L + tick)

        evenOut()
        for (step in 1..STEPS) {
            val millis = step * TICK_MILLIS / STEPS

            roll(millis)
            if (isTorn) tearOn(random, millis)
            for (each in where.indices) if (where[each] == Where.FALLING) fall(each, random, millis)
            if (where.any { it == Where.FALLING }) scatter(where.indices.filter { where[it] == Where.BASE || where[it] == Where.FALLING && z[it] < LOW }, millis)
        }
        soak()
        if (!isTorn) tearFirst(random)
        tick++
    }

    /** How hard it is pulled where it is so wet. */
    private fun tension(water: Float) = (TAUT + STRETCHES * stretch) * (1 - SLACK * min(1f, water))

    /** The tissue as each point is pulled by its neighbors and pressed by the marbles on it, by guesses that each go so far past where it would settle. Torn paper drops away. */
    private fun evenOut() {
        val load = DoubleArray(ACROSS * ACROSS)
        for (each in on) spread(load, inside, ACROSS, APART, marbles[each].at, 1 + press[each])
        val loose = BooleanArray(ACROSS * ACROSS) { isTorn && isTornAround(it % ACROSS, it / ACROSS) }
        val tensions = DoubleArray(ACROSS * ACROSS) { if (loose[it]) LOOSE else tension(water[finely(it % ACROSS * 2, it / ACROSS * 2)]) }

        repeat(SWEEPS) {
            for (point in sag.indices) {
                if (!inside[point] || loose[point]) continue

                var sum = 0.0
                var weight = 0.0
                for (by in Neighbors) {
                    val pull = (tensions[point] + tensions[point + by]) / 2
                    if (inside[point + by]) sum += pull * sag[point + by]
                    weight += pull
                }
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
        var sum = 0.0
        for (point in sag.indices) if (inside[point]) {
            val aside = (at(point + 1) - at(point - 1)) * (1 / (2 * APART))
            val ahead = (at(point + ACROSS) - at(point - ACROSS)) * (1 / (2 * APART))
            sum += (aside * aside + ahead * ahead) / 2
        }

        return sum / inside.count { it }
    }

    private fun surface(at: Vector) = HELD - sample(sag, ACROSS, APART, at)

    /**
     * The marbles on the tissue a step on: downhill but where they stick, off each other and the hoop, and down with it. One resting against another
     * is held up by it, as glass is, rather than pulled into it over and over, which would rattle for ever.
     */
    private fun roll(millis: Int) {
        val on = this.on
        for (each in on) {
            val (at, roll) = marbles[each]
            fun down(aside: Vector) = sample(sag, ACROSS, APART, at + aside) - sample(sag, ACROSS, APART, at - aside)
            val slope = on.fold(Vector(down(Vector(APART / 4, 0.0)), down(Vector(0.0, APART / 4))) * (2 / APART)) { slope, other ->
                val near = marbles[other].at
                if (other == each || abs(near.x - at.x) >= TOUCHING || abs(near.y - at.y) >= TOUCHING) return@fold slope

                val toward = near - at
                if (toward.length >= TOUCHING || slope dot toward <= 0) slope else slope - toward * ((slope dot toward) / (toward dot toward))
            }

            val rolled = roll + (slope * ROLLS - roll * SLOWS) * STEP
            marbles[each] = Marble(at, if (press[each] > 0 || roll.length < STUCK && slope.length < STICKS) Vector.NONE else rolled.to(maxOf(0.0, rolled.length - STICKS * ROLLS * STEP)))
            press[each] = maxOf(0.0, press[each] - STEP * EASES)
        }
        repeat(3) {
            for ((first, one) in on.withIndex()) for (other in on.subList(first + 1, on.size)) {
                val (a, b) = marbles[one].at to marbles[other].at
                val met = if (abs(a.x - b.x) < 2 * MARBLE && abs(a.y - b.y) < 2 * MARBLE) marbles.strike(one, other, 2 * MARBLE, BOUNCE) else 0.0
                if (met > HEARD) knocks.hear(millis, knock(met))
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
            if (landed > LANDS) heard(millis - ((1 - into) * TICK_MILLIS / STEPS).roundToInt(), landed, isWet = out > WALL)
            if (landed > BOUNCES) {
                falls[each] *= -KEEPS
                roll = roll * ASIDE + Vector(KICK + KICKED * random.nextDouble(), 0.0).spun(2 * PI * random.nextDouble())
            } else {
                falls[each] = 0.0
                roll *= if (out > WALL) WADES else max(0.0, 1 - STOPS * STEP / roll.length)
                if (roll.length < RESTS) where[each] = Where.BASE
            }
        }
        if (out > INSIDE && out < ON_TOP && z[each] < WALL_UP + MARBLE || out > RIMMED) {
            if (roll.length > CLICKS) heard(millis, roll.length, isWet = out > WALL)
            at = at.to(if (out > RIMMED) RIMMED else INSIDE)
            roll *= BACK
        }
        marbles[each] = Marble(at, roll)
    }

    /** Marbles that have come down knocking into each other, which sets going one that lay still. */
    private fun scatter(down: List<Int>, millis: Int) {
        for ((first, one) in down.withIndex()) for (other in down.subList(first + 1, down.size)) {
            val (a, b) = marbles[one].at to marbles[other].at
            if (where[one] == Where.BASE && where[other] == Where.BASE || abs(a.x - b.x) >= 2 * MARBLE || abs(a.y - b.y) >= 2 * MARBLE || abs(z[one] - z[other]) >= 2 * MARBLE) continue

            val met = marbles.strike(one, other, 2 * MARBLE, CLINKS)
            if (met > CLICKS) heard(millis, met, isWet = a.length > WALL)
            for (each in listOf(one, other)) if (where[each] == Where.BASE && marbles[each].roll.length > RESTS) where[each] = Where.FALLING
        }
    }

    /** A marble landing on the base so [fast], or in the water of the channel where [isWet]. */
    private fun heard(millis: Int, fast: Double, isWet: Boolean) = clatter.hear(millis, (100 * pow(fast / LOUDEST, 2.0) * (if (isWet) WATERED else 1.0)).roundToInt())

    /** How loud a marble meeting another on the tissue so fast is heard. */
    private fun knock(fast: Double) = (100 * fast / KNOCKED).roundToInt()

    /** A hit so [loud], heard as one with any other so soon before or after it, as the ear hears them, only as loud as the louder. */
    private fun MutableList<TissueHoop.Hit>.hear(millis: Int, loud: Int) {
        val hit = TissueHoop.Hit(millis, loud.coerceIn(1, 100))
        val near = indexOfFirst { abs(it.at - millis) < AS_ONE }

        if (near < 0) this += hit else if (this[near].loud < hit.loud) this[near] = hit.copy(at = this[near].at)
    }

    /** The water the marbles on it give up where they are, and all that spreading. */
    private fun soak() {
        for (each in on) {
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
    private fun loads() = DoubleArray(FINER * FINER).also { load -> for (each in on) spread(load, insideFinely, FINER, FINELY, marbles[each].at, 1 + press[each]) }

    private fun stress(point: Int, load: DoubleArray) = (if (torn[point]) LOOSE else tension(water[point])) * (1 + load[point])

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
        for (end in crack.filter { it.isLive }) {
            end.way += (random.nextDouble() - 0.5) * WANDERS
            end.across += cos(end.way)
            end.up += sin(end.way)
            val (across, up) = end.across.roundToInt() to end.up.roundToInt()
            val point = finely(across, up)

            when {
                across !in 0 until FINER || up !in 0 until FINER || !insideFinely[point] -> end.isLive = false
                torn[point] -> Unit
                TIP * stress(point, load) > strength(water[point]) -> torn[point] = true
                else -> end.isLive = false
            }
        }
        val giving = water.indices.filter { point ->
            insideFinely[point] && !torn[point] && load[point] > UNDER && (torn[point - 1] || torn[point + 1] || torn[point - FINER] || torn[point + FINER]) &&
                EDGE * stress(point, load) > strength(water[point])
        }
        for (point in giving) torn[point] = true
        if (torn.count { it } / CRACKLE > was / CRACKLE && rips.size < RIPS) rips += millis

        for (each in on) if (isHoleUnder(marbles[each].at)) {
            where[each] = Where.FALLING
            falls[each] = -THROUGH
        }
    }

    private fun isHoleUnder(at: Vector): Boolean {
        val (across, up) = floor((at.x + HOOP) / FINELY).toInt() to floor((at.y + HOOP) / FINELY).toInt()

        return (across..across + 1).any { a -> (up..up + 1).any { b -> torn[finely(a, b)] } }
    }

    companion object {
        fun fresh(seed: Long, tissue: Int) = Paper(
            seed, tissue, 0, FloatArray(ACROSS * ACROSS), FloatArray(FINER * FINER), BooleanArray(FINER * FINER), 0.0, MutableList(ALL) { Marble(TissueHoop.slot(it), Vector.NONE) },
            Array(ALL) { Where.CHANNEL }, DoubleArray(ALL) { CHANNEL_UP + MARBLE }, DoubleArray(ALL), DoubleArray(ALL), DoubleArray(ALL), mutableListOf(), 0.0,
        )
    }
}

private fun finely(across: Int, up: Int) = up * FINER + across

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

    put(b * side + a, (1 - u) * (1 - v))
    put(b * side + a + 1, u * (1 - v))
    put((b + 1) * side + a, (1 - u) * v)
    put((b + 1) * side + a + 1, u * v)
}

/** How many papers worked out are kept, for the next few asked for, and how many of every so many ticks, so that none is ever worked out from far back. */
private const val KEPT = 8
private const val MARKED = 64
private const val MARK = 16

/**
 * A tissue as the marble of that [number] was set on it at [x] and [y], [dropped][Tweezers.drop] so hard, [after] so many ticks of it as it was laid
 * [before], or else the fresh one numbered [tissue] of a game from [seed]. Two are alike that were laid alike. Only the paper as it was laid is kept:
 * that of any tick since is worked out from it as it is asked for, so that a game that keeps all its states keeps only one paper for each marble.
 */
@Serializable
data class Laid(val seed: Long, val tissue: Int, val before: Laid? = null, val after: Int = 0, val number: Int = 0, val x: Int = 0, val y: Int = 0, val drop: Int = 0) {
    /** The tick of the tissue it was laid at, and the marbles on it by then. */
    @Transient
    val tick: Int = (before?.tick ?: 0) + after
    @Transient
    val numbers: Set<Int> = before?.let { it.numbers + number }.orEmpty()

    private val laid: Paper by lazy { before?.at(after)?.placed(number, x, y, drop) ?: Paper.fresh(seed, tissue) }

    /** The paper so many [ticks] after it was laid. */
    internal fun at(ticks: Int): Paper = synchronized(lock) {
        worked[this to ticks] ?: run {
            var paper = worked[this to ticks - 1] ?: (worked.all.entries + marks.all.entries).filter { it.key.first == this && it.key.second < ticks }.maxByOrNull { it.key.second }?.value ?: laid
            while (paper.tick < tick + ticks) {
                paper = paper.ticked(minOf(tick + ticks, (paper.tick - tick) / MARK * MARK + MARK + tick) - paper.tick)
                if ((paper.tick - tick) % MARK == 0) marks[this to paper.tick - tick] = paper
            }
            paper.also { worked[this to ticks] = it }
        }
    }

    @Transient
    private val hashed = listOf(seed, tissue, before, after, number, x, y, drop).hashCode()

    override fun hashCode() = hashed

    private val told: String by lazy { before?.let { "$it, $number at $x $y by $drop after $after" } ?: "tissue $tissue of $seed" }

    override fun toString() = told

    private companion object {
        /** The last few papers worked out, by what they were laid as and the ticks since, for those asked for over and over: alike for alike games, as a twin's. */
        val worked = Recent<Pair<Laid, Int>, Paper>(KEPT)
        val marks = Recent<Pair<Laid, Int>, Paper>(MARKED)
        val lock = SynchronizedObject()
    }
}
