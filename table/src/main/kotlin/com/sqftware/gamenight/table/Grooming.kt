package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.hypot
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// Lengths are in millimeters, and all of it is tuned by a film of the toy, where a magnet carried from the heap to the top of the head loses about a fifth of its hair

/** How far a magnet reaches, how far from it a filing is that it has let go of for good, how deep under it they lie, and how hard it pulls. */
private const val REACH = 9.5
private const val FORGETS = 12.5
private const val UNDER = 4.2
private const val PULL = 13000.0

/** How near its tip a filing surely goes along with a magnet, about, and what part of those it comes to are wedged under the rest and stay. */
private const val HOLDS = 6.5
private const val STAYS = 0.33

/** How far a magnet goes in a step, and how many steps it takes at most to get to the next point, and to gather what it is put down by. */
private const val STEP = 0.85
private const val MOST = 4
private const val GATHERS = 36

/** How near two filings push or cling to each other, how many are looked at in a cell so large for all that are there, how many cells there are across what a magnet may reach, with one more on every side, and how hard they push side by side and cling end to end, which is what makes them bristle. */
private const val NEAR = 0.8
private const val LOOKS = 2
private const val CELLS = 36
private const val PUSH = 40.0
private const val CLING = 35.0

/** What pull a filing stays put under, how far it slides in a step for each more, and at most. */
private const val GRIP = 5.2
private const val SLIPS = 0.0133
private const val FASTEST = 2.2

/** How much of the way a filing turns toward a strong pull in a step, and how far past or short of it they each point. */
private const val TURNS = 0.4
private const val LEANS = 0.9

/** In how many strands hair hangs behind a magnet, how far that goes, about, between two tufts that break off, and what part of the way they come around to how it goes with each millimeter. */
private const val STRANDS = 11
private const val SHEDS = 7.0
private const val EASES = 0.09

/** Where the lid is pinched down to the card, over the nose, and how far around that and how near an edge no filing gets. */
private const val NOSE_X = 34.6
private const val NOSE_Y = 48.6
private const val NOSE = 1.7
private const val RIM = 0.25

/** Numbers from 0 to 1 that look random, which are the same from one [seed] on every device. */
private class Chance(seed: Int) {
    private var state = (seed xor 0x5bd1e995) * -0x61c8864f

    fun next(): Double {
        state += 0x6d2b79f5
        var mixed = (state xor (state ushr 15)) * (state or 1)
        mixed = mixed xor (mixed + (mixed xor (mixed ushr 7)) * (mixed or 61))

        return (mixed xor (mixed ushr 14)).toUInt().toDouble() / 4294967296.0
    }
}

/** A hand's magnet, where it was put down last. */
class Magnet internal constructor(private val hand: Int) {
    var isDown: Boolean = false
        internal set
    var x: Double = 0.0
        internal set
    var y: Double = 0.0
        internal set

    /** Tells this stroke of it from any other. */
    var stroke: Int = 0
        private set

    internal var dx = 0.0
    internal var dy = 0.0

    /** Which way it has been going, and how much of its length the hair hangs behind it. */
    internal var wayX = 0.0
    internal var wayY = 0.0
    internal var trails = 0.0

    /** How far it goes until the next tuft breaks off, for how much farther this one does, and where that is behind it and how thick. */
    internal var until = 0.0
    internal var sheds = 0.0
    internal var back = 0.0
    internal var aside = 0.0
    internal var thick = 0.0

    /** Which half of the filings push and cling in this step. */
    internal var turn = 0

    private var chance = Chance(0)

    internal fun next() = chance.next()

    internal fun put(x: Double, y: Double) {
        stroke = floor(x * 16).toInt() * 4099 + floor(y * 16).toInt() * 17 + hand + 1
        chance = Chance(stroke)
        isDown = true
        this.x = x
        this.y = y
        wayX = 0.0
        wayY = 0.0
        trails = 0.0
        sheds = 0.0
        turn = 0
        until = SHEDS * next()
    }
}

/**
 * The iron filings under the clear lid of a [Filings] card, as the magnets of all who draw on it leave them, one [step] at a time. What they do
 * is one [Drawing], and the same one leaves every filing in the same place on every device, to the last bit, so nobody has to be told where
 * they are: it goes by the way the magnets went and never by how long they took, and its numbers are only added, multiplied and divided or
 * their roots taken, and kept as floats. The page's grooming.js comes to the same, or what friends see at one card is no longer the same.
 */
class Grooming(sheet: Int) {
    /** Where each filing is, and which way it points. */
    val x = FloatArray(COUNT)
    val y = FloatArray(COUNT)
    val c = FloatArray(COUNT)
    val s = FloatArray(COUNT)

    /** The hand whose magnet last moved each, or [NOBODY]. */
    val by = ByteArray(COUNT) { NOBODY }

    /** The stroke of the magnet that each is near, whether it stays behind all the same, and else how surely it goes along with that. */
    private val stroke = IntArray(COUNT)
    private val stays = BooleanArray(COUNT)
    private val goes = FloatArray(COUNT)

    private val grip = FloatArray(COUNT)

    // Where in the hair that hangs behind a magnet each goes: how far back, and how far aside
    private val tail = FloatArray(COUNT)
    private val fan = FloatArray(COUNT)

    private val magnets = mutableMapOf<Int, Magnet>()
    private val waiting = ArrayDeque<Int>()

    /** How many steps the entry has left that is under way. */
    private var left = 0

    // Only within a step: those its magnet reaches, with the pull on each and its cell, and where those in each cell were before any moved
    private val near = IntArray(COUNT)
    private val pullX = DoubleArray(COUNT)
    private val pullY = DoubleArray(COUNT)
    private val cell = IntArray(COUNT)
    private val first = IntArray(CELLS * CELLS + 2)
    private val wasX = DoubleArray(COUNT)
    private val wasY = DoubleArray(COUNT)

    /** How many the last step reached. */
    private var reached = 0

    init {
        val chance = Chance(sheet)
        val strands = List(STRANDS) { 3.5 + 6.5 * chance.next() to (it - 5) * 0.11 + (chance.next() - 0.5) * 0.12 }

        for (i in 0 until COUNT) {
            val (long, lean) = strands[floor(chance.next() * STRANDS).toInt()]
            val far = chance.next()
            tail[i] = (far * sqrt(sqrt(far)) * long).toFloat()
            fan[i] = (tail[i] * lean + (chance.next() - 0.5) * 2.4).toFloat()

            // Heaped along the bottom, a little higher left of the middle
            val across = chance.next()
            val slope = across * 2 - 0.8
            x[i] = (RIM + across * (WIDE - 2 * RIM)).toFloat()
            y[i] = (HIGH - RIM - (12.5 - 3 * slope * slope) * chance.next()).toFloat()

            val toC = chance.next() * 2 - 1
            val toS = chance.next() * 2 - 1
            point(i, toC, toS)

            val firm = chance.next()
            grip[i] = (0.6 + firm * sqrt(firm) * 0.9).toFloat()
        }
    }

    val isWaiting: Boolean get() = waiting.isNotEmpty()

    /** How many entries it has yet to do. */
    val waits: Int get() = waiting.size

    fun magnet(hand: Int): Magnet? = magnets[hand]

    /** Has an [entry] of the drawing done after all before it. */
    fun add(entry: Int) {
        waiting += entry
    }

    /** Does a step of the first entry that waits, and says whose it is once that is all of it. */
    fun step(): Int? {
        val entry = waiting.first()
        val hand = Drawing.handOf(entry)
        val point = Drawing.doneBy(entry)
        val magnet = magnets.getOrPut(hand) { Magnet(hand) }

        reached = 0
        if (point < 0) {
            lift(magnet)
        } else {
            val toX = point / Drawing.SIDE * WIDE / (Drawing.SIDE - 1)
            val toY = point % Drawing.SIDE * HIGH / (Drawing.SIDE - 1)
            if (!magnet.isDown) {
                magnet.put(toX, toY)
                left = GATHERS
            } else if (left == 0) {
                val dx = toX - magnet.x
                val dy = toY - magnet.y
                left = ceil(sqrt(dx * dx + dy * dy) / STEP).toInt().coerceIn(1, MOST)
            }

            magnet.dx = (toX - magnet.x) / left
            magnet.dy = (toY - magnet.y) / left
            magnet.x += magnet.dx
            magnet.y += magnet.dy
            shed(magnet)
            comb(magnet, hand.toByte())
            left--
        }
        if (left > 0) return null

        waiting.removeFirst()
        return hand
    }

    /** Tells of each filing that the last step reached. */
    internal inline fun eachReached(of: (Int) -> Unit) {
        for (k in 0 until reached) of(near[k])
    }

    /** Whether the filing at [i] goes along with that [magnet], and so how much of the way it goes: all of it is 1. */
    fun goesWith(magnet: Magnet, i: Int): Float = if (stroke[i] == magnet.stroke && !stays[i]) goes[i] else 0f

    /** Whether the filing at [i] is just as in [other]. */
    internal fun isAs(other: Grooming, i: Int) = x[i] == other.x[i] && y[i] == other.y[i] && c[i] == other.c[i] && s[i] == other.s[i] && stroke[i] == other.stroke[i] && stays[i] == other.stays[i]

    /** Has the filing at [i] be as in [other]. */
    internal fun take(other: Grooming, i: Int) {
        x[i] = other.x[i]
        y[i] = other.y[i]
        c[i] = other.c[i]
        s[i] = other.s[i]
        by[i] = other.by[i]
        stroke[i] = other.stroke[i]
        stays[i] = other.stays[i]
        goes[i] = other.goes[i]
    }

    private fun lift(magnet: Magnet) {
        if (magnet.isDown) for (i in 0 until COUNT) if (stroke[i] == magnet.stroke) stroke[i] = 0
        magnet.isDown = false
    }

    /** What a magnet drags breaks off behind it in small tufts, as in the films, and not as an even dust. */
    private fun shed(magnet: Magnet): Unit = with(magnet) {
        val far = sqrt(dx * dx + dy * dy)
        if (far == 0.0) return

        val ease = min(1.0, far * EASES)
        val aheadX = dx / far
        val aheadY = dy / far
        wayX += (aheadX - wayX) * ease
        wayY += (aheadY - wayY) * ease
        trails += (1 - trails) * ease

        until -= far
        if (until <= 0) {
            val long = next()
            sheds = 0.8 + 4.5 * long * sqrt(long)
            until = sheds + SHEDS * (0.35 + 1.3 * next())
            back = 4 + 3 * next()
            aside = (next() - 0.5) * 6
            thick = 0.35 + 0.75 * next()
        }
        if (sheds <= 0) return

        sheds -= far
        aside += (next() - 0.5) * 0.5
        val atX = x - aheadX * back - aheadY * aside
        val atY = y - aheadY * back + aheadX * aside
        for (i in 0 until COUNT) {
            val overX = this@Grooming.x[i] - atX
            val overY = this@Grooming.y[i] - atY

            if (overX * overX + overY * overY < thick * thick && this@Grooming.stroke[i] == stroke && next() < 0.5) stays[i] = true
        }
    }

    private fun comb(magnet: Magnet, hand: Byte) {
        val dx = magnet.dx
        val dy = magnet.dy
        val left = floor((magnet.x - dx) / NEAR).toInt() - CELLS / 2
        val top = floor((magnet.y - dy) / NEAR).toInt() - CELLS / 2

        reached = reach(magnet, left, top)
        magnet.turn = magnet.turn xor 1

        for (k in 0 until reached) {
            val i = near[k]
            val pull = sqrt(pullX[k] * pullX[k] + pullY[k] * pullY[k])
            val ux = if (pull > 0) pullX[k] / pull else 0.0
            val uy = if (pull > 0) pullY[k] / pull else 0.0
            val strong = min(1.0, pull / 12)

            if (pull > 1.5) {
                val lean = (grip[i] - 1.0) * LEANS
                val toC = ux - uy * lean
                val toS = uy + ux * lean
                // To whichever way it is nearer, since either end of it will do
                val share = if (toC * c[i] + toS * s[i] < 0) -strong * TURNS else strong * TURNS
                point(i, c[i] * (1 - strong * TURNS) + toC * share, s[i] * (1 - strong * TURNS) + toS * share)
            }
            if (stays[i]) continue

            var forceX = pullX[k]
            var forceY = pullY[k]
            // Every other one a step, which is enough and half the work
            if (i and 1 == magnet.turn) {
                val column = floor(x[i] / NEAR - 0.5).toInt() - left
                val row = floor(y[i] / NEAR - 0.5).toInt() - top

                // The four cells around the corner it is nearest to have all that is close enough to matter
                for (at in 0 until 4) {
                    val beside = column + (at and 1) + CELLS * (row + (at shr 1))
                    val start = first[beside]
                    val end = first[beside + 1]
                    val each = max(1.0, (end - start).toDouble() / LOOKS)

                    for (other in start until min(end, start + LOOKS)) {
                        val awayX = x[i] - wasX[other]
                        val awayY = y[i] - wasY[other]
                        val far = awayX * awayX + awayY * awayY
                        if (far >= NEAR * NEAR || far < 1e-9) continue

                        val long = sqrt(far)
                        val close = 1 - long / NEAR
                        val along = (awayX * ux + awayY * uy) / long
                        val force = (close * close * PUSH + strong * (1 - 3 * along * along) * close * CLING) / long * each
                        forceX += awayX * force
                        forceY += awayY * force
                    }
                }
            }

            val force = sqrt(forceX * forceX + forceY * forceY)
            val slides = if (force > GRIP * grip[i]) min(FASTEST, (force - GRIP * grip[i]) * SLIPS / grip[i]) / force else 0.0
            val byX = forceX * slides + dx * goes[i]
            val byY = forceY * slides + dy * goes[i]
            if (byX != 0.0 || byY != 0.0) {
                move(i, x[i] + byX, y[i] + byY)
                by[i] = hand
            }
        }
    }

    /** Finds those the [magnet] reaches, how it pulls each, and which lie in each cell from [left] and [top] on, and says how many. Each is pulled to a place of its own in the hair that hangs behind it. */
    private fun reach(magnet: Magnet, left: Int, top: Int): Int {
        val fromX = magnet.x - magnet.dx
        val fromY = magnet.y - magnet.dy
        val wayX = magnet.wayX
        val wayY = magnet.wayY
        var count = 0

        first.fill(0)
        for (i in 0 until COUNT) {
            val overX = fromX - x[i]
            val overY = fromY - y[i]
            if (overX * overX + overY * overY > FORGETS * FORGETS) continue

            val back = tail[i] * magnet.trails
            val over = fan[i] * magnet.trails
            val toX = overX - wayX * back - wayY * over
            val toY = overY - wayY * back + wayX * over
            val far = toX * toX + toY * toY
            if (far > REACH * REACH) {
                if (stroke[i] == magnet.stroke) stroke[i] = 0
                continue
            }

            if (stroke[i] != magnet.stroke) {
                stroke[i] = magnet.stroke
                stays[i] = magnet.next() < STAYS
            }
            val depth = far + UNDER * UNDER
            val pull = PULL / (depth * depth)
            pullX[count] = toX * pull
            pullY[count] = toY * pull
            goes[i] = (HOLDS - sqrt(far) * (0.75 + 0.35 * grip[i])).coerceIn(0.0, 1.0).toFloat()
            cell[count] = floor(x[i] / NEAR).toInt() - left + CELLS * (floor(y[i] / NEAR).toInt() - top)
            first[cell[count] + 2]++
            near[count++] = i
        }

        for (at in 2 until first.size) first[at] += first[at - 1]
        for (k in 0 until count) {
            val at = first[cell[k] + 1]++
            wasX[at] = x[near[k]].toDouble()
            wasY[at] = y[near[k]].toDouble()
        }

        return count
    }

    private fun point(i: Int, toC: Double, toS: Double) {
        val size = sqrt(toC * toC + toS * toS).let { if (it == 0.0) 1.0 else it }

        c[i] = (toC / size).toFloat()
        s[i] = (toS / size).toFloat()
    }

    /** Moves one there, but not off the card nor where its lid is pinched down to it. */
    private fun move(i: Int, toX: Double, toY: Double) {
        val overX = toX - NOSE_X
        val overY = toY - NOSE_Y
        val far = overX * overX + overY * overY
        val out = if (far < NOSE * NOSE && far > 0) NOSE / sqrt(far) else 1.0

        x[i] = (NOSE_X + overX * out).coerceIn(RIM, WIDE - RIM).toFloat()
        y[i] = (NOSE_Y + overY * out).coerceIn(RIM, HIGH - RIM).toFloat()
    }

    companion object {
        /** How large the card is, how many filings lie on it, and how long one is. */
        const val WIDE = 77.0
        const val HIGH = 107.5
        const val COUNT = 11_000
        const val LONG = 0.7

        const val NOBODY: Byte = -1

        /** The point of a drawing that is so far [x] across the card and [y] down it, or for a place off it the nearest on it. */
        fun point(x: Double, y: Double): Int = Drawing.point((x / WIDE).coerceIn(0.0, 1.0).toFloat(), (y / HIGH).coerceIn(0.0, 1.0).toFloat())

        /** The points of a stroke that nobody drew by hand, straight from each of these places to the next, in millimeters, and no further [apart] than that. */
        fun stroke(vararg places: Pair<Double, Double>, apart: Double = 3.0): List<Int> = listOf(places.first().let { (x, y) -> point(x, y) }) + places.toList().zipWithNext { (fromX, fromY), (toX, toY) ->
            val steps = (hypot(toX - fromX, toY - fromY) / apart).toInt() + 1

            List(steps) { point(fromX + (toX - fromX) * (it + 1) / steps, fromY + (toY - fromY) * (it + 1) / steps) }
        }.flatten()
    }
}
