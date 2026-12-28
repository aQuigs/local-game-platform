package com.sqftware.gamenight.games.boobytrap

import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.Recent
import com.sqftware.gamenight.table.SpringTray
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.Serializable

internal const val PER_SIZE = 20
internal const val DISCS = 3 * PER_SIZE

private const val UNIT = 1000.0
private const val WIDTH = SpringTray.WIDTH

/** How deep the pieces lie as they are dropped in, and how often each is dropped again where it would lie on another. */
private const val DROP = 26000
private const val TRIES = 100

private const val MAX_NEIGHBORS = 24

// Tuned in a prototype against what a real tray does, which the golden test holds this to
/** A force of 1 squeezes a contact by 2 radii. */
private const val K = 0.5

/** Static friction on the floor per unit of weight, and the share of it that holds back a disc or the bar once it moves. */
private const val GRIP = 0.001
private const val SLIDE = 0.5

/** The spring's push with the bar at the far wall, and how much more for each radius it is pulled back, and the bar's own friction. */
private const val S0 = 0.04
private const val S = 0.007
private const val GROOVE = 0.04

/** A disc under less contact load than this is loose. */
private const val LOOSE = 0.01

/**
 * How many pieces a spring throws out for each mark of the ruler the bar jumps, less one, so that a slip just past a mark throws one, and the
 * most it can. Those squeezed hardest for their weight go first, as a lighter one takes less to lift.
 */
private const val POPS_A_MARK = 2.5
private const val MAX_POPS = 8

/** The most anything moves in one sweep, how much a disc's step is overdone, and when all counts as still, in radii. */
private const val CAP = 0.05
private const val OMEGA = 1.8
private const val TINY = 0.0002
private const val SWEEPS = 6000

/** How far past touching a pair stays among each other's neighbors, in radii. */
private const val MARGIN = 0.5

internal fun sizeOf(disc: Int) = DiscSize.entries[disc / PER_SIZE]

private fun radiusOf(disc: Int) = sizeOf(disc).radius

private fun round(v: Double) = floor(v * UNIT + 0.5).toInt()

/** What became of a take: the tray after it, how far the bar moved, and the discs that popped out, in the order they did. */
internal data class Taken(val pack: Pack, val travel: Int, val popped: List<Int>) {
    val sprang get() = travel >= SpringTray.TICK
}

/**
 * The discs by their places and the bar, as a [SpringTray] measures them, after the frictional pack has come to rest: a disc or the bar moves
 * only by what its net force exceeds its grip. Each rest is rounded to Ints, and only + − × ÷ and sqrt are used, written as the prototype
 * has them, for a saved game to be played again alike on any JVM.
 */
@Serializable
data class Pack(val xs: List<Int>, val ys: List<Int>, val present: List<Boolean>, val bar: Int) {
    internal val left get() = present.count { it }

    /** The places of the discs still in the tray. */
    internal val inTray get() = present.indices.filter(present::get)

    internal fun isLoose(disc: Int) = load(disc) < LOOSE

    /** Lifts [disc] out. A loose one disturbs nothing, and what little it pushed on is settled by the next take. */
    internal fun take(disc: Int): Taken {
        if (isLoose(disc)) return Taken(without(listOf(disc)), 0, emptyList())

        val relaxed = without(listOf(disc)).relaxed(GRIP)
        if (bar - relaxed.bar < SpringTray.TICK) return Taken(relaxed, bar - relaxed.bar, emptyList())

        val loads = DoubleArray(DISCS) { if (relaxed.present[it]) relaxed.load(it) else 0.0 }
        val pops = minOf(MAX_POPS, (POPS_A_MARK * (bar - relaxed.bar) / SpringTray.TICK).toInt() - 1)
        val popped = relaxed.inTray.filter { loads[it] >= LOOSE }.sortedByDescending { loads[it] / (radiusOf(it) * radiusOf(it)) }.take(pops)
        val settled = if (popped.isEmpty()) relaxed else relaxed.without(popped).relaxed(GRIP)

        return Taken(settled, bar - settled.bar, popped)
    }

    internal fun without(discs: List<Int>) = copy(present = present.mapIndexed { index, it -> it && index !in discs })

    /** The sum of every overlap [disc] has, times the stiffness. */
    private fun load(disc: Int): Double {
        val r = radiusOf(disc) / UNIT
        val xi = xs[disc] / UNIT
        val yi = ys[disc] / UNIT
        val w = WIDTH / UNIT
        val bar = bar / UNIT
        var sum = 0.0
        if (r - xi > 0) sum += K * (r - xi)
        if (xi + r - w > 0) sum += K * (xi + r - w)
        if (r - yi > 0) sum += K * (r - yi)
        if (yi + r - bar > 0) sum += K * (yi + r - bar)
        for (j in 0 until DISCS) {
            if (j == disc || !present[j]) continue
            val dx = xi - xs[j] / UNIT
            val dy = yi - ys[j] / UNIT
            val reach = r + radiusOf(j) / UNIT
            val d2 = dx * dx + dy * dy
            if (d2 < reach * reach) sum += K * (reach - sqrt(d2))
        }
        return sum
    }

    /** Gauss-Seidel in the discs' order until nothing moves more than [TINY] in a sweep, or for [SWEEPS]. */
    internal fun relaxed(friction: Double): Pack {
        val n = DISCS
        val present = present.toBooleanArray()
        val w = WIDTH / UNIT
        val x = DoubleArray(n) { xs[it] / UNIT }
        val y = DoubleArray(n) { ys[it] / UNIT }
        val r = DoubleArray(n) { radiusOf(it) / UNIT }
        val grip = DoubleArray(n) { friction * (r[it] * r[it]) }
        val moving = BooleanArray(n)
        var barMoving = false
        var bar = bar / UNIT
        val atX = DoubleArray(n)
        val atY = DoubleArray(n)
        val neighbors = IntArray(n * MAX_NEIGHBORS)
        val counts = IntArray(n)

        fun build() {
            counts.fill(0)
            for (i in 0 until n) {
                atX[i] = x[i]
                atY[i] = y[i]
                if (!present[i]) continue
                for (j in i + 1 until n) {
                    if (!present[j]) continue
                    val dx = x[i] - x[j]
                    val dy = y[i] - y[j]
                    val reach = r[i] + r[j] + MARGIN
                    if (dx * dx + dy * dy < reach * reach) {
                        neighbors[i * MAX_NEIGHBORS + counts[i]++] = j
                        neighbors[j * MAX_NEIGHBORS + counts[j]++] = i
                    }
                }
            }
        }
        build()

        var sweeps = 0
        val half = MARGIN / 2
        while (sweeps < SWEEPS) {
            sweeps++
            var most = 0.0

            for (i in 0 until n) {
                if (!present[i]) continue
                val ri = r[i]
                val xi = x[i]
                val yi = y[i]
                var fx = 0.0
                var fy = 0.0
                var contacts = 0
                if (ri - xi > 0) { fx += K * (ri - xi); contacts++ }
                if (xi + ri - w > 0) { fx -= K * (xi + ri - w); contacts++ }
                if (ri - yi > 0) { fy += K * (ri - yi); contacts++ }
                if (yi + ri - bar > 0) { fy -= K * (yi + ri - bar); contacts++ }
                for (m in 0 until counts[i]) {
                    val j = neighbors[i * MAX_NEIGHBORS + m]
                    val dx = xi - x[j]
                    val dy = yi - y[j]
                    val reach = ri + r[j]
                    val d2 = dx * dx + dy * dy
                    if (d2 >= reach * reach || d2 == 0.0) continue
                    val d = sqrt(d2)
                    val push = K * (reach - d) / d
                    fx += push * dx
                    fy += push * dy
                    contacts++
                }
                if (contacts == 0) { moving[i] = false; continue }
                val f = sqrt(fx * fx + fy * fy)
                val over = f - if (moving[i]) SLIDE * grip[i] else grip[i]
                if (over <= 0) { moving[i] = false; continue }
                moving[i] = true
                val step = min(OMEGA * over / (K * contacts), CAP)
                x[i] = xi + fx / f * step
                y[i] = yi + fy / f * step
                if (step > most) most = step
            }

            var held = 0.0
            var touching = 0
            for (i in 0 until n) {
                if (!present[i]) continue
                val o = y[i] + r[i] - bar
                if (o > 0) { held += K * o; touching++ }
            }
            val over = S0 + S * bar - held - if (barMoving) SLIDE * GROOVE else GROOVE
            barMoving = over > 0
            if (barMoving) {
                // With every disc popped out, nothing but the far wall stops the bar
                val step = min(min(over / (K * touching + S), CAP), bar)
                bar -= step
                if (step > most) most = step
            }

            if (most < TINY) break
            if ((0 until n).any { (x[it] - atX[it]).let { dx -> (y[it] - atY[it]).let { dy -> dx * dx + dy * dy > half * half } } }) build()
        }

        return Pack(x.map(::round), y.map(::round), this.present, round(bar))
    }

    companion object {
        /** As they were dropped in for [seed], with the bar pulled back, and then once it has slammed them together. */
        internal fun dropped(seed: Long): Pack {
            val random = Random(seed)
            val x = IntArray(DISCS)
            val y = IntArray(DISCS)
            for (i in DISCS - 1 downTo 0) {
                val r = radiusOf(i)
                for (tries in 0 until TRIES) {
                    x[i] = r + random.nextInt(WIDTH - 2 * r)
                    y[i] = r + random.nextInt(DROP - 2 * r)
                    val isClear = (DISCS - 1 downTo i + 1).none { j ->
                        val dx = x[i] - x[j]
                        val dy = y[i] - y[j]
                        val reach = r + radiusOf(j)
                        dx * dx + dy * dy < reach * reach
                    }
                    if (isClear) break
                }
            }
            return Pack(x.toList(), y.toList(), List(DISCS) { true }, SpringTray.PULLED)
        }

        private val slams = Recent<Long, Pack>(8)
        private val lock = SynchronizedObject()

        // A slam takes thousands of sweeps, and a game is played again from its start whenever it is resumed or checked
        internal fun slammed(seed: Long): Pack = synchronized(lock) { slams[seed] } ?: dropped(seed).relaxed(friction = 0.0).relaxed(GRIP).also { synchronized(lock) { slams[seed] = it } }
    }
}
