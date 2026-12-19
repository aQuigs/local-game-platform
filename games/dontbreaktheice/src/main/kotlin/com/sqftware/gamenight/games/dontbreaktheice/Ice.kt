package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.IcePose
import com.sqftware.gamenight.table.IceTray
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

// All in meters, kilograms, seconds and newtons, with a tilt as a slope, and worked out with + − × ÷ and sqrt alone, in the same order
// every time, for a saved game to be played again alike on any device

/** A cube's side, 1 1/8 inches as in the classic set, and how far down the walls of the frame and the table are, as an [IceTray] has them. */
internal const val SIDE = 0.0286
private const val WALL = SIDE * IceTray.WALL / IceTray.BLOCK
internal const val FLOOR = SIDE * IceTray.FLOOR / IceTray.BLOCK

/** What a cube weighs, molded hollow, and the big block with the figure on it. */
private const val MASS = 0.004
private const val BIG_MASS = 0.016

private const val GRAVITY = 9.81

/** How many steps a tick is worked out in, and how long each is: 66 milliseconds in all, as long as a tick is shown, so what falls is seen as fast as it falls. */
private const val STEPS = 264
private const val STEP = 0.00025

/** How much wider than its place a block is molded, at least and at most: the last row "may need to be squeezed in". */
private const val TIGHT = 0.00005
private const val TIGHTEST = 0.00025

/**
 * How hard two sides press for each meter they are squeezed where they share all their height, so that blocks press each other with about 1 N:
 * enough for the frame to hold the whole sheet still while a block is driven through it.
 */
private const val SQUEEZE = 9000.0

/** A joint is as stiff as the share of their height that its sides still have in common, counted in so many levels, for the squeeze to be worked out anew only as one changes. */
private const val LEVELS = 8

/** The squeeze is worked out in so many sweeps over the blocks at most, and no more once none of them gives by a hundredth of a micron. */
private const val SWEEPS = 60
private const val SETTLED = 1e-8

/** How much of the squeeze on its other sides holds a block from shifting sideways, as into a gap: the friction there, less what holds it up. */
private const val PINNED = 0.2

/** Friction of polystyrene on itself, at rest and sliding. */
private const val GRIP = 0.35
private const val SLIDE = 0.25

/** The spring that a point where two sides rub holds with until it slips, stiff enough to give 0.05 mm at most, and its damping. */
private const val HOLD = 2500.0
private const val HOLD_DAMPING = 1.0

/**
 * A block that tilts between two neighbors wedges: it presses them so much harder for each meter that its corners would be in their way, and
 * no harder than [WEDGED], which can hold up a cube that hangs askew but never the big block, as a slab twice as wide as high does not jam.
 * Where a neighbor has let go there is room to tilt by [LOOSE] first.
 */
private const val WEDGE = 4000.0
private const val WEDGED = 0.15
private const val LOOSE = 0.03

/** How far a block can tilt in the ice at all, and how stiffly it is held from more, in newton meters for each of slope past it. */
private const val TILTED = 0.5
private const val STOP = 1.0

/** The big block tilted so far tips the figure off: half the width of its feet over the height of its middle. */
private const val TIPPING = 0.4

/** How fast a toppling figure gains on its lean each second, as a rod as high as it is falls over, and the lean it starts from where it has none. */
private const val TOPPLE = 300.0
private const val NUDGE = 0.1
private const val LYING = 1.5708

/**
 * The mallet: what it weighs with as much of the hand behind it as follows it through, how far its foot reaches from its middle, how high it starts over the ice,
 * the spring and damping of its foot on a block, and how slow it has spent its swing.
 */
private const val MALLET = 0.04
private const val FOOT = 0.006
private const val RAISED = 0.002
private const val HIT = 20_000.0
private const val HIT_DAMPING = 3.2
private const val SPENT = 0.02

/** Where the foot is felt: in its middle and toward its rim, each with a fifth of it. */
private val Foot = listOf(0.0 to 0.0, 0.7 to 0.0, -0.7 to 0.0, 0.0 to 0.7, 0.0 to -0.7)

/** How wide the tray is drawn across, for a finger's speed over the picture to be the mallet's over the tray. */
private const val DRAWN = 0.2

/** Slower than this at the end of a tick, a block lies still: a millimeter a second, and a slope of a twentieth. */
private const val STILL = 0.001
private const val STILL_TILT = 0.05

/** A block that has sunk this far while the ice was only settling was never held. */
private const val SLIPPED = 0.001

/** A block as it lies: how far its top is [down] from the surface of the ice, how it leans down to its right and tips down away, and how fast each grows. */
data class Body(val down: Double = 0.0, val lean: Double = 0.0, val tip: Double = 0.0, val sinking: Double = 0.0, val leaning: Double = 0.0, val tipping: Double = 0.0) {
    val isOut get() = down >= FLOOR
    val isStill get() = sinking == 0.0 && leaning == 0.0 && tipping == 0.0
}

/** A mallet on its way down over a point of the ice, its foot so [high] over the surface and so fast. */
data class Mallet(val x: Double, val y: Double, val high: Double, val speed: Double)

/** The figure once it has come off its feet: how far it has turned over, in radians, how fast, and which way, to its right and away. */
data class Toppled(val turn: Double, val speed: Double, val aside: Double, val away: Double)

/**
 * The ice in its frame. Each block is molded a little wider than its place, its [fit], which squeezes it against those beside it and is never
 * seen. Each has given way by its [shifts], to its right and then away, and at each point where two sides rub, the [holds] are how far
 * the grip there has given without slipping.
 */
data class Ice(
    val fit: List<Double>,
    val bodies: List<Body> = List(BLOCKS) { Body() },
    val shifts: List<Double> = List(2 * BLOCKS) { 0.0 },
    val holds: List<Double> = List(2 * joints.size) { 0.0 },
    val mallet: Mallet? = null,
    val figure: Toppled? = null,
) {
    val isStill get() = mallet == null && bodies.all { it.isStill } && (figure == null || figure.turn >= LYING)

    /** How many blocks lie on the table. */
    val fallen get() = bodies.count { it.isOut }

    internal val hasSlipped get() = bodies.any { it.down > SLIPPED }

    /** With a mallet on its way down over a point so far from the left wall and the near one, in thousandths of a block, as fast as a finger that went so [fast] over the picture. */
    internal fun struck(x: Int, y: Int, fast: Int) = copy(mallet = Mallet(x * SIDE / IceTray.BLOCK, y * SIDE / IceTray.BLOCK, RAISED, fast * DRAWN / 1000))

    internal fun pose(block: Int): IcePose = bodies[block].let { IcePose(thousandths(middleX[block]), thousandths(middleY[block]), thousandths(it.down / SIDE), tenths(it.lean), tenths(it.tip)) }

    /** The figure as it lies once it has fallen, on the big block wherever that is. */
    internal val figurePose: IcePose? get() = figure?.let { pose(BIG).copy(lean = tenths(it.turn * it.aside), tip = tenths(it.turn * it.away)) }

    /** A tick later, and when in it each block that came down on the table did, in milliseconds. */
    internal fun ticked(): Pair<Ice, List<Int>> = Motion(this).run { ticked() to hits }

    companion object {
        /** Ice that fits as only [seed] tells. */
        fun packed(seed: Long): Ice = Random(seed).let { random -> Ice(List(BLOCKS) { random.nextDouble(TIGHT, TIGHTEST) }) }

        private fun thousandths(of: Double) = (of * IceTray.BLOCK).roundToInt()

        /** Of a degree, for a slope or for radians, which are near enough the same as far as a block tilts. */
        private fun tenths(of: Double) = (of * 572.958).roundToInt()
    }
}

/** The ice as it moves through one tick. */
private class Motion(private val ice: Ice) {
    private val down = DoubleArray(BLOCKS) { ice.bodies[it].down }
    private val lean = DoubleArray(BLOCKS) { ice.bodies[it].lean }
    private val tip = DoubleArray(BLOCKS) { ice.bodies[it].tip }
    private val sinking = DoubleArray(BLOCKS) { ice.bodies[it].sinking }
    private val leaning = DoubleArray(BLOCKS) { ice.bodies[it].leaning }
    private val tipping = DoubleArray(BLOCKS) { ice.bodies[it].tipping }
    private val shifts = ice.shifts.toDoubleArray()
    private val holds = ice.holds.toDoubleArray()

    private val push = DoubleArray(BLOCKS)
    private val twistAside = DoubleArray(BLOCKS)
    private val twistAway = DoubleArray(BLOCKS)

    /** Of each joint: how much of their height its sides share, in [LEVELS], how hard it is squeezed, and how much harder by a block that wedges. */
    private val shared = IntArray(joints.size)
    private val squeeze = DoubleArray(joints.size)
    private val wedged = DoubleArray(joints.size)

    private var mallet = ice.mallet

    val hits = mutableListOf<Int>()

    fun ticked(): Ice {
        for (joint in joints.indices) shared[joint] = ceil((overlap(joint, 0) + overlap(joint, 1)) / 2 * LEVELS).toInt()
        squeezed()

        for (step in 0 until STEPS) {
            push.fill(0.0)
            twistAside.fill(0.0)
            twistAway.fill(0.0)

            wedge()
            if (rub()) squeezed()
            mallet = mallet?.let(::swung)
            if (fall()) hits += (step * STEP * 1000).toInt()
        }

        val bodies = List(BLOCKS) { block ->
            val isStill = abs(sinking[block]) < STILL && abs(leaning[block]) < STILL_TILT && abs(tipping[block]) < STILL_TILT

            if (isStill) Body(down[block], lean[block], tip[block]) else Body(down[block], lean[block], tip[block], sinking[block], leaning[block], tipping[block])
        }

        return Ice(ice.fit, bodies, shifts.toList(), holds.toList(), mallet, toppled(bodies[BIG]))
    }

    private fun isOut(block: Int) = block >= 0 && down[block] >= FLOOR

    private fun mass(block: Int) = if (block == BIG) BIG_MASS else MASS

    /** How hard a block is to tilt about its middle: a cube, or a slab two cubes wide. */
    private fun inertia(block: Int) = if (block == BIG) BIG_MASS * SIDE * SIDE * 5 / 12 else MASS * SIDE * SIDE / 6

    /** How far down the top of [block] is at a point so far from its middle, in sides, and how fast that sinks. The frame's is never down. */
    private fun downAt(block: Int, x: Double, y: Double) = if (block < 0) 0.0 else down[block] + (x * lean[block] + y * tip[block]) * SIDE

    private fun sinkingAt(block: Int, x: Double, y: Double) = if (block < 0) 0.0 else sinking[block] + (x * leaning[block] + y * tipping[block]) * SIDE

    /** Pushes [block] down with [force] at a point so far from its middle, in sides. */
    private fun press(block: Int, x: Double, y: Double, force: Double) {
        if (block < 0) return
        push[block] += force
        twistAside[block] += force * x * SIDE
        twistAway[block] += force * y * SIDE
    }

    /** How much of their height the sides at a point of [joint] have in common, where a wall of the frame reaches less far down than a block. */
    private fun overlap(joint: Int, point: Int): Double = joints[joint].run {
        if (isOut(low) || isOut(high)) return 0.0
        val apart = abs(downAt(low, lowX[point], lowY[point]) - downAt(high, highX[point], highY[point]))

        maxOf(0.0, 1 - apart / if (low < 0 || high < 0) WALL else SIDE)
    }

    /**
     * How hard each joint is squeezed once every block has shifted sideways as far as what pushes it there is more than the friction on its
     * other sides holds. So a block beside a gap is still pressed from the far side, and one with a gap on two sides that meet is not held at all.
     */
    private fun squeezed() {
        fun shift(block: Int, joint: Joint) = if (block < 0) 0.0 else shifts[if (joint.isAcross) block else BLOCKS + block]

        fun stiff(joint: Int) = SQUEEZE * shared[joint] / LEVELS

        fun pressed(joint: Int): Double = joints[joint].run {
            val fit = (if (low < 0) 0.0 else ice.fit[low]) / 2 + (if (high < 0) 0.0 else ice.fit[high]) / 2

            stiff(joint) * maxOf(0.0, fit + shift(low, this) - shift(high, this))
        }

        for (sweep in 0 until SWEEPS) {
            var most = 0.0

            for (block in 0 until BLOCKS) for (side in 0..2 step 2) {
                var net = 0.0
                var gives = 0.0
                var pinned = 0.0

                for (pushes in 0..1) for (joint in sides[block][side + pushes]) {
                    val force = pressed(joint)
                    if (force <= 0) continue

                    net += if (pushes == 0) force else -force
                    gives += stiff(joint)
                }
                for (rubs in 0..1) for (joint in sides[block][2 - side + rubs]) pinned += PINNED * pressed(joint)

                if (abs(net) > pinned) {
                    val given = (if (net > 0) net - pinned else net + pinned) / gives

                    shifts[if (side == 0) block else BLOCKS + block] += given
                    most = maxOf(most, abs(given))
                }
            }
            if (most < SETTLED) break
        }
        for (joint in joints.indices) squeeze[joint] = pressed(joint)
    }

    /** A block tilted between two neighbors is pushed back upright and presses them harder, and one tilted as far as it can is stopped. */
    private fun wedge() {
        wedged.fill(0.0)

        for (block in 0 until BLOCKS) {
            if (isOut(block)) continue

            for (side in 0..2 step 2) {
                val tilt = if (side == 0) lean[block] else tip[block]
                val before = sides[block][side]
                val after = sides[block][side + 1]
                var twist = -STOP * (tilt - tilt.coerceIn(-TILTED, TILTED))

                if (before.any { shared[it] > 0 } && after.any { shared[it] > 0 }) {
                    val room = if (before.all { squeeze[it] > 0 } && after.all { squeeze[it] > 0 }) 0.0 else LOOSE
                    val force = minOf(WEDGE * SIDE * (abs(tilt) - room), WEDGED)

                    if (force > 0) {
                        twist -= force * SIDE * if (tilt > 0) 1 else -1
                        for (joint in before) wedged[joint] += force / before.size
                        for (joint in after) wedged[joint] += force / after.size
                    }
                }
                if (side == 0) twistAside[block] += twist else twistAway[block] += twist
            }
        }
    }

    /** The friction at every point where two sides rub: a spring that holds until it slips. Whether a joint now shares another level of its height. */
    private fun rub(): Boolean {
        var hasChanged = false

        for (index in joints.indices) {
            val joint = joints[index]
            val pressed = (squeeze[index] + wedged[index]) / 2
            var overlap = 0.0

            for (point in 0..1) {
                val at = 2 * index + point
                val here = overlap(index, point)
                overlap += here
                if (pressed <= 0 || here <= 0) {
                    holds[at] = 0.0
                    continue
                }
                val slip = sinkingAt(joint.low, joint.lowX[point], joint.lowY[point]) - sinkingAt(joint.high, joint.highX[point], joint.highY[point])
                holds[at] += slip * STEP
                var force = HOLD * holds[at] + HOLD_DAMPING * slip

                if (abs(force) > GRIP * pressed) {
                    force = SLIDE * pressed * if (force > 0) 1 else -1
                    holds[at] = force / HOLD
                }
                press(joint.low, joint.lowX[point], joint.lowY[point], -force)
                press(joint.high, joint.highX[point], joint.highY[point], force)
            }

            val level = ceil(overlap / 2 * LEVELS).toInt()
            if (level != shared[index]) {
                shared[index] = level
                hasChanged = true
            }
        }

        return hasChanged
    }

    /** The mallet a step on, or null once it has spent its swing, bounced off or gone through a hole to the table. */
    private fun swung(mallet: Mallet): Mallet? {
        var lift = 0.0

        for ((aside, away) in Foot) {
            val (x, y) = (mallet.x + aside * FOOT) / SIDE to (mallet.y + away * FOOT) / SIDE
            // Past a wall it comes down on the frame, which gives no more than the ice
            val block = if (x < 0 || y < 0) -1 else blockAt(x.toInt(), y.toInt())
            if (isOut(block)) continue

            val (fromX, fromY) = if (block < 0) 0.0 to 0.0 else x - middleX[block] to y - middleY[block]
            val deep = -downAt(block, fromX, fromY) - mallet.high
            if (deep <= 0) continue

            val force = maxOf(0.0, HIT * deep + HIT_DAMPING * (mallet.speed - sinkingAt(block, fromX, fromY))) / Foot.size
            press(block, fromX, fromY, force)
            lift += force
        }

        val speed = mallet.speed - lift / MALLET * STEP
        val high = mallet.high - speed * STEP

        return mallet.copy(high = high, speed = speed).takeIf { speed > SPENT && high > -FLOOR }
    }

    /** Every block a step on, under its weight and all that pushes it. Whether one came down on the table. */
    private fun fall(): Boolean {
        var hasLanded = false

        for (block in 0 until BLOCKS) {
            if (isOut(block)) continue

            sinking[block] += (GRAVITY + push[block] / mass(block)) * STEP
            leaning[block] += twistAside[block] / inertia(block) * STEP
            tipping[block] += twistAway[block] / inertia(block) * STEP
            down[block] += sinking[block] * STEP
            lean[block] += leaning[block] * STEP
            tip[block] += tipping[block] * STEP

            if (down[block] >= FLOOR) {
                down[block] = FLOOR
                sinking[block] = 0.0
                leaning[block] = 0.0
                tipping[block] = 0.0
                hasLanded = true
            }
        }

        return hasLanded
    }

    /** The figure falls over once the big block has sunk through the ice under it or tipped it off, the way that the block leans. */
    private fun toppled(big: Body): Toppled? {
        val figure = ice.figure ?: run {
            if (big.down < SIDE && abs(big.lean) < TIPPING && abs(big.tip) < TIPPING) return null
            val tilt = sqrt(big.lean * big.lean + big.tip * big.tip)

            if (tilt > 0) Toppled(0.0, 0.0, big.lean / tilt, big.tip / tilt) else Toppled(0.0, 0.0, 1.0, 0.0)
        }
        if (figure.turn >= LYING) return figure

        var (turn, speed) = figure
        repeat(STEPS) {
            speed += TOPPLE * (turn + NUDGE) * STEP
            turn += speed * STEP
        }

        return if (turn >= LYING) figure.copy(turn = LYING, speed = 0.0) else figure.copy(turn = turn, speed = speed)
    }
}
