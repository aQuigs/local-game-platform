package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

// All in meters, kilograms, seconds and newtons, with a tilt as a slope, and worked out with + − × ÷ alone, in the same order every time, for
// a saved game to be played again alike on any device

/** A cube's side, 1 1/8 inches as in the classic set, and how far down the tabs of the frame reach and the table is, as an [IceTray] has them. */
internal const val SIDE = 0.0286
private const val WALL = SIDE * IceTray.WALL / IceTray.BLOCK
internal const val TABLE = SIDE * IceTray.TABLE / IceTray.BLOCK

/** What a cube weighs, molded hollow, and the big block with the bear in its slot. */
internal const val MASS = 0.004
private const val BIG_MASS = 0.014
internal fun mass(block: Int) = if (block == BIG) BIG_MASS else MASS

internal const val GRAVITY = 9.81

/** How many steps a tick is worked out in, and how long each is: 66 milliseconds in all, as long as a tick is shown, so what falls is seen as fast as it falls. */
private const val STEPS = 264
internal const val STEP = 0.00025

/**
 * How hard a joint is squeezed as the ice goes in, at least and at most: the springy tabs along the walls of the frame press each line of blocks
 * together with a newton or two, which takes a finger's push to overcome, and unevenly, as "the last row may need to be squeezed in". It is
 * ten times what the big block weighs, so that the last strip of ice holds it up while one end of the strip is tapped down, as in films.
 */
private const val LOOSEST = 1.2
private const val TIGHTEST = 2.0

/**
 * How much of the squeeze on its other sides holds a block from giving way along a line that has a gap: the friction there, less what holds it up.
 * A squeeze that is left with less than [SLACK] is none. It is worked out over all the blocks so many times at most, until none gives by [SETTLED].
 */
private const val PINNED = 0.25
private const val SLACK = 0.02
private const val SWEEPS = 24
private const val SETTLED = 1e-9

/**
 * Friction of one molded side on another, at rest and sliding, as for polystyrene: far enough apart that a block that slides does not take the
 * next one down with it, and sliding still more than the last strip of ice weighs, or it would never stop once it gave a little.
 */
private const val GRIP = 0.5
private const val SLIDE = 0.38

/** The spring that a point where two sides rub holds with until it slips, stiff enough to give a quarter of a millimeter at most, and its damping. */
private const val HOLD = 1500.0
private const val HOLD_DAMPING = 1.5

/**
 * Two sides that share no more of their height than the first are apart, as only the rounded edges of the blocks still touch, and hold in full only
 * from the second on: a pinch near the top of a block tips it out of the squeeze.
 */
private const val BARELY = 0.12
private const val FULLY = 0.4

/**
 * A block that tilts between two neighbors spreads them, and the tabs behind them give: they press so much harder for each side of a block that
 * they are spread, a newton for 8 millimeters, set for a block to be left at about 15 degrees half down and 20 to 25 a whole side down, as in
 * films of the toy. They press no harder than [WEDGED], which a strike overcomes, and its corners lose so much as they scrape on them, in newton
 * meters for each of slope a second, for the ice to lie still within a few ticks of a tap.
 */
private const val GIVE = 3.5
private const val WEDGED = 0.3
private const val SCRAPE = 0.0005

/**
 * A block that hangs in the ice by an edge comes to rest at about 35 degrees, as in films, where few hang steeper: how stiffly it is held from more, in
 * newton meters for each of slope past it, and what it loses as it swings there, in newton meters for each of slope a second.
 */
private const val HUNG = 0.7
private const val STOP = 2.0
private const val SWING = 0.001

/** How far a block has sunk past a neighbor that is gone: as far as could be. */
private const val FREE = 2.0

/** So far down, a block is under the ice, though others that fall with it are still beside it. */
private const val THROUGH = 1.3 * SIDE

/**
 * The mallet: what its head weighs with what of the handle is behind it, how far its foot reaches from its middle, how high it starts over
 * what it lands on, the spring and damping of its foot on a block, and how slow it has spent its swing.
 */
private const val MALLET = 0.015
private const val FOOT = 0.006
private const val RAISED = 0.002
private const val HIT = 8_000.0
private const val HIT_DAMPING = 1.0
private const val SPENT = 0.02

/** Where the foot is felt: in its middle and toward its rim, each with a fifth of it. */
private val FootX = doubleArrayOf(0.0, 0.7, -0.7, 0.0, 0.0)
private val FootY = doubleArrayOf(0.0, 0.0, 0.0, 0.7, -0.7)

/**
 * How fast the head of a mallet comes down for a finger that crosses a thousandth of the picture each second. A gentle swing on a phone is about
 * 2,000, which is 0.7 meters a second: the light tap of films of the toy, from a block or two up, that sinks a block a little. An ordinary one of
 * 4,000 sinks it by a sixth, and a hard one, from 10,000, is a whack that drops it at once.
 */
private const val SWUNG = 0.00035

/** Slower than this at the end of a tick, a block lies still: a millimeter a second, and a slope of a twentieth. */
private const val STILL = 0.001
private const val STILL_TILT = 0.05

/** A block that has sunk this far while the ice was only settling was never held. */
private const val SLIPPED = 0.001

private val Low = IntArray(joints.size) { joints[it].low }
private val High = IntArray(joints.size) { joints[it].high }

/** Of each point where sides rub: how far it is from the middle of either block, to its right and away, in meters. */
private val LowX = DoubleArray(2 * joints.size) { joints[it / 2].lowX[it % 2] * SIDE }
private val LowY = DoubleArray(2 * joints.size) { joints[it / 2].lowY[it % 2] * SIDE }
private val HighX = DoubleArray(2 * joints.size) { joints[it / 2].highX[it % 2] * SIDE }
private val HighY = DoubleArray(2 * joints.size) { joints[it / 2].highY[it % 2] * SIDE }

/** How much of the sides of a joint come apart for each meter that one is lower: a tab of the frame reaches less far down than a block. */
private val Apart = DoubleArray(joints.size) { if (Low[it] == FRAME || High[it] == FRAME) 1 / WALL else 1 / SIDE }

/**
 * A block as it lies in the ice: how far its top is [down] from the surface, how it leans down to its right and tips down away, and how fast each grows.
 * Once it has come out, it is [loose].
 */
data class Body(
    val down: Double = 0.0,
    val lean: Double = 0.0,
    val tip: Double = 0.0,
    val sinking: Double = 0.0,
    val leaning: Double = 0.0,
    val tipping: Double = 0.0,
    val loose: Loose? = null,
) {
    val isOut get() = loose != null
    val isStill get() = loose?.isAtRest ?: (sinking == 0.0 && leaning == 0.0 && tipping == 0.0)

    /** How far down its top is at a point so far from its middle, in meters. */
    internal fun downAt(x: Double, y: Double) = down + x * lean + y * tip
}

/** A mallet on its way down over a point of the ice, its foot so [high] over the surface and so fast. */
data class Mallet(val x: Double, val y: Double, val high: Double, val speed: Double)

/**
 * The ice in its frame. Each joint was squeezed as its [fit] says when the ice went in, which is never seen, and at each point where two sides
 * rub, the [holds] are how far the grip there has given without slipping.
 */
data class Ice(
    val fit: List<Double>,
    val bodies: List<Body> = List(BLOCKS) { Body() },
    val holds: List<Double> = List(2 * joints.size) { 0.0 },
    val mallet: Mallet? = null,
) {
    val isStill get() = mallet == null && bodies.all { it.isStill }

    /** How many small blocks have come out. */
    val fallen get() = bodies.take(BIG).count { it.isOut }

    /** How many blocks, the big one too, have come down on the table. */
    val landed get() = bodies.count { it.loose?.hasLanded == true }

    /** The bear stands in a slot of the big block, and falls with it. */
    val isBroken get() = bodies[BIG].isOut

    internal val hasSlipped get() = bodies.any { it.down > SLIPPED }

    /** Whether a block is on its way down: pressed by nothing on any side, or out of the ice and not on the table yet. */
    internal val isFalling get() = Motion(this).isFalling()

    /** With every block at rest where it is. */
    internal fun rested() = if (isStill) this else copy(bodies = bodies.map { Body(it.down, it.lean, it.tip, loose = it.loose?.rested()) }, mallet = null)

    /**
     * With a mallet on its way down over a point so far from the left wall and the near one, in thousandths of a block, as fast as a finger that
     * went so [fast] over the picture. It starts just over the highest that its foot will land on.
     */
    internal fun struck(x: Int, y: Int, fast: Int): Ice {
        val at = Mallet(x * SIDE / IceTray.BLOCK, y * SIDE / IceTray.BLOCK, 0.0, fast * SWUNG)
        val tops = FootX.indices.mapNotNull { point ->
            val (footX, footY) = at.x + FootX[point] * FOOT to at.y + FootY[point] * FOOT
            val block = under(footX, footY)

            if (block == FRAME) 0.0 else bodies[block].takeUnless { it.isOut }?.run { -downAt(footX - middleX[block] * SIDE, footY - middleY[block] * SIDE) }
        }

        return copy(mallet = at.copy(high = (tops.maxOrNull() ?: 0.0) + RAISED))
    }

    internal fun pose(block: Int): IceBlock = bodies[block].let {
        it.loose?.pose(isBig = block == BIG)
            ?: IceBlock(thousandths(middleX[block]), thousandths(middleY[block]), thousandths(it.down / SIDE), tenths(it.lean), tenths(it.tip), isBig = block == BIG)
    }

    /** A tick later, with when in it each small block that came out landed, in milliseconds, and when the big one did. */
    internal fun ticked(): Ticked = Motion(this).ticked()

    companion object {
        /** Ice that fits as only [seed] tells. */
        fun packed(seed: Long): Ice = Random(seed).let { random -> Ice(List(joints.size) { random.nextDouble(LOOSEST, TIGHTEST) }) }

        internal fun thousandths(of: Double) = (of * IceTray.BLOCK).roundToInt()

        /** Of a degree, for a slope: its angle to within a third of a degree as far as a block tilts, without a function that devices work out unalike. */
        private fun tenths(of: Double) = (of / (1 + 0.28 * of * of) * 572.958).roundToInt()
    }
}

internal class Ticked(val ice: Ice, val hits: List<Int>, val crash: Int?)

/** What is under a point of the tray so far from the left wall and the near one, in meters: a block, or past the walls the [FRAME]. */
private fun under(x: Double, y: Double): Int = if (x < 0 || y < 0) FRAME else blockAt((x / SIDE).toInt(), (y / SIDE).toInt())

/** The ice as it moves through one tick. */
private class Motion(private val ice: Ice) {
    private val down = DoubleArray(BLOCKS + 1) { ice.bodies.getOrNull(it)?.down ?: 0.0 }
    private val lean = DoubleArray(BLOCKS + 1) { ice.bodies.getOrNull(it)?.lean ?: 0.0 }
    private val tip = DoubleArray(BLOCKS + 1) { ice.bodies.getOrNull(it)?.tip ?: 0.0 }
    private val sinking = DoubleArray(BLOCKS + 1) { ice.bodies.getOrNull(it)?.sinking ?: 0.0 }
    private val leaning = DoubleArray(BLOCKS + 1) { ice.bodies.getOrNull(it)?.leaning ?: 0.0 }
    private val tipping = DoubleArray(BLOCKS + 1) { ice.bodies.getOrNull(it)?.tipping ?: 0.0 }
    private val holds = ice.holds.toDoubleArray()

    private val push = DoubleArray(BLOCKS + 1)
    private val twistAside = DoubleArray(BLOCKS + 1)
    private val twistAway = DoubleArray(BLOCKS + 1)

    /** What slows each block as it tilts, in newton meters for each of slope a second: taken off after all that turns it, or a step would overshoot. */
    private val scrapeAside = DoubleArray(BLOCKS)
    private val scrapeAway = DoubleArray(BLOCKS)

    /**
     * Of each joint: whether its sides share any of their height, by how much of it the low one is the lower of the two, how hard it is squeezed, and
     * how much harder by a block that wedges.
     */
    private val isShared = BooleanArray(joints.size)
    private val lower = DoubleArray(joints.size)
    private val squeeze = DoubleArray(joints.size)
    private val wedged = DoubleArray(joints.size)

    private var mallet = ice.mallet
    private val heap = Heap(ice.bodies)

    init {
        for (joint in joints.indices) {
            val one = lower(2 * joint)
            val other = lower(2 * joint + 1)

            lower[joint] = (one + other) / 2
            isShared[joint] = !isOut(Low[joint]) && !isOut(High[joint]) && minOf(abs(one), abs(other)) < 1 - BARELY
        }
        squeezed()
    }

    fun isFalling(): Boolean {
        wedge()

        return heap.isFalling || (0 until BLOCKS).any { block -> !isOut(block) && sides[block].all { side -> side.all { squeeze[it] + wedged[it] == 0.0 } } }
    }

    fun ticked(): Ticked {
        for (step in 0 until STEPS) {
            push.fill(0.0)
            twistAside.fill(0.0)
            twistAway.fill(0.0)
            scrapeAside.fill(0.0)
            scrapeAway.fill(0.0)
            wedged.fill(0.0)

            wedge()
            if (rub()) squeezed()
            mallet = mallet?.let(::swung)
            fall()
            if (step % Heap.STEPS == 0) heap.step((step * STEP * 1000).toInt())
        }
        heap.rest()

        val bodies = List(BLOCKS) { block ->
            val isStill = abs(sinking[block]) < STILL && abs(leaning[block]) < STILL_TILT && abs(tipping[block]) < STILL_TILT

            when {
                isOut(block) -> Body(loose = heap.loose(block))
                isStill -> Body(down[block], lean[block], tip[block])
                else -> moving(block)
            }
        }

        return Ticked(Ice(ice.fit, bodies, holds.toList(), mallet), heap.hits, heap.crash)
    }

    private fun isOut(block: Int) = block in heap

    private fun moving(block: Int) = Body(down[block], lean[block], tip[block], sinking[block], leaning[block], tipping[block])

    /** How hard a block is to tilt about its middle: a cube, or a slab two cubes wide. */
    private fun inertia(block: Int) = if (block == BIG) BIG_MASS * SIDE * SIDE * 5 / 12 else MASS * SIDE * SIDE / 6

    /** By how much of their height the low side at a [point] of a joint is lower than the high one, which is all of it or more once they are apart. */
    private fun lower(point: Int): Double {
        val low = Low[point / 2]
        val high = High[point / 2]

        return (down[low] + LowX[point] * lean[low] + LowY[point] * tip[low] - down[high] - HighX[point] * lean[high] - HighY[point] * tip[high]) * Apart[point / 2]
    }

    /**
     * How hard each joint is squeezed: as the ice went in, but a block is pressed from either side no harder than from the other and what pins it,
     * which is the friction on its other sides. So a line of blocks stays squeezed by the tabs at its ends while it is whole, and what is left of one
     * for as long as the lines across it pin it. A block with a gap on two sides that meet is squeezed by nothing, and falls.
     */
    private fun squeezed() {
        for (joint in joints.indices) squeeze[joint] = if (isShared[joint]) ice.fit[joint] else 0.0

        repeat(SWEEPS) {
            var hasGiven = false

            for (block in 0 until BLOCKS) for (side in 0..2 step 2) {
                if (isOut(block)) continue

                val before = sides[block][side]
                val after = sides[block][side + 1]
                val pinned = PINNED * (sides[block][2 - side].sumOf { squeeze[it] } + sides[block][3 - side].sumOf { squeeze[it] })

                hasGiven = given(before, after.sumOf { squeeze[it] } + pinned) || given(after, before.sumOf { squeeze[it] } + pinned) || hasGiven
            }
            if (!hasGiven) return
        }
    }

    /** Lets the joints on a side of a block give until they press it no harder than what [holds] it. Whether they gave. */
    private fun given(side: IntArray, holds: Double): Boolean {
        val pressed = side.sumOf { squeeze[it] }
        if (pressed <= holds + SETTLED) return false

        for (joint in side) squeeze[joint] = (squeeze[joint] * holds / pressed).let { if (it < SLACK) 0.0 else it }
        return true
    }

    /**
     * A block that tilts between two neighbors swings out at the top of the side that goes down and at the bottom of the other: it spreads them by
     * as much of its height as lies between where it touches them there, so they press it harder and turn it back, the less the further it has sunk
     * past either. One without a neighbor on both sides, or beside one that has nothing behind it to press it back, has room to tilt, and hangs by what
     * holds it no steeper than [HUNG].
     */
    private fun wedge() {
        for (block in 0 until BLOCKS) {
            if (isOut(block) || !isHeld(block)) continue

            for (side in 0..2 step 2) {
                val tilt = if (side == 0) lean[block] else tip[block]
                if (tilt == 0.0) continue

                val before = sides[block][side]
                val after = sides[block][side + 1]
                val sunkBefore = before.minOf { if (isShared[it]) -lower[it] else FREE }
                val sunkAfter = after.minOf { if (isShared[it]) lower[it] else FREE }
                val steep = abs(tilt) - HUNG
                var back = if (steep > 0) STOP * steep else 0.0
                var scrape = if (steep > 0) SWING else 0.0

                if (sunkBefore != FREE && sunkAfter != FREE && isBacked(block, side) && isBacked(block, side + 1)) {
                    val between = 1 - maxOf(0.0, if (tilt > 0) sunkBefore else sunkAfter) - maxOf(0.0, if (tilt > 0) -sunkAfter else -sunkBefore)

                    if (between > 0) {
                        val spread = between * abs(tilt)
                        val force = minOf(GIVE * spread, WEDGED)

                        back += GIVE * spread * between * SIDE
                        scrape += SCRAPE * between * between
                        for (joint in before) wedged[joint] += force / before.size
                        for (joint in after) wedged[joint] += force / after.size
                    }
                }
                val turned = if (tilt > 0) -back else back
                if (side == 0) twistAside[block] += turned else twistAway[block] += turned
                if (side == 0) scrapeAside[block] = scrape else scrapeAway[block] = scrape
            }
        }
    }

    /** Whether what is on a [side] of a block has the frame or more ice behind it. */
    private fun isBacked(block: Int, side: Int): Boolean {
        for (joint in sides[block][side]) {
            val beside = if (Low[joint] == block) High[joint] else Low[joint]

            if (beside == FRAME) return true
            for (behind in sides[beside][side]) if (isShared[behind]) return true
        }
        return false
    }

    private fun isHeld(block: Int): Boolean {
        for (side in sides[block].indices) for (joint in sides[block][side]) if (isShared[joint]) return true
        return false
    }

    /** The friction at every point where two sides rub: a spring that holds until it slips. Whether a joint's sides have come apart. */
    private fun rub(): Boolean {
        var hasParted = false

        for (joint in joints.indices) {
            if (!isShared[joint]) continue

            val low = Low[joint]
            val high = High[joint]
            val pressed = (squeeze[joint] + wedged[joint]) / 2
            var apart = 0.0
            var isApart = true

            for (point in 2 * joint..2 * joint + 1) {
                val lower = lower(point)
                val here = 1 - abs(lower)
                apart += lower
                if (here > BARELY) isApart = false
                if (here <= BARELY || pressed <= 0) {
                    holds[point] = 0.0
                    continue
                }

                val grip = pressed * minOf(1.0, (here - BARELY) / (FULLY - BARELY))
                val slip = sinking[low] + LowX[point] * leaning[low] + LowY[point] * tipping[low] - sinking[high] - HighX[point] * leaning[high] - HighY[point] * tipping[high]
                var hold = holds[point] + slip * STEP
                var force = HOLD * hold + HOLD_DAMPING * slip

                if (force > GRIP * grip || force < -GRIP * grip) {
                    force = if (force > 0) SLIDE * grip else -SLIDE * grip
                    hold = force / HOLD
                }
                holds[point] = hold

                push[low] -= force
                twistAside[low] -= force * LowX[point]
                twistAway[low] -= force * LowY[point]
                push[high] += force
                twistAside[high] += force * HighX[point]
                twistAway[high] += force * HighY[point]
            }

            lower[joint] = apart / 2
            if (isApart) {
                isShared[joint] = false
                hasParted = true
            }
        }

        return hasParted
    }

    /** The mallet a step on, or null once it has spent its swing, bounced off or gone through a hole to the table. */
    private fun swung(mallet: Mallet): Mallet? {
        var lift = 0.0

        for (point in FootX.indices) {
            val (x, y) = mallet.x + FootX[point] * FOOT to mallet.y + FootY[point] * FOOT
            val block = under(x, y)
            if (isOut(block)) continue

            // The frame gives no more than the ice
            val (fromX, fromY) = if (block == FRAME) 0.0 to 0.0 else x - middleX[block] * SIDE to y - middleY[block] * SIDE
            val deep = -(down[block] + fromX * lean[block] + fromY * tip[block]) - mallet.high
            if (deep <= 0) continue

            val force = maxOf(0.0, HIT * deep + HIT_DAMPING * (mallet.speed - sinking[block] - fromX * leaning[block] - fromY * tipping[block])) / FootX.size
            push[block] += force
            twistAside[block] += force * fromX
            twistAway[block] += force * fromY
            lift += force
        }

        val speed = mallet.speed - lift / MALLET * STEP
        val high = mallet.high - speed * STEP

        return mallet.copy(high = high, speed = speed).takeIf { speed > SPENT && high > -TABLE }
    }

    /** Every block in the ice a step on, under its weight and all that pushes it. One with nothing beside it any more is loose. */
    private fun fall() {
        for (block in 0 until BLOCKS) {
            if (isOut(block)) continue

            sinking[block] += (GRAVITY + push[block] / mass(block)) * STEP
            leaning[block] = (leaning[block] + twistAside[block] / inertia(block) * STEP) / (1 + scrapeAside[block] / inertia(block) * STEP)
            tipping[block] = (tipping[block] + twistAway[block] / inertia(block) * STEP) / (1 + scrapeAway[block] / inertia(block) * STEP)
            down[block] += sinking[block] * STEP
            lean[block] += leaning[block] * STEP
            tip[block] += tipping[block] * STEP

            if (!isHeld(block) || down[block] > THROUGH) heap.add(block, moving(block))
        }
    }
}
