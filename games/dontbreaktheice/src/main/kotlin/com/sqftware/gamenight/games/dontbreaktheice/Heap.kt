package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.exact.asin
import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

// In meters, kilograms, seconds and newtons, to the right, away and up from the inner near-left corner at the top of the ice. Worked out with + − × ÷ and
// square roots alone, as in Ice.kt, but for how it is shown

/** How far over the middle of a block its weight has its middle: it is hollow, with only its top closed, and the bear stands on the big one. */
private const val TOP_HEAVY = 0.1 * SIDE

/** How stiff and how springy a side is where something lands on it: a cube that comes down flat bounces to a tenth of its height, as hollow plastic does. */
private const val STIFF = 500.0
private const val DAMPING = 0.6

/** Two blocks deeper in each other than this, as one that comes down where another lies, move apart no faster than [PARTING]. */
private const val DEEP = 0.002
private const val PARTING = 0.4

/** The friction of plastic on plastic and on the cloth of a table, and how much of what slips a step may stop. */
private const val RUB = 0.35
private const val CLOTH = 0.6
private const val STOPPED = 0.2

/** What turns a block, over its weight and a side squared: a hollow cube, and the big slab. */
private const val CUBE_INERTIA = 0.22
private const val SLAB_INERTIA = 0.8

/** A push this hard, or one block this deep in another, moves one that lies at rest. */
private const val WAKING = 0.15

/** What has landed, and has moved and turned by less than this over a whole tick, in meters and as a part of a quaternion, lies at rest. */
private const val RESTING = 0.0006
private const val RESTING_TURN = 0.012

/** Nothing gets farther than this from the ice to its left, its right and its near side, and beyond it, where whoever watches would lose sight of it. */
private const val ASTRAY = 1.55 * SIDE
private const val BEYOND = ACROSS * SIDE

/**
 * A block that has come out of the ice, as it tumbles and comes to lie: where the middle of its weight is, how it is turned, as a quaternion, and how fast
 * it goes and spins.
 */
@Serializable
data class Loose(
    val x: Double,
    val y: Double,
    val z: Double,
    val i: Double,
    val j: Double,
    val k: Double,
    val w: Double,
    val going: List<Double> = STILL,
    val spinning: List<Double> = STILL,
    /** Whether it has touched the table, or a block on it. */
    val hasLanded: Boolean = false,
) {
    val isAtRest get() = going === STILL || going == STILL && spinning == STILL

    fun rested() = copy(going = STILL, spinning = STILL)

    /** As the tray shows it: turned about itself first, then leaned to its right, then tipped away. */
    internal fun pose(isBig: Boolean): IceBlock {
        val (upX, upY, upZ) = listOf(2 * (i * k + j * w), 2 * (j * k - i * w), 1 - 2 * (i * i + j * j))
        val top = SIDE / 2 - TOP_HEAVY
        fun tenths(angle: Double) = (angle * 1800 / PI).roundToInt()

        return IceBlock(
            Ice.thousandths((x + upX * top) / SIDE),
            Ice.thousandths((y + upY * top) / SIDE),
            Ice.thousandths(-(z + upZ * top) / SIDE),
            lean = tenths(asin(upX.coerceIn(-1.0, 1.0))),
            tip = tenths(atan2(upY, upZ)),
            turn = tenths(atan2(2 * (k * w - i * j), 1 - 2 * (j * j + k * k))),
            isBig = isBig,
            isOut = true,
        )
    }

    companion object {
        internal val STILL = listOf(0.0, 0.0, 0.0)

        /** One that leaves the ice as it [was] there, over the middle of its place. */
        internal fun leaving(block: Int, was: Body): Loose {
            val (leanCos, leanSin) = halved(was.lean)
            val (tipCos, tipSin) = halved(-was.tip)
            val turn = listOf(tipSin * leanCos, tipCos * leanSin, tipSin * leanSin, tipCos * leanCos)
            val (i, j, k, w) = turn
            val under = SIDE / 2 - TOP_HEAVY

            return Loose(
                middleX[block] * SIDE - 2 * (i * k + j * w) * under,
                middleY[block] * SIDE - 2 * (j * k - i * w) * under,
                -was.down - (1 - 2 * (i * i + j * j)) * under,
                i, j, k, w,
                going = listOf(0.0, 0.0, -was.sinking),
                spinning = listOf(-was.tipping, was.leaning, 0.0),
            )
        }

        /** The cosine and sine of half the angle of a [slope]. */
        private fun halved(slope: Double): Pair<Double, Double> {
            val cos = 1 / sqrt(1 + slope * slope)
            val half = sqrt((1 + cos) / 2)

            return half to slope * cos / (2 * half)
        }
    }
}

private fun squared(of: Double) = of * of

/** A box that others may run into: a loose block, or what never moves, as a leg of the frame or a block still in the ice. */
private class Solid(val halfX: Double, val halfY: Double, val halfZ: Double, private val before: Loose, val high: Double = 0.0, mass: Double = 0.0, inertia: Double = 0.0, private val shape: DoubleArray = Cube) {
    val places = shape.size / 3
    val reach = (0 until places).maxOf { sqrt(squared(shape[3 * it] * halfX) + squared(shape[3 * it + 1] * halfY) + squared(shape[3 * it + 2] * halfZ)) } + high
    val isFixed = mass == 0.0
    private val perMass = if (isFixed) 0.0 else 1 / mass
    private val perInertia = if (isFixed) 0.0 else 1 / (inertia * mass * SIDE * SIDE)

    var x = before.x
    var y = before.y
    var z = before.z
    private var i = before.i
    private var j = before.j
    private var k = before.k
    private var w = before.w
    private var goingX = before.going[0]
    private var goingY = before.going[1]
    private var goingZ = before.going[2]
    private var spinningX = before.spinning[0]
    private var spinningY = before.spinning[1]
    private var spinningZ = before.spinning[2]
    private var pushX = 0.0
    private var pushY = 0.0
    private var pushZ = 0.0
    private var twistX = 0.0
    private var twistY = 0.0
    private var twistZ = 0.0

    var isAwake = !before.isAtRest
    var hasLanded = before.hasLanded

    /** Which way its right, its far side and its top face, one after the other. */
    val axes = DoubleArray(9)

    init {
        turned()
    }

    private fun turned() {
        axes[0] = 1 - 2 * (j * j + k * k)
        axes[1] = 2 * (i * j + k * w)
        axes[2] = 2 * (i * k - j * w)
        axes[3] = 2 * (i * j - k * w)
        axes[4] = 1 - 2 * (i * i + k * k)
        axes[5] = 2 * (j * k + i * w)
        axes[6] = 2 * (i * k + j * w)
        axes[7] = 2 * (j * k - i * w)
        axes[8] = 1 - 2 * (i * i + j * j)
    }

    /** How far along one of these axes the middle of the box is, and how far it reaches from there. */
    fun along(of: DoubleArray, axis: Int) = (x - high * axes[6]) * of[axis] + (y - high * axes[7]) * of[axis + 1] + (z - high * axes[8]) * of[axis + 2]
    fun reaches(of: DoubleArray, axis: Int) = halfX * side(0, of, axis) + halfY * side(3, of, axis) + halfZ * side(6, of, axis)

    private fun side(own: Int, of: DoubleArray, axis: Int) = abs(axes[own] * of[axis] + axes[own + 1] * of[axis + 1] + axes[own + 2] * of[axis + 2])

    /** Whether a point so far from its middle is in it. */
    fun holds(x: Double, y: Double, z: Double) = abs(x * axes[0] + y * axes[1] + z * axes[2]) < halfX && abs(x * axes[3] + y * axes[4] + z * axes[5]) < halfY &&
        abs(x * axes[6] + y * axes[7] + z * axes[8] + high) < halfZ

    // How far the point where it was last felt is from its middle
    var farX = 0.0
    var farY = 0.0
    var farZ = 0.0

    fun felt(at: Int) {
        val aside = shape[3 * at] * halfX
        val away = shape[3 * at + 1] * halfY
        val up = shape[3 * at + 2] * halfZ - high

        farX = aside * axes[0] + away * axes[3] + up * axes[6]
        farY = aside * axes[1] + away * axes[4] + up * axes[7]
        farZ = aside * axes[2] + away * axes[5] + up * axes[8]
    }

    /** How fast a point of it goes that is so far from its middle. */
    fun speedX(y: Double, z: Double) = goingX + spinningY * z - spinningZ * y
    fun speedY(x: Double, z: Double) = goingY + spinningZ * x - spinningX * z
    fun speedZ(x: Double, y: Double) = goingZ + spinningX * y - spinningY * x

    /** A force on a point of it so far from its middle. */
    fun push(atX: Double, atY: Double, atZ: Double, x: Double, y: Double, z: Double) {
        pushX += x
        pushY += y
        pushZ += z
        twistX += atY * z - atZ * y
        twistY += atZ * x - atX * z
        twistZ += atX * y - atY * x
    }

    fun move(step: Double) {
        goingX += pushX * perMass * step
        goingY += pushY * perMass * step
        goingZ += (pushZ * perMass - GRAVITY) * step
        spinningX += twistX * perInertia * step
        spinningY += twistY * perInertia * step
        spinningZ += twistZ * perInertia * step
        x += goingX * step
        y += goingY * step
        z += goingZ * step

        val half = step / 2
        val fromI = i
        val fromJ = j
        val fromK = k
        val fromW = w
        i += half * (spinningX * fromW + spinningY * fromK - spinningZ * fromJ)
        j += half * (spinningY * fromW + spinningZ * fromI - spinningX * fromK)
        k += half * (spinningZ * fromW + spinningX * fromJ - spinningY * fromI)
        w -= half * (spinningX * fromI + spinningY * fromJ + spinningZ * fromK)
        val long = 1 / sqrt(i * i + j * j + k * k + w * w)
        i *= long
        j *= long
        k *= long
        w *= long
        turned()

        pushX = 0.0
        pushY = 0.0
        pushZ = 0.0
        twistX = 0.0
        twistY = 0.0
        twistZ = 0.0
    }

    /** Comes to rest where it lies, once it has hardly moved since it was made, as a tick began. */
    fun rest() {
        val hasMoved = abs(x - before.x) + abs(y - before.y) + abs(z - before.z) > RESTING
        val hasTurned = abs(i - before.i) + abs(j - before.j) + abs(k - before.k) + abs(w - before.w) > RESTING_TURN

        // One that landed in this tick has been here for a part of it only
        if (before.hasLanded && !hasMoved && !hasTurned) isAwake = false
    }

    fun loose() = if (isAwake) Loose(x, y, z, i, j, k, w, listOf(goingX, goingY, goingZ), listOf(spinningX, spinningY, spinningZ), hasLanded) else Loose(x, y, z, i, j, k, w, hasLanded = hasLanded)
}

/** Where a box is felt: at its corners and in the middle of its edges, each as parts of its half sides. */
private val Corners = (0 until 8).map { listOf(it % 2, it / 2 % 2, it / 4).map { side -> side * 2 - 1.0 } }
private val Edges = (0 until 3).flatMap { flat -> (0 until 4).map { listOf(it % 2, it / 2).map { side -> side * 2 - 1.0 }.toMutableList().apply { add(flat, 0.0) } } }
private val Cube = (Corners + Edges).flatten().toDoubleArray()

/** The big block is felt at the head, the raised hand, the elbow and the other skate of the bear on it, too. */
private val Slab = Cube + doubleArrayOf(0.08, 0.0, 5.2, 0.23, -0.37, 4.5, 0.03, 0.24, 4.7, -0.64, -0.29, 4.2, 0.67, 0.14, 3.1, 0.9, 0.39, 1.2, 0.9, 0.39, 2.2)

/** The legs of the frame: two plates at each corner, that never move. */
private val Legs = listOf(-1, 1).flatMap { aside ->
    listOf(-1, 1).flatMap { away ->
        listOf(3.1 to 3.75, 3.75 to 3.1).map { (x, y) ->
            Solid((if (x < y) 0.55 else 0.05) * SIDE, (if (x < y) 0.05 else 0.55) * SIDE, 1.1 * SIDE, Loose((3 + aside * x) * SIDE, (3 + away * y) * SIDE, -2.3 * SIDE, 0.0, 0.0, 0.0, 1.0))
        }
    }
}

/** The blocks that have come out, under the frame, as they fall, tumble over each other and come to lie. */
internal class Heap(private val bodies: List<Body>) {
    private val solids = Array(BLOCKS + 1) { block -> bodies.getOrNull(block)?.loose?.let { solid(block, it) } }

    /** The blocks still in the ice, which a loose one runs into and does not move: as they were as the tick began. */
    private val fixed by lazy { Array(BLOCKS) { block -> Solid(half(block), half(block), SIDE / 2, Loose.leaving(block, bodies[block]).rested(), TOP_HEAVY) } }

    /** When in the tick each small block landed, in milliseconds, and when the big one did. */
    val hits = mutableListOf<Int>()
    var crash: Int? = null
        private set

    /** Whether any has yet to land. */
    val isFalling get() = solids.any { it != null && it.isAwake && !it.hasLanded }

    operator fun contains(block: Int) = solids[block] != null

    fun loose(block: Int) = solids[block]?.loose()

    /** A block that comes out as it [was] in the ice. */
    fun add(block: Int, was: Body) {
        solids[block] = solid(block, Loose.leaving(block, was)).apply { isAwake = true }
    }

    private fun half(block: Int) = if (block == BIG) SIDE else SIDE / 2

    private fun solid(block: Int, at: Loose) =
        Solid(half(block), half(block), SIDE / 2, at, TOP_HEAVY, mass(block), if (block == BIG) SLAB_INERTIA else CUBE_INERTIA, if (block == BIG) Slab else Cube)

    /** All a step on, so many [millis] into the tick. */
    fun step(millis: Int) {
        for (block in 0 until BLOCKS) {
            val one = solids[block] ?: continue
            if (!one.isAwake) continue
            var hasTouched = onTable(one)

            for (other in 0 until BLOCKS) {
                val near = solids[other] ?: fixed[other]
                // Of two that both move, each pair but once
                if (other == block || near.isAwake && other < block) continue
                if (touching(one, near) && near.hasLanded) hasTouched = true
            }
            for (leg in Legs) touching(one, leg)

            if (hasTouched && !one.hasLanded) {
                one.hasLanded = true
                if (block == BIG) crash = millis else hits += millis
            }
        }
        for (each in solids) if (each != null && each.isAwake) each.move(STEP * STEPS)
    }

    fun rest() {
        for (each in solids) if (each != null && each.isAwake) each.rest()
    }

    /** How a block is pushed where it touches: which way, and at how many places, each so far from its middle. */
    private var wayX = 0.0
    private var wayY = 0.0
    private var wayZ = 1.0
    private var places = 0
    private val place = DoubleArray(6 * Slab.size)
    private val deep = DoubleArray(2 * Slab.size)

    private fun touchedAt(x: Double, y: Double, z: Double, deepBy: Double) {
        place[3 * places] = x
        place[3 * places + 1] = y
        place[3 * places + 2] = z
        deep[places++] = deepBy
    }

    private fun onTable(one: Solid): Boolean {
        val isDown = against(one, 0.0, 0.0, 1.0, one.z + TABLE)

        against(one, 1.0, 0.0, 0.0, one.x + ASTRAY)
        against(one, -1.0, 0.0, 0.0, ACROSS * SIDE + ASTRAY - one.x)
        against(one, 0.0, 1.0, 0.0, one.y + ASTRAY)
        against(one, 0.0, -1.0, 0.0, ACROSS * SIDE + BEYOND - one.y)
        return isDown
    }

    /** Whether a block whose middle is so [far] in front of a flat thing that never moves touches it, which pushes it back that way. */
    private fun against(one: Solid, x: Double, y: Double, z: Double, far: Double): Boolean {
        if (far > one.reach) return false

        places = 0
        wayX = x
        wayY = y
        wayZ = z
        for (at in 0 until one.places) {
            one.felt(at)
            val into = -far - one.farX * x - one.farY * y - one.farZ * z
            if (into > 0) touchedAt(one.farX, one.farY, one.farZ, into)
        }
        pressed(one, null)
        return places > 0
    }

    /** Whether two touch, which pushes them apart the shortest way that is square to a side of either. */
    private fun touching(one: Solid, other: Solid): Boolean {
        val x = one.x - other.x
        val y = one.y - other.y
        val z = one.z - other.z
        val reach = one.reach + other.reach
        if (x * x + y * y + z * z > reach * reach) return false

        var least = Double.MAX_VALUE
        for (at in 0 until 6) {
            val axes = if (at < 3) one.axes else other.axes
            val axis = at % 3 * 3
            val apart = one.along(axes, axis) - other.along(axes, axis)
            val overlap = one.reaches(axes, axis) + other.reaches(axes, axis) - abs(apart)
            if (overlap <= 0) return false
            if (overlap >= least) continue

            val way = if (apart < 0) -1.0 else 1.0
            least = overlap
            wayX = axes[axis] * way
            wayY = axes[axis + 1] * way
            wayZ = axes[axis + 2] * way
        }

        // Where a corner or the middle of an edge of either is in the other, or where only two edges cross, halfway between them
        places = 0
        for (at in 0 until one.places) {
            one.felt(at)
            if (other.holds(x + one.farX, y + one.farY, z + one.farZ)) touchedAt(one.farX, one.farY, one.farZ, least)
        }
        for (at in 0 until other.places) {
            other.felt(at)
            if (one.holds(other.farX - x, other.farY - y, other.farZ - z)) touchedAt(other.farX - x, other.farY - y, other.farZ - z, least)
        }
        if (places == 0) touchedAt(-x / 2, -y / 2, -z / 2, least)
        pressed(one, other)
        return true
    }

    /** Pushes [one] out of the [other], or of the table, at each place where they touch, and rubs it. */
    private fun pressed(one: Solid, other: Solid?) {
        for (at in 0 until places) {
            val x = place[3 * at]
            val y = place[3 * at + 1]
            val z = place[3 * at + 2]
            val atX = one.x + x - (other?.x ?: 0.0)
            val atY = one.y + y - (other?.y ?: 0.0)
            val atZ = one.z + z - (other?.z ?: 0.0)
            val overX = one.speedX(y, z) - (other?.speedX(atY, atZ) ?: 0.0)
            val overY = one.speedY(x, z) - (other?.speedY(atX, atZ) ?: 0.0)
            val overZ = one.speedZ(x, y) - (other?.speedZ(atX, atY) ?: 0.0)
            val apart = overX * wayX + overY * wayY + overZ * wayZ
            if (deep[at] > DEEP && apart > PARTING) continue

            // As stiff at many places as at the four corners of a side
            val press = maxOf(0.0, STIFF * minOf(deep[at], DEEP) - DAMPING * apart) * minOf(1.0, 4.0 / places)
            val slipX = overX - apart * wayX
            val slipY = overY - apart * wayY
            val slipZ = overZ - apart * wayZ
            val slip = sqrt(slipX * slipX + slipY * slipY + slipZ * slipZ)
            val rub = if (slip == 0.0) 0.0 else minOf((if (other == null) CLOTH else RUB) * press / slip, STOPPED * MASS / (STEP * STEPS) / maxOf(4, places))
            val byX = press * wayX - rub * slipX
            val byY = press * wayY - rub * slipY
            val byZ = press * wayZ - rub * slipZ

            one.push(x, y, z, byX, byY, byZ)
            if (other == null || other.isFixed) continue
            if (!other.isAwake && (press > WAKING || deep[at] > DEEP)) wake(other)
            if (other.isAwake) other.push(atX, atY, atZ, -byX, -byY, -byZ)
        }
    }

    /** One that is moved, and what may lie on it. */
    private fun wake(one: Solid) {
        one.isAwake = true
        for (each in solids) {
            if (each != null && !each.isAwake && each.z > one.z + SIDE / 4 && abs(each.x - one.x) + abs(each.y - one.y) < one.reach + each.reach) wake(each)
        }
    }

    companion object {
        /** How many steps of the ice go into one of the heap, where nothing is as stiff. */
        const val STEPS = 2
    }
}
