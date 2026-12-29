package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.serialization.Serializable

/** How long a tick is, in seconds, and in how many steps it is worked out: enough that no disk slides through another between two. */
internal const val TICK = Spun.TICK / 1000.0
private const val STEPS = 30
private const val STEP = TICK / STEPS

private const val GRAVITY = 9.81

// Judgment, as nothing measures these
/** How much speed a disk loses each second on the lining of a gutter, and how much it keeps off its walls. */
private const val LINING = 2.5
private const val WALL = 0.3

/** How far a disk that falls tips over on its way, in radians. */
private const val TIPS = 0.9

/** How fast two disks must come together to be heard. */
private const val LOUD = 0.06

/**
 * What disks are like on a [bed]: how much speed one loses each second, how much of how fast two come together they part with, how much their rims grip each other for how
 * hard they are pressed together, how high above the bed the middle of a disk's weight is, [heavyAt], and how much lower than its sides the middle of its width lies,
 * its [hollow], too little to be seen.
 */
class Glide(val bed: Lane.Bed, val slowing: Double, val springs: Double, val grips: Double, heavyAt: Double = bed.tall / 2, private val hollow: Double = 0.0) {
    /** How much more a disk's leading edge bears than its middle does, as a share, for each meter a second each second that friction slows it, as that tips it forward. */
    internal val leans = 4 * heavyAt / (GRAVITY * bed.radius)

    /** How the [hollow] pulls a disk sliding [at] a place toward the middle, in meters a second each second, down a bow as deep across the bed. */
    internal fun downhill(at: Vector) = Vector(-2 * GRAVITY * hollow * at.x / (bed.half * bed.half), 0.0)
}

/**
 * A disk of a [side], with its middle [at] so far to the right of the middle of the bed and along it, in meters, and its [speed] in meters a second. It [spins] counterclockwise
 * as seen from above, in radians a second, and has [turned] so far. One that went over an edge is so far [down] from the bed, [falling] so fast.
 */
@Serializable
data class Slider(
    val side: Int,
    val at: Vector,
    val speed: Vector = Vector.NONE,
    val spins: Double = 0.0,
    val turned: Double = 0.0,
    val down: Double = 0.0,
    val falling: Double = 0.0,
) {
    val isMoving: Boolean get() = speed != Vector.NONE || spins != 0.0 || falling != 0.0

    /**
     * This once it has slid for a moment, losing so much speed a second where it does not spin, and [pulled] so much a second as it slides. Friction over its face
     * slows one that spins less, and as that [leans] it forward, turns it aside, a counterclockwise one to the right, the more as it slows. What slides and spins
     * comes to rest in both at once, as friction has it for a disk.
     */
    internal fun slid(slowing: Double, radius: Double, leans: Double, pulled: Vector): Slider {
        val (fast, rim) = speed.length to abs(spins) * radius
        val face = Face.of(if (rim > 0) rim / (rim + fast) else 0.0)
        val spinning = spins - spins.sign * minOf(2 * slowing * face.turning / radius * STEP, abs(spins))
        if (fast == 0.0) return copy(spins = spinning, turned = turned + spins * STEP)

        val slows = slowing * face.along
        val swerved = speed + (speed.turned(-1) * (spins.sign * slowing * slows * leans * face.aside / fast) + pulled) * STEP
        val left = maxOf(swerved.length - slows * STEP, 0.0)

        return copy(at = at + speed * STEP, speed = if (left > 0) swerved.to(left) else Vector.NONE, spins = spinning, turned = turned + spins * STEP)
    }

    /** This once it has fallen beside its [bed] for a moment, or lies there: as clear of the bed as it is down past it, and within the walls of the gutter. */
    internal fun fallen(bed: Lane.Bed): Slider {
        val fast = if (down < bed.deep) falling + GRAVITY * STEP else 0.0
        val lower = minOf(down + fast * STEP, bed.deep)
        val edge = bed.nearest(at)
        val off = (at - edge).to(1.0)
        val clear = maxOf((at - edge).length, bed.radius * lower / bed.deep)
        val back = maxOf(-(speed dot off), 0.0)
        val (x, across) = off(edge.x + off.x * clear, speed.x + off.x * back, -bed.half - bed.gutter + bed.radius, bed.half + bed.gutter - bed.radius)
        val (y, along) = off(edge.y + off.y * clear, speed.y + off.y * back, -bed.beyond - bed.gutter + bed.radius, bed.long + bed.beyond + bed.gutter - bed.radius)

        return copy(at = Vector(x, y), speed = Vector(across, along), down = lower, falling = if (lower < bed.deep) fast else 0.0)
    }

    /** Back off either of two walls, with some of its speed, where it is over one. */
    private fun off(at: Double, speed: Double, least: Double, most: Double) = when {
        at < least -> least to maxOf(speed, -speed * WALL)
        at > most -> most to minOf(speed, -speed * WALL)
        else -> at to speed
    }

    /** How it lies, tipped toward where it falls on its way down. */
    internal fun turn(bed: Lane.Bed): Quaternion {
        val upright = Quaternion.about(Vector3(0.0, 0.0, 1.0), turned)
        if (falling == 0.0) return upright
        val out = (at - bed.nearest(at)).to(1.0)

        return Quaternion.about(Vector3(-out.y, out.x, 0.0), TIPS * sin(PI * down / bed.deep)) * upright
    }
}

/**
 * What friction does to a disk sliding on the whole of its face, for how fast its rim turns against how fast it slides: how much of its slowing goes [along] the way it
 * goes, how much it turns it [aside] for each share more that its leading edge bears, and how much it slows its spin for each of its radius, its [turning]. Each is
 * an elliptic integral, which a table worked out once over the face gives more cheaply at every step.
 */
private class Face(val along: Double, val aside: Double, val turning: Double) {
    companion object {
        private const val RINGS = 24
        private const val SPOKES = 48
        private const val KNOTS = 32

        private val spokes = List(SPOKES) { (it + 0.5) / SPOKES * 2 * PI }.map { cos(it) to sin(it) }
        private val knots = List(KNOTS + 1) { worked(it.toDouble() / KNOTS) }

        /** For a rim that turns so great a [share] of how fast it turns and the disk slides together, between the two nearest worked out. */
        fun of(share: Double): Face {
            val knot = minOf((share * KNOTS).toInt(), KNOTS - 1)
            val (a, b) = knots[knot] to knots[knot + 1]
            val by = share * KNOTS - knot

            return Face(a.along + (b.along - a.along) * by, a.aside + (b.aside - a.aside) * by, a.turning + (b.turning - a.turning) * by)
        }

        /** Where its rim turns so great a [share] of that and how fast it slides together, from how fast each bit of its face slides, and which way. */
        private fun worked(share: Double): Face {
            var (along, aside, turning, whole) = listOf(0.0, 0.0, 0.0, 0.0)
            for (ring in 0 until RINGS) {
                val out = (ring + 0.5) / RINGS
                for ((cos, sin) in spokes) {
                    // So far ahead of its middle and to its left, and which way it slides over the bed
                    val (ahead, left) = out * cos to out * sin
                    val goes = Vector(1 - share - share * left, share * ahead).to(1.0)

                    along += out * goes.x
                    aside += out * ahead * goes.y
                    turning += out * (ahead * goes.y - left * goes.x)
                    whole += out
                }
            }

            return Face(along / whole, aside / whole, turning / whole)
        }
    }
}

private fun Lane.Bed.nearest(at: Vector) = Vector(at.x.coerceIn(-half, half), at.y.coerceIn(-beyond, long + beyond))

/** What a tick comes to: the disks, how often two were heard to hit each other, and how often one landed in the gutter. */
internal class Slide(val disks: List<Slider>, val strikes: Int, val falls: Int)

/** These disks once they have slid for a tick. */
internal fun Glide.slid(disks: List<Slider>): Slide {
    val now = disks.toMutableList()
    var strikes = 0
    var falls = 0

    repeat(STEPS) {
        for (n in now.indices) {
            for (m in 0 until n) {
                if (!now[n].isMoving && !now[m].isMoving || now[n].down > 0 != now[m].down > 0) continue
                if (met(now, m, n) >= LOUD) strikes++
            }
        }
        for (i in now.indices) {
            if (!now[i].isMoving) continue

            val disk = now[i]
            val slid = when {
                disk.down == 0.0 -> disk.slid(slowing, bed.radius, leans, downhill(disk.at))
                disk.down < bed.deep -> disk.slid(slowing, bed.radius, 0.0, Vector.NONE)
                else -> disk.slid(LINING, bed.radius, 0.0, Vector.NONE)
            }
            now[i] = if (slid.down > 0 || slid.at != bed.nearest(slid.at)) slid.fallen(bed) else slid
            if (slid.down < bed.deep && now[i].down == bed.deep) falls++
        }
    }

    return Slide(now, strikes, falls)
}

/**
 * Has the disks at [one] and [other], alike in weight, part if they touch, each passing the other its share of how fast they came together, and turned by how
 * their rims rub. It answers how fast that was, which is not at all where they do not touch.
 */
private fun Glide.met(disks: MutableList<Slider>, one: Int, other: Int): Double {
    val (a, b) = disks[one] to disks[other]
    val between = b.at - a.at
    val deep = 2 * bed.radius - between.length
    if (deep <= 0) return 0.0

    val way = between.to(1.0)
    val along = way.turned(1)
    val coming = maxOf((a.speed - b.speed) dot way, 0.0)
    val push = (1 + springs) / 2 * coming
    // A sixth of how fast the rims slide over each other stops that, since it both slows and turns either disk
    val sliding = ((a.speed - b.speed) dot along) + (a.spins + b.spins) * bed.radius
    val rub = (sliding / 6).coerceIn(-grips * push, grips * push)
    val passed = way * push + along * rub
    val turning = 2 * rub / bed.radius

    disks[one] = a.copy(at = a.at - way * (deep / 2), speed = a.speed - passed, spins = a.spins - turning)
    disks[other] = b.copy(at = b.at + way * (deep / 2), speed = b.speed + passed, spins = b.spins - turning)
    return coming
}
