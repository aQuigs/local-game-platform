package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Lengths are in millimeters, times in seconds, masses in kilograms and forces in thousandths of a newton

private const val STEPS = 48
private const val STEP = Stacking.TICK / STEPS

/** As many to a unit as a block's turn is told in, and how fast it goes. Its place, and how fast it turns, are told in thousandths. */
internal const val TURNED = 100_000.0
private const val FAST = 10.0

/** What a block weighs, and how much harder than it is it has to be to turn about its long side for the steps to stay steady. */
private const val MASS = 0.015
private const val GRAVITY = 9810.0
private const val ROLL = 2.6

/** How hard wood pushes back for each millimeter it is pressed in, and for how fast. */
private const val STIFF = 1700.0
private const val DAMP = 0.65

/** How many times as stiff and as heavy a block is that stands, though not its weight, how much of that it gains a tick, and what it has once the tower falls. */
private const val STANDS = 8.0
private const val FIRMS = 0.12
private const val FALLEN = 2.0

/** How fast one goes that is as light as it is, how much of a push is lost as two part, and how fast they part then. */
private const val FALLS = 160.0
private const val LOSES = 0.75
private const val SPRINGS = 250.0

/** How fast wood goes over wood that slides, how near two are that may touch, how far a block goes at most before that is looked at again, and one that stays, and how fast two are eased apart that turn up in each other. */
private const val SLIPS = 3.0
private const val NEAR = 0.6
private const val STRIDE = 2.5
private const val STAYS = 0.12
private const val PARTS = 4.0

/** How fast a block goes at most that stands still, for how many ticks until the tower rests, and how fast what goes slower than this creaks to a halt. */
private const val STILL = 0.35
private const val RESTS = 24
private const val CREAKS = 5.0
private const val HARDLY = 40.0

/** How far apart the middles of two that touch are at most, squared, and how high that of one that touches the table. */
private const val REACH = 6700.0
private const val FLOOR = 45.0

/** How hard a hand draws at a block for each millimeter, and for how fast; the same for how it keeps it from turning, and how hard at most. */
private const val GRIP = 500.0
private const val EASES = 6.0
private const val LEVEL = 350_000.0
private const val STEADIES = 1400.0
private const val FIRM = 60_000.0

internal fun length(x: Double, y: Double, z: Double = 0.0): Double = sqrt(x * x + y * y + z * z)

/** One block, the number [at] its place in the piece, and how it goes. The table is one as well, which nothing moves. */
class WoodBlock internal constructor(val at: Int, thick: Double) {
    /** Half of how long, wide and thick it is, and where those sides point. */
    val half = doubleArrayOf(LONG / 2, WIDE / 2, thick / 2)
    val axes = DoubleArray(9)
    private val inverse = DoubleArray(6)

    // Where its middle is, how it is turned, as a quaternion, and how fast it goes and turns
    var x = 0.0
        private set
    var y = 0.0
        private set
    var z = 0.0
        private set
    internal var qx = 0.0
    internal var qy = 0.0
    internal var qz = 0.0
    internal var qw = 1.0
    internal var vx = 0.0
    internal var vy = 0.0
    internal var vz = 0.0
    internal var wx = 0.0
    internal var wy = 0.0
    internal var wz = 0.0

    // What pushes and twists it in a step, and how far it has turned since its sides were worked out
    private var fx = 0.0
    private var fy = 0.0
    private var fz = 0.0
    private var tx = 0.0
    private var ty = 0.0
    private var tz = 0.0
    internal var sx = 0.0
    internal var sy = 0.0
    internal var sz = 0.0

    /** How many times as stiff and heavy as wood it is now, and how far it has gone since where it touches was looked at. */
    internal var firm = STANDS
    internal var strayed = STAYS

    init {
        turn()
    }

    /** Puts it where it is [told] to be, and has it go as fast. */
    fun put(told: List<Int>) {
        val turned = told.subList(3, 7).map { it.toDouble() }
        val long = sqrt(turned[0] * turned[0] + turned[1] * turned[1] + turned[2] * turned[2] + turned[3] * turned[3]).takeIf { it > 0 } ?: 1.0

        x = told[0] / BlockTower.FINE
        y = told[1] / BlockTower.FINE
        z = told[2] / BlockTower.FINE
        qx = turned[0] / long
        qy = turned[1] / long
        qz = turned[2] / long
        qw = turned[3] / long
        if (told.size > 7) {
            vx = told[7] / FAST
            vy = told[8] / FAST
            vz = told[9] / FAST
            wx = told[10] / BlockTower.FINE
            wy = told[11] / BlockTower.FINE
            wz = told[12] / BlockTower.FINE
        }
        turn()
    }

    /** Where it is as it is told, and how fast it goes too if that [matters]. */
    fun told(matters: Boolean = false): List<Int> {
        val at = listOf(x, y, z).map { (it * BlockTower.FINE).roundToInt() } + listOf(qx, qy, qz, qw).map { (it * TURNED).roundToInt() }

        return if (matters) at + listOf(vx, vy, vz).map { (it * FAST).roundToInt() } + listOf(wx, wy, wz).map { (it * BlockTower.FINE).roundToInt() } else at
    }

    /** Over what place of the table its middle is in so many [seconds], as it goes now. */
    fun ahead(seconds: Double): Pair<Double, Double> = x + vx * seconds to y + vy * seconds

    /** How fast any part of it goes at the most. */
    internal val speed: Double get() = length(vx, vy, vz) + 30 * length(wx, wy, wz)

    /** How far it reaches from its middle along a way. */
    fun reach(x: Double, y: Double, z: Double): Double =
        half[0] * abs(axes[0] * x + axes[1] * y + axes[2] * z) + half[1] * abs(axes[3] * x + axes[4] * y + axes[5] * z) + half[2] * abs(axes[6] * x + axes[7] * y + axes[8] * z)

    /** Works out where its sides point, and how hard it is to turn, from how it is turned. */
    private fun turn() {
        axes[0] = 1 - 2 * (qy * qy + qz * qz)
        axes[1] = 2 * (qx * qy + qz * qw)
        axes[2] = 2 * (qx * qz - qy * qw)
        axes[3] = 2 * (qx * qy - qz * qw)
        axes[4] = 1 - 2 * (qx * qx + qz * qz)
        axes[5] = 2 * (qy * qz + qx * qw)
        axes[6] = 2 * (qx * qz + qy * qw)
        axes[7] = 2 * (qy * qz - qx * qw)
        axes[8] = 1 - 2 * (qx * qx + qy * qy)

        val (hx, hy, hz) = half
        val ix = 3 / (ROLL * MASS * (hy * hy + hz * hz))
        val iy = 3 / (MASS * (hx * hx + hz * hz))
        val iz = 3 / (MASS * (hx * hx + hy * hy))
        var k = 0
        for (r in 0..2) for (c in r..2) inverse[k++] = ix * axes[r] * axes[c] + iy * axes[3 + r] * axes[3 + c] + iz * axes[6 + r] * axes[6 + c]
    }

    internal fun push(fx: Double, fy: Double, fz: Double, tx: Double, ty: Double, tz: Double) {
        this.fx += fx
        this.fy += fy
        this.fz += fz
        this.tx += tx
        this.ty += ty
        this.tz += tz
    }

    internal fun step() {
        val time = STEP / firm
        val push = time / MASS
        val tx = tx * time
        val ty = ty * time
        val tz = tz * time

        vx += fx * push
        vy += fy * push
        vz += fz * push - GRAVITY * time
        wx += inverse[0] * tx + inverse[1] * ty + inverse[2] * tz
        wy += inverse[1] * tx + inverse[3] * ty + inverse[4] * tz
        wz += inverse[2] * tx + inverse[4] * ty + inverse[5] * tz
        x += vx * STEP
        y += vy * STEP
        z += vz * STEP
        sx += wx * STEP
        sy += wy * STEP
        sz += wz * STEP
        fx = 0.0
        fy = 0.0
        fz = 0.0
        this.tx = 0.0
        this.ty = 0.0
        this.tz = 0.0
    }

    /** Turns it by as much as it has since it was last looked at, and has it creak to a halt. */
    internal fun settle(time: Double) {
        val fast = speed

        strayed += fast * time
        if (fast < HARDLY) {
            val left = 1 - CREAKS * time * (1 - fast / HARDLY)
            vx *= left
            vy *= left
            vz *= left
            wx *= left
            wy *= left
            wz *= left
        }

        val x = sx / 2
        val y = sy / 2
        val z = sz / 2
        val nx = qx + x * qw + y * qz - z * qy
        val ny = qy + y * qw + z * qx - x * qz
        val nz = qz + z * qw + x * qy - y * qx
        val nw = qw - x * qx - y * qy - z * qz
        val long = 1 / sqrt(nx * nx + ny * ny + nz * nz + nw * nw)

        qx = nx * long
        qy = ny * long
        qz = nz * long
        qw = nw * long
        sx = 0.0
        sy = 0.0
        sz = 0.0
        turn()
    }

    companion object {
        /** How long, wide and thick a block is, but that no two are quite as thick. */
        const val LONG = 75.0
        const val WIDE = 24.65
        const val THICK = 15.0
    }
}

/** A point where two touch: where it is from the middle of each, how far apart they are there, how hard it pushes, and how far friction is stretched. */
private class Contact(val ax: Double, val ay: Double, val az: Double, val bx: Double, val by: Double, val bz: Double, var gap: Double) {
    /** What it does not push back yet of how deep the two are in each other. */
    var slack = if (gap < 0) gap else 0.0
    var load = 0.0
    var dx = 0.0
    var dy = 0.0
    var dz = 0.0
}

/** Where two blocks touch, or may: the way from the one to the other, and each point where they do. */
private class Touch(val one: WoodBlock, val two: WoodBlock, val nx: Double, val ny: Double, val nz: Double) {
    private val pair = one to two
    val points = ArrayList<Contact>(4)

    /** Has them touch at a place as well, so far apart. */
    fun at(x: Double, y: Double, z: Double, gap: Double) = apply { points += Contact(x - one.x, y - one.y, z - one.z, x - two.x, y - two.y, z - two.z, gap) }

    /** Friction goes on from how far it was stretched where the same two touched at nearly the same place. */
    fun recall(before: Touch?) {
        if (before == null || before.nx * nx + before.ny * ny + before.nz * nz < 0.9) return

        for (point in points) {
            var nearest: Contact? = null
            var least = 16.0

            for (was in before.points) {
                val x = was.ax - point.ax
                val y = was.ay - point.ay
                val z = was.az - point.az
                val far = x * x + y * y + z * z
                if (far < least) {
                    nearest = was
                    least = far
                }
            }
            if (nearest == null) continue

            val along = nearest.dx * nx + nearest.dy * ny + nearest.dz * nz
            point.dx = nearest.dx - along * nx
            point.dy = nearest.dy - along * ny
            point.dz = nearest.dz - along * nz
            point.load = nearest.load
            point.slack = nearest.slack
        }
    }

    /** Pushes the two apart at each point, and drags at what slides. Has [heard] how fast they come together, and how hard they rub. */
    fun press(heard: Timber) {
        val firm = minOf(one.firm, two.firm)
        val stiff = STIFF * firm
        val damp = DAMP * firm
        val wx = one.wx
        val wy = one.wy
        val wz = one.wz
        val ux = two.vx - one.vx
        val uy = two.vy - one.vy
        val uz = two.vz - one.vz
        val ox = two.wx
        val oy = two.wy
        val oz = two.wz
        var fx = 0.0
        var fy = 0.0
        var fz = 0.0
        var sx = 0.0
        var sy = 0.0
        var sz = 0.0
        var tx = 0.0
        var ty = 0.0
        var tz = 0.0
        var hit = 0.0

        for (point in points) {
            var x = ux + oy * point.bz - oz * point.by - (wy * point.az - wz * point.ay)
            var y = uy + oz * point.bx - ox * point.bz - (wz * point.ax - wx * point.az)
            var z = uz + ox * point.by - oy * point.bx - (wx * point.ay - wy * point.ax)

            val apart = x * nx + y * ny + z * nz
            point.gap += apart * STEP
            if (point.slack < 0) point.slack += PARTS * STEP
            val gap = point.gap - (if (point.slack < 0) point.slack else 0.0)
            if (gap >= 0) {
                point.load = 0.0
                point.dx = 0.0
                point.dy = 0.0
                point.dz = 0.0
                continue
            }

            var push = -stiff * gap
            if (apart > 0) push *= 1 - LOSES * (if (apart < SPRINGS) apart / SPRINGS else 1.0)
            push -= damp * apart
            if (push < 0) push = 0.0
            if (point.load == 0.0 && -apart > hit) hit = -apart
            point.load = push

            x -= apart * nx
            y -= apart * ny
            z -= apart * nz
            val dx = point.dx + x * STEP
            val dy = point.dy + y * STEP
            val dz = point.dz + z * STEP
            var gx = -stiff * dx - damp * x
            var gy = -stiff * dy - damp * y
            var gz = -stiff * dz - damp * z
            val slides = x * x + y * y + z * z
            val isSliding = slides > SLIPS * SLIPS
            val most = (if (isSliding) Feel.RUBS else Feel.HOLDS) * push
            val pull = gx * gx + gy * gy + gz * gz
            if (pull > most * most) {
                val part = most / sqrt(pull)
                gx *= part
                gy *= part
                gz *= part
                point.dx = -gx / stiff
                point.dy = -gy / stiff
                point.dz = -gz / stiff
                if (isSliding) heard.rub += most * slides
            } else {
                point.dx = dx
                point.dy = dy
                point.dz = dz
            }

            gx += push * nx
            gy += push * ny
            gz += push * nz
            fx += gx
            fy += gy
            fz += gz
            sx += point.ay * gz - point.az * gy
            sy += point.az * gx - point.ax * gz
            sz += point.ax * gy - point.ay * gx
            tx += point.by * gz - point.bz * gy
            ty += point.bz * gx - point.bx * gz
            tz += point.bx * gy - point.by * gx
        }
        one.push(-fx, -fy, -fz, -sx, -sy, -sz)
        two.push(fx, fy, fz, tx, ty, tz)
        if (hit > 0) heard.hits[pair] = maxOf(hit, heard.hits[pair] ?: 0.0)
    }
}

/** A hand on a [block], at a point of it told from its middle along its sides, which takes that [to] a place, [push]ing so hard at most, and keeps the block [turned] as it was. */
internal class Hand(private val block: WoodBlock, private val grip: List<Double>, var push: Double = Feel.PUSH) {
    var to: List<Double> = listOf(block.x + from(0), block.y + from(1), block.z + from(2))
    var turned: List<Double> = listOf(block.qx, block.qy, block.qz, block.qw)

    /** How hard it pushed last. */
    var pressed = 0.0
        private set

    /** The point it has, from the middle of the block. */
    private fun from(c: Int) = grip[0] * block.axes[c] + grip[1] * block.axes[3 + c] + grip[2] * block.axes[6 + c]

    fun hold() = with(block) {
        val x = from(0)
        val y = from(1)
        val z = from(2)

        var fx = GRIP * (to[0] - this.x - x) - EASES * (vx + wy * z - wz * y)
        var fy = GRIP * (to[1] - this.y - y) - EASES * (vy + wz * x - wx * z)
        var fz = GRIP * (to[2] - this.z - z) - EASES * (vz + wx * y - wy * x)
        val hard = length(fx, fy, fz)
        val part = if (hard > push) push / hard else 1.0
        pressed = hard * part
        fx *= part
        fy *= part
        fz *= part

        val (ux, uy, uz, uw) = turned
        val side = if (uw * qw + ux * qx + uy * qy + uz * qz < 0) -2 else 2
        val tx = LEVEL * (side * (ux * qw - uw * qx - uy * qz + uz * qy) - sx) - STEADIES * wx
        val ty = LEVEL * (side * (uy * qw - uw * qy - uz * qx + ux * qz) - sy) - STEADIES * wy
        val tz = LEVEL * (side * (uz * qw - uw * qz - ux * qy + uy * qx) - sz) - STEADIES * wz
        val firm = length(tx, ty, tz)
        val eased = if (firm > FIRM) FIRM / firm else 1.0

        push(fx, fy, fz, y * fz - z * fy + tx * eased, z * fx - x * fz + ty * eased, x * fy - y * fx + tz * eased)
    }
}

/**
 * How a tower of wooden blocks moves, a tick at a time: so many as there are of [thick], in thousandths of a millimeter, each [put][WoodBlock.put] where it is
 * told to be. Where two touch, or one the table, each corner of what they share pushes back the harder the deeper it is pressed in, and drags with friction
 * that holds until it slips. So how loose a block is, how the tower leans and how it falls all come of how thick each is and of how it was laid.
 *
 * The page has it step for step in timber.js, and both come to the same to the last bit, as they only add, take away, multiply, divide and take square
 * roots, in the same order. A change to one is a change to both, and `TowerAlikeTest` fails where they part.
 */
internal class Timber(thick: List<Int>, told: List<List<Int>>) {
    private val table = WoodBlock(-1, 0.0).apply { strayed = 0.0 }
    val blocks = thick.mapIndexed { at, each -> WoodBlock(at, each / BlockTower.FINE).apply { put(told[at]) } }
    private var touches = emptyList<Touch>()
    private var still = 0
    private var firmest = STANDS

    /** What has hold of a block, if anything, and which one is off the tower in it, as light as it is. */
    var hand: Hand? = null
    var carried: WoodBlock? = null

    /** How fast each two came together that did in the last tick, a block with the table too, and how hard, and by the square how fast, wood slid on wood. */
    val hits = HashMap<Pair<WoodBlock, WoodBlock>, Double>()
    var rub = 0.0

    init {
        look()
        // Whatever presses into another here did as much before it was told, so none is eased apart
        for (touch in touches) for (point in touch.points) point.slack = 0.0
    }

    /** How hard a block is borne by what is under it. */
    fun carries(block: WoodBlock): Double = touches.filter { it.two === block && it.nz > 0.7 || it.one === block && it.nz < -0.7 }.sumOf { touch -> touch.points.sumOf { it.load } }

    val isStill: Boolean get() = still >= RESTS

    /** That it has stood all along, until something touches it. */
    fun stands() {
        still = RESTS
    }

    /** That it falls, when nothing in it has to stand still to a hair any more, and it all goes as fast as it would. */
    fun falls() {
        firmest = FALLEN
        hand = null
    }

    /** Works out anew where any two touch, but for those that have hardly moved. */
    private fun look() {
        val last = touches
        val found = ArrayList<Touch>(last.size + 8)
        var from = 0

        for (first in -1..blocks.lastIndex) {
            val one = if (first < 0) table else blocks[first]

            for (at in first + 1..blocks.lastIndex) {
                val two = blocks[at]
                val x = two.x - one.x
                val y = two.y - one.y
                val z = two.z - one.z
                if (if (one === table) z > FLOOR else x * x + y * y + z * z > REACH) continue

                // Both lists are in the order of the two that touch
                while (from < last.size && (last[from].one.at < one.at || last[from].one === one && last[from].two.at < at)) from++
                val before = last.getOrNull(from)?.takeIf { it.one === one && it.two === two }
                val stays = before != null && one.strayed < STAYS && two.strayed < STAYS
                val touch = if (stays) before else (if (one === table) onTable(table, two) else touching(one, two, x, y, z))?.also { it.recall(before) }
                if (touch != null) found += touch
            }
        }
        touches = found
        for (block in blocks) if (block.strayed >= STAYS) block.strayed = 0.0
    }

    private val fastest: Double get() = blocks.maxOf { it.speed }

    fun tick() {
        hits.clear()
        rub = 0.0
        if (hand != null) still = 0
        if (isStill) return

        var done = 0
        while (done < STEPS) {
            val needs = fastest * Stacking.TICK / STRIDE
            val steps = minOf(STEPS - done, STEPS / (if (needs > 4) 8 else if (needs > 2) 4 else if (needs > 1) 2 else 1))

            repeat(steps) {
                for (touch in touches) touch.press(this)
                hand?.hold()
                for (block in blocks) block.step()
            }
            done += steps
            for (block in blocks) block.settle(steps * STEP)
            look()
        }
        for (block in blocks) block.firm = if (block === carried || block.speed > FALLS) 1.0 else minOf(firmest, block.firm + FIRMS)
        still = if (fastest < STILL && blocks.all { it.firm == firmest }) still + 1 else 0
    }
}

/** The corners of a block that touch the table, or may. */
private fun onTable(table: WoodBlock, block: WoodBlock): Touch? {
    val touch = Touch(table, block, 0.0, 0.0, 1.0)
    val axes = block.axes

    for (corner in 0..7) {
        val a = (if (corner and 1 != 0) 1 else -1) * block.half[0]
        val b = (if (corner and 2 != 0) 1 else -1) * block.half[1]
        val c = (if (corner and 4 != 0) 1 else -1) * block.half[2]
        val up = block.z + a * axes[2] + b * axes[5] + c * axes[8]

        if (up < NEAR) touch.at(block.x + a * axes[0] + b * axes[3] + c * axes[6], block.y + a * axes[1] + b * axes[4] + c * axes[7], up, up)
    }
    return touch.takeIf { it.points.isNotEmpty() }
}

/** Where one block touches another that is so far from it, or may: by a face of either, or by an edge of each only where that is plainly the shorter way out. */
private fun touching(one: WoodBlock, two: WoodBlock, x: Double, y: Double, z: Double): Touch? {
    val a = one.axes
    val b = two.axes
    var best = -1e9
    var which = -1
    var side = 1

    for (k in 0..5) {
        val (of, other) = if (k < 3) one to two else two to one
        val o = 3 * (k % 3)
        val far = x * of.axes[o] + y * of.axes[o + 1] + z * of.axes[o + 2]
        val apart = abs(far) - (of.half[k % 3] + other.reach(of.axes[o], of.axes[o + 1], of.axes[o + 2]))
        if (apart > NEAR) return null
        // One face is kept to over another that is as good, or a block would flicker between the two
        if (apart > best + 0.05) {
            best = apart
            which = k
            side = if (far < 0) -1 else 1
        }
    }

    var edge: Touch? = null
    var least = best * 0.9 + 0.2
    for (u in 0..6 step 3) {
        for (v in 0..6 step 3) {
            var nx = a[u + 1] * b[v + 2] - a[u + 2] * b[v + 1]
            var ny = a[u + 2] * b[v] - a[u] * b[v + 2]
            var nz = a[u] * b[v + 1] - a[u + 1] * b[v]
            val long = length(nx, ny, nz)
            if (long < 0.05) continue

            val sign = if (x * nx + y * ny + z * nz < 0) -long else long
            nx /= sign
            ny /= sign
            nz /= sign
            val apart = x * nx + y * ny + z * nz - (one.reach(nx, ny, nz) + two.reach(nx, ny, nz))
            if (apart > NEAR) return null
            if (apart > least) {
                least = apart
                edge = crossing(one, two, nx, ny, nz, u, v, apart)
            }
        }
    }

    return edge ?: if (which < 3) facing(one, two, which, side, isFirst = true) else facing(two, one, which - 3, -side, isFirst = false)
}

/** Where an edge of the one crosses an edge of the other, halfway between the two. */
private fun crossing(one: WoodBlock, two: WoodBlock, nx: Double, ny: Double, nz: Double, u: Int, v: Int, gap: Double): Touch {
    // The middle of the edge of a block that is the farthest along the way, of those along one of its axes
    fun middle(block: WoodBlock, along: Int, sign: Int): DoubleArray {
        val axes = block.axes
        val at = doubleArrayOf(block.x, block.y, block.z)

        for (c in 0..6 step 3) {
            if (c == along) continue
            val out = (if (axes[c] * nx + axes[c + 1] * ny + axes[c + 2] * nz > 0) sign else -sign) * block.half[c / 3]
            for (d in 0..2) at[d] += out * axes[c + d]
        }
        return at
    }
    val from = middle(one, u, 1)
    val to = middle(two, v, -1)
    val (ux, uy, uz) = one.axes.copyOfRange(u, u + 3)
    val (vx, vy, vz) = two.axes.copyOfRange(v, v + 3)
    val x = to[0] - from[0]
    val y = to[1] - from[1]
    val z = to[2] - from[2]
    val uv = ux * vx + uy * vy + uz * vz
    val along = x * ux + y * uy + z * uz
    val beside = x * vx + y * vy + z * vz
    val s = (along - uv * beside) / (1 - uv * uv)
    val t = (uv * along - beside) / (1 - uv * uv)

    return Touch(one, two, nx, ny, nz).at((from[0] + s * ux + to[0] + t * vx) / 2, (from[1] + s * uy + to[1] + t * vy) / 2, (from[2] + s * uz + to[2] + t * vz) / 2, gap)
}

/** Where the face of one that looks at the other has a face of that over it: the corners of what the two share. */
private fun facing(one: WoodBlock, two: WoodBlock, k: Int, side: Int, isFirst: Boolean): Touch? {
    val a = one.axes
    val b = two.axes
    val nx = side * a[3 * k]
    val ny = side * a[3 * k + 1]
    val nz = side * a[3 * k + 2]

    // The face of the other that looks back the most
    var back = 0
    var most = 0.0
    for (c in 0..6 step 3) {
        val part = b[c] * nx + b[c + 1] * ny + b[c + 2] * nz
        if (abs(part) > abs(most)) {
            most = part
            back = c
        }
    }

    // Its corners from the middle of this one, cut off where this one ends
    val right = (back + 3) % 9
    val up = (back + 6) % 9
    val out = (if (most < 0) 1 else -1) * two.half[back / 3]
    var shape = CORNERS.map { (r, u) ->
        val far = r * two.half[right / 3]
        val high = u * two.half[up / 3]

        doubleArrayOf(
            two.x - one.x + out * b[back] + far * b[right] + high * b[up],
            two.y - one.y + out * b[back + 1] + far * b[right + 1] + high * b[up + 1],
            two.z - one.z + out * b[back + 2] + far * b[right + 2] + high * b[up + 2],
        )
    }
    for (c in intArrayOf((k + 1) % 3, (k + 2) % 3)) {
        shape = shape.within(a[3 * c], a[3 * c + 1], a[3 * c + 2], one.half[c])
        shape = shape.within(-a[3 * c], -a[3 * c + 1], -a[3 * c + 2], one.half[c])
    }

    val touch = if (isFirst) Touch(one, two, nx, ny, nz) else Touch(two, one, -nx, -ny, -nz)
    for ((x, y, z) in shape) {
        val gap = x * nx + y * ny + z * nz - one.half[k]

        if (gap <= NEAR) touch.at(one.x + x - nx * gap / 2, one.y + y - ny * gap / 2, one.z + z - nz * gap / 2, gap)
    }
    return touch.takeIf { it.points.isNotEmpty() }
}

/** The corners of a face, in order. */
private val CORNERS = listOf(1 to 1, -1 to 1, -1 to -1, 1 to -1)

/** What is left of a shape no farther than [most] along a way. */
private fun List<DoubleArray>.within(x: Double, y: Double, z: Double, most: Double): List<DoubleArray> {
    if (isEmpty()) return this
    val left = ArrayList<DoubleArray>(8)
    var from = last()
    var inside = most - (x * from[0] + y * from[1] + z * from[2])

    for (to in this) {
        val next = most - (x * to[0] + y * to[1] + z * to[2])
        val by = inside / (inside - next)

        if (inside * next < 0) left += doubleArrayOf(from[0] + (to[0] - from[0]) * by, from[1] + (to[1] - from[1]) * by, from[2] + (to[2] - from[2]) * by)
        if (next >= 0) left += to
        from = to
        inside = next
    }
    return left
}
