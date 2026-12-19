package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.Hoops.Companion.BALL
import com.sqftware.gamenight.table.Hoops.Companion.BLADE
import com.sqftware.gamenight.table.Hoops.Companion.BLADE_REST
import com.sqftware.gamenight.table.Hoops.Companion.BLADE_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_FROM
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_LOW
import com.sqftware.gamenight.table.Hoops.Companion.COURT_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.CUP_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.CUP_OUT
import com.sqftware.gamenight.table.Hoops.Companion.END_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.HALF_LONG
import com.sqftware.gamenight.table.Hoops.Companion.HALF_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.HINGE
import com.sqftware.gamenight.table.Hoops.Companion.NET_DOWN
import com.sqftware.gamenight.table.Hoops.Companion.NET_FOOT
import com.sqftware.gamenight.table.Hoops.Companion.PEDESTAL_END
import com.sqftware.gamenight.table.Hoops.Companion.PEDESTAL_HALF
import com.sqftware.gamenight.table.Hoops.Companion.PEDESTAL_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.PIVOT_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.RIM
import com.sqftware.gamenight.table.Hoops.Companion.RIM_TUBE
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Y
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Z
import com.sqftware.gamenight.table.Hoops.Companion.SWIVEL
import com.sqftware.gamenight.table.Hoops.Companion.TRAY_END
import com.sqftware.gamenight.table.Hoops.Companion.TRAY_LOW
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import com.sqftware.gamenight.table.Hoops.Companion.WALL_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.ahead
import com.sqftware.gamenight.table.Hoops.Companion.floor
import com.sqftware.gamenight.table.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/** How long a tick is, and in how many steps it is worked out: enough that no ball moves more than a few millimeters a step. */
internal val TICK = 66.milliseconds
private const val STEPS = 66
private val STEP = TICK.toDouble(DurationUnit.SECONDS) / STEPS

/** In millimeters a second each second. */
private const val GRAVITY = 9_810.0

/** How steeply up from level a lever flings a ball, in degrees, as measured on film: a lob that comes down steeply into the rim. */
private const val ELEVATION = 55.0

/**
 * How fast a full pull flings a ball, in millimeters a second: so hard that it may fly over the cage and off the toy. The pull that scores
 * most is three quarters of it, about the 1.95 m/s measured on film; how a pull's speed grows with how far it goes is a guess.
 */
private const val SPRING = 2_550.0

// The rest are guesses, tuned so that shots share out as on film: about 60% baskets at the best pull, and misses that drop dead in front of the cage
/** How much of its speed squared a light hollow ball loses to the air each second, a millimeter at a time. */
private const val DRAG = 0.000_08

/** How far a shot may stray from what its player chose, in speed and in degrees: what keeps the best pull from scoring every time. */
private const val UNSTEADY = 0.035
private const val ASTRAY = 2.5

/** Of gravity along a surface, how much a hollow ball rolls with, the rest going into its spin, and how much speed rolling loses each second. */
private const val ROLLS = 0.6
private const val ROLLING = 40.0

/** How fast a ball must come at something to be heard, and to bounce off it rather than settle on it. */
private const val LOUD = 150.0
private const val SETTLE = 60.0

/** How slow a ball is still. */
private const val STILL = 20.0

/**
 * In ticks: how long a ball lies still, or is loose at all, before it is fetched to its tray, how long it lies out on the table, and how long a
 * basket takes from the rim down the chute, as on film it is out on the other court about 0.4 s after it drops through the rim.
 */
private const val STILL_TICKS = 8
private const val LOOSE_TICKS = 150
private const val OUT_TICKS = 23
internal const val CHUTE_TICKS = 6

/**
 * Where a basket rolls out, at the foot of the other hoop's elbow, so far from the middle, and how fast it rolls out toward the tray: fast enough
 * to be in it about 0.13 s later, as on film.
 */
private const val CHUTE_OUT = 100.0
private const val CHUTE_SPEED = 800.0

/** How far a basket sinks down the funnel each tick, from where its top is at the rim: within two ticks it is gone into the elbow. */
private const val SINK = 40.0

/**
 * What a surface is made of: what is left of how fast a ball comes at it once it bounces off, and how much it grips a ball sliding along it. All
 * but the clear backboard, held stiff in its frame, are hollow or thin plastic that gives, as on film a ball drops dead off the rim or the cage.
 */
private enum class Stuff(val give: Double, val grip: Double) {
    FLOOR(0.2, 0.3),
    PLASTIC(0.3, 0.2),
    BACKBOARD(0.5, 0.2),
    RIM(0.3, 0.3),
    LATTICE(0.2, 0.4),
    NET(0.1, 0.5),
}

/** The same, at the other end of the toy. */
private val Vector3.mirrored: Vector3 get() = Vector3(x, -y, z)

/** Where a ball is: in an end's cup, loose in the toy, in a slot of an end's tray, down the chute toward an end, or out on the table, for so many more ticks. */
sealed interface Lying {
    data class Cup(val end: Int) : Lying

    data object Loose : Lying

    data class Tray(val end: Int, val slot: Int) : Lying

    data class Chute(val toward: Int, val left: Int = CHUTE_TICKS) : Lying

    data class Out(val left: Int = OUT_TICKS) : Lying
}

/**
 * A ball where its middle is [at], in millimeters as [com.sqftware.gamenight.table.Hoops] has it, how fast it goes, and how it is [lying]: one
 * the end [shooter] shot is [isAloft] until it first lands on a court or a tray, and a basket [isRollingOut] from its chute until it lies in a
 * tray. A loose one has been [still] so many ticks, and loose [loose] so many.
 */
data class Ball(
    val at: Vector3,
    val lying: Lying,
    val speed: Vector3 = Vector3.NONE,
    val shooter: Int? = null,
    val isAloft: Boolean = false,
    val still: Int = 0,
    val loose: Int = 0,
    val isRollingOut: Boolean = false,
) {
    /** The end it counts for: where it is, but in the air its shooter's, down the chute the end it rolls out at, and out of the toy its shooter's. */
    val side: Int get() = when (lying) {
        is Lying.Cup -> lying.end
        is Lying.Tray -> lying.end
        is Lying.Chute -> lying.toward
        is Lying.Out -> shooter ?: endAt(at.y)
        Lying.Loose -> shooter?.takeIf { isAloft } ?: endAt(at.y)
    }

    /** Whether it moves by itself, or will: loose, in a chute or out on the table. */
    val isMoving: Boolean get() = lying !is Lying.Cup && lying !is Lying.Tray
}

private fun endAt(y: Double) = if (y < 0) 0 else 1

/** Where the middle of a ball in [end]'s cup is, with its lever swiveled [turn] radians clockwise as its player sees it. */
internal fun cup(end: Int, turn: Double = 0.0): Vector3 {
    val ahead = ahead(end)

    return Vector3(-ahead * CUP_OUT * sin(turn), -ahead * (HINGE + CUP_OUT * cos(turn)), CUP_HIGH)
}

/** Where the middle of a ball in [slot] of [end]'s tray is: four pack it two by two against its end wall, the first two against the wall. */
internal fun slot(end: Int, slot: Int): Vector3 {
    val along = HALF_LONG - WALL - BALL - slot / 2 * 2.0 * BALL

    return Vector3((slot % 2 * 2 - 1.0) * BALL, -ahead(end) * along, floor(along) + BALL)
}

private const val SLOTS = 4

/** How fast a pull of [far] thousandths of all the way flings a ball, as the lever's spring has it. */
internal fun flung(far: Int): Double = SPRING * far / 1000

/**
 * A ball in [end]'s cup, flung by a pull [far] thousandths of all the way back with its lever swiveled [turn] tenths of a degree clockwise as
 * its player sees it, as far as it goes, each a little astray as [unsteady] and [astray] say, from -1 to 1.
 */
internal fun shot(end: Int, turn: Int, far: Int, unsteady: Double, astray: Double): Ball {
    val swivel = (turn / 10.0).coerceIn(-SWIVEL.toDouble(), SWIVEL.toDouble()) * PI / 180
    val way = swivel + astray * ASTRAY * PI / 180
    val fast = flung(far) * (1 + unsteady * UNSTEADY)
    val up = ELEVATION * PI / 180
    val ahead = ahead(end)

    return Ball(cup(end, swivel), Lying.Loose, Vector3(ahead * sin(way), ahead * cos(way), 0.0) * (fast * cos(up)) + Vector3(0.0, 0.0, fast * sin(up)), shooter = end, isAloft = true)
}

/** In the cup of [end]'s lever. */
internal fun Ball.loaded(end: Int) = Ball(cup(end), Lying.Cup(end), shooter = shooter)

/** In [end]'s tray, in the lowest slot free of those [taken], and of two alike the one nearest it. */
internal fun Ball.fetched(end: Int, taken: Collection<Int>): Ball {
    val nearest = (0 until SLOTS).filter { it !in taken }.minWith(compareBy({ it / 2 }, { abs(slot(end, it).x - at.x) }))

    return Ball(slot(end, nearest), Lying.Tray(end, nearest), shooter = shooter)
}

/** What a tick comes to: the balls, and what was heard of them, as [com.sqftware.gamenight.table.Hoops] counts it. */
internal class Tick(val balls: List<Ball>, val rimHits: Int, val cageHits: Int, val bounces: Int, val trayHits: Int)

/** What a ball that moves is while a tick is worked out, with what it last stood on, if it is on anything, to roll down. */
private class Moving(ball: Ball) {
    var x = ball.at.x
    var y = ball.at.y
    var z = ball.at.z
    var dx = ball.speed.x
    var dy = ball.speed.y
    var dz = ball.speed.z
    var lastZ = z
    var standsX = 0.0
    var standsY = 0.0
    var standsZ = 0.0
    var hasLanded = false
    var rimHits = 0
    var cageHits = 0
    var bounces = 0
    private val isAloft = ball.isAloft

    /** Whether it has come up against the end wall of a tray, or a ball lying in one, as a ball rolling into its tray stops there. */
    var isHome = false

    val speed: Double get() = sqrt(dx * dx + dy * dy + dz * dz)

    /** Pushed out of what it overlaps by [deep] along [nx], [ny] and [nz], which point from that toward its middle, and bouncing off it. */
    fun meet(nx: Double, ny: Double, nz: Double, deep: Double, stuff: Stuff) {
        x += nx * deep
        y += ny * deep
        z += nz * deep
        if (nz > 0.5) {
            standsX = nx
            standsY = ny
            standsZ = nz
        }
        val isLanding = stuff == Stuff.FLOOR && isAloft && !hasLanded
        if (stuff == Stuff.FLOOR) hasLanded = true

        val coming = dx * nx + dy * ny + dz * nz
        if (coming >= 0) return
        // As on film, a shot is heard as it lands, but not after, nor anything else of the base, nor balls on each other
        if (-coming >= LOUD) {
            when {
                isLanding -> bounces++
                stuff == Stuff.RIM -> rimHits++
                stuff == Stuff.LATTICE || stuff == Stuff.BACKBOARD -> cageHits++
                else -> Unit
            }
        }

        val isBounce = -coming >= SETTLE
        val back = -(1 + if (isBounce) stuff.give else 0.0) * coming
        val sx = dx - nx * coming
        val sy = dy - ny * coming
        val sz = dz - nz * coming
        val sliding = sqrt(sx * sx + sy * sy + sz * sz)
        // A ball rolling along is not gripped, and one bouncing at most until it rolls
        val held = if (isBounce && sliding > 0) minOf(sliding * (1 - ROLLS), stuff.grip * back) / sliding else 0.0
        dx += nx * back - sx * held
        dy += ny * back - sy * held
        dz += nz * back - sz * held
    }

    /** Meets what has its nearest point to the middle at [px], [py] and [pz], if that is nearer than [reach], and says whether it did. */
    fun near(px: Double, py: Double, pz: Double, reach: Double, stuff: Stuff): Boolean {
        val ox = x - px
        val oy = y - py
        val oz = z - pz
        val apart = ox * ox + oy * oy + oz * oz
        if (apart >= reach * reach || apart == 0.0) return false

        val far = sqrt(apart)
        meet(ox / far, oy / far, oz / far, reach - far, stuff)
        return true
    }

    /** A step of falling, rolling down what it stands on, and slowing in the air. */
    fun fall(time: Double) {
        val fast = speed
        var ax = 0.0
        var ay = 0.0
        var az = -GRAVITY
        if (standsZ > 0) {
            // Of gravity, the part into what it stands on holds it there, and only some of the part along that rolls it
            val into = -GRAVITY * standsZ
            ax = standsX * into - standsX * into * ROLLS
            ay = standsY * into - standsY * into * ROLLS
            az = standsZ * into + (-GRAVITY - standsZ * into) * ROLLS
            if (fast > 0) {
                val slowing = minOf(ROLLING, fast / time) / fast
                ax -= dx * slowing
                ay -= dy * slowing
                az -= dz * slowing
            }
        }
        val drag = DRAG * fast
        dx += (ax - dx * drag) * time
        dy += (ay - dy * drag) * time
        dz += (az - dz * drag) * time
        lastZ = z
        x += dx * time
        y += dy * time
        z += dz * time
        standsX = 0.0
        standsY = 0.0
        standsZ = 0.0
    }
}

/** Something a ball can hit, made of [stuff]. */
private sealed class Shape(val stuff: Stuff) {
    abstract fun push(ball: Moving)

    /** The same, at the other end of the toy. */
    abstract fun mirrored(): Shape
}

/** A box from its corner [low] to its corner [high]. */
private class Box(private val low: Vector3, private val high: Vector3, stuff: Stuff = Stuff.PLASTIC) : Shape(stuff) {
    override fun push(ball: Moving) {
        val px = ball.x.coerceIn(low.x, high.x)
        val py = ball.y.coerceIn(low.y, high.y)
        val pz = ball.z.coerceIn(low.z, high.z)
        if (px != ball.x || py != ball.y || pz != ball.z) {
            ball.near(px, py, pz, BALL.toDouble(), stuff)
            return
        }

        // Its middle is inside, so out the nearest face
        val aside = minOf(ball.x - low.x, high.x - ball.x)
        val along = minOf(ball.y - low.y, high.y - ball.y)
        val up = minOf(ball.z - low.z, high.z - ball.z)
        when (minOf(aside, along, up)) {
            aside -> ball.meet(if (ball.x - low.x < high.x - ball.x) -1.0 else 1.0, 0.0, 0.0, aside + BALL, stuff)
            along -> ball.meet(0.0, if (ball.y - low.y < high.y - ball.y) -1.0 else 1.0, 0.0, along + BALL, stuff)
            else -> ball.meet(0.0, 0.0, if (ball.z - low.z < high.z - ball.z) -1.0 else 1.0, up + BALL, stuff)
        }
    }

    override fun mirrored() = Box(Vector3(low.x, -high.y, low.z), Vector3(high.x, -low.y, high.z), stuff)
}

/** A thin flat rectangle, from its corner [from] along [one] and [other], which are square to each other. */
private class Plate(private val from: Vector3, private val one: Vector3, private val other: Vector3, stuff: Stuff) : Shape(stuff) {
    private val oneLong = one dot one
    private val otherLong = other dot other

    override fun push(ball: Moving) {
        val ox = ball.x - from.x
        val oy = ball.y - from.y
        val oz = ball.z - from.z
        val a = ((ox * one.x + oy * one.y + oz * one.z) / oneLong).coerceIn(0.0, 1.0)
        val b = ((ox * other.x + oy * other.y + oz * other.z) / otherLong).coerceIn(0.0, 1.0)

        ball.near(from.x + one.x * a + other.x * b, from.y + one.y * a + other.y * b, from.z + one.z * a + other.z * b, BALL.toDouble(), stuff)
    }

    override fun mirrored() = Plate(from.mirrored, one.mirrored, other.mirrored, stuff)
}

/** A bar so thick from its middle, from [from] to [to]. */
private class Rod(private val from: Vector3, private val to: Vector3, private val thick: Double, stuff: Stuff = Stuff.PLASTIC) : Shape(stuff) {
    private val along = to - from
    private val long = along dot along

    override fun push(ball: Moving) {
        val a = (((ball.x - from.x) * along.x + (ball.y - from.y) * along.y + (ball.z - from.z) * along.z) / long).coerceIn(0.0, 1.0)

        ball.near(from.x + along.x * a, from.y + along.y * a, from.z + along.z * a, BALL + thick, stuff)
    }

    override fun mirrored() = Rod(from.mirrored, to.mirrored, thick, stuff)
}

/** A rim: a level ring around [middle], [RIM] from it and [RIM_TUBE] thick. */
private class Ring(private val middle: Vector3) : Shape(Stuff.RIM) {
    override fun push(ball: Moving) {
        val ox = ball.x - middle.x
        val oy = ball.y - middle.y
        val out = hypot(ox, oy)
        if (out == 0.0) return

        ball.near(middle.x + ox / out * RIM, middle.y + oy / out * RIM, middle.z, (BALL + RIM_TUBE).toDouble(), stuff)
    }

    override fun mirrored() = Ring(middle.mirrored)
}

/** A net that hangs from a rim around [middle], narrowing from [top] across at the rim to [bottom] across so far [down], met only from outside. */
private class Net(private val middle: Vector3, private val top: Double, private val bottom: Double, private val down: Double) : Shape(Stuff.NET) {
    override fun push(ball: Moving) {
        val ox = ball.x - middle.x
        val oy = ball.y - middle.y
        val out = hypot(ox, oy)
        val drop = ((middle.z - ball.z) / down).coerceIn(0.0, 1.0)
        if (out == 0.0 || out < top + (bottom - top) * drop) return

        // Along its side, from the rim down, as in a cut through its middle
        val narrows = bottom - top
        val a = (((out - top) * narrows + (middle.z - ball.z) * down) / (narrows * narrows + down * down)).coerceIn(0.0, 1.0)
        val across = top + narrows * a

        ball.near(middle.x + ox / out * across, middle.y + oy / out * across, middle.z - down * a, BALL.toDouble(), stuff)
    }

    override fun mirrored() = Net(middle.mirrored, top, bottom, down)
}

private fun at(x: Number, y: Number, z: Number) = Vector3(x.toDouble(), y.toDouble(), z.toDouble())

// As tools/hothoops.html builds it; the parts it draws for looks alone are left out
/** What only the first end has, which the second has turned about the middle. */
private val end: List<Shape> = run {
    val inner = HALF_WIDE - WALL
    val slope = PI / 180 * BLADE_REST
    val roofFrom = at(-HALF_WIDE, -CAGE_FROM, CAGE_LOW)

    listOf(
        Box(at(-HALF_WIDE, -HALF_LONG, 0), at(HALF_WIDE, -HALF_LONG + WALL, END_HIGH)),
        Plate(at(-inner, -(HALF_LONG - WALL), TRAY_LOW), at(2 * inner, 0, 0), at(0, HALF_LONG - WALL, COURT_HIGH - TRAY_LOW), Stuff.FLOOR),
        Box(at(-PEDESTAL_HALF, -(PEDESTAL_END + PEDESTAL_HALF), 0), at(PEDESTAL_HALF, -HALF_LONG, PEDESTAL_HIGH)),
        Box(at(-27, -HINGE - 45, PEDESTAL_HIGH), at(27, -HINGE + 9, PEDESTAL_HIGH + 8)),
        Box(at(-11, -HINGE - 15, PEDESTAL_HIGH + 4), at(11, -HINGE + 3, PIVOT_HIGH + 2)),
        Plate(at(-BLADE_WIDE / 2, -HINGE, PIVOT_HIGH), at(BLADE_WIDE, 0, 0), Vector3(0.0, -BLADE * cos(slope), BLADE * sin(slope)), Stuff.PLASTIC),
        Plate(at(HALF_WIDE, -CAGE_FROM, WALL_HIGH), at(0, CAGE_FROM - 8, 0), at(0, 0, CAGE_LOW - WALL_HIGH), Stuff.LATTICE),
        Plate(at(-HALF_WIDE, -CAGE_FROM, WALL_HIGH), at(0, CAGE_FROM - 8, 0), at(0, 0, CAGE_LOW - WALL_HIGH), Stuff.LATTICE),
        Plate(roofFrom, at(2 * HALF_WIDE, 0, 0), at(0, CAGE_FROM - 8, (CAGE_HIGH - CAGE_LOW) * (CAGE_FROM - 8.0) / CAGE_FROM), Stuff.LATTICE),
        // The frame of its open end, flat bands as wide as these are thick: the top bar and two posts
        Rod(roofFrom, at(HALF_WIDE, -CAGE_FROM, CAGE_LOW), 6.5, Stuff.LATTICE),
        Rod(at(-HALF_WIDE, -CAGE_FROM, WALL_HIGH), roofFrom, 6.5, Stuff.LATTICE),
        Rod(at(HALF_WIDE, -CAGE_FROM, WALL_HIGH), at(HALF_WIDE, -CAGE_FROM, CAGE_LOW), 6.5, Stuff.LATTICE),
        // The clear backboard on its navy frame, and the net's funnel on its bracket, with the elbow under it bulging toward the shooter; the
        // funnel's foot and depth and the elbow's bulge are guessed by eye from photos
        Box(at(-65.5, -11.5, RIM_Z - 18), at(65.5, -8, RIM_Z + 85.5), Stuff.BACKBOARD),
        Box(at(-5, -RIM_Y + RIM, RIM_Z - 3), at(5, -11.5, RIM_Z + 3)),
        Ring(at(0, -RIM_Y, RIM_Z)),
        Net(at(0, -RIM_Y, RIM_Z), RIM.toDouble(), NET_FOOT.toDouble(), NET_DOWN.toDouble()),
        Rod(at(0, -RIM_Y - 8, 98), at(0, -RIM_Y - 8, 82), 32.0),
    )
}

private val handle = listOf(at(0, -62, CAGE_HIGH - 6), at(0, -58, CAGE_HIGH + 26), at(0, -40, CAGE_HIGH + 38), at(0, 40, CAGE_HIGH + 38), at(0, 58, CAGE_HIGH + 26), at(0, 62, CAGE_HIGH - 6))

private val toy: Array<Shape> = (end + end.map { it.mirrored() } + listOf(
    Box(at(-HALF_WIDE, -HALF_LONG, 0), at(HALF_WIDE, HALF_LONG, TRAY_LOW - 2)),
    Box(at(HALF_WIDE - WALL, -HALF_LONG, 0), at(HALF_WIDE, HALF_LONG, WALL_HIGH)),
    Box(at(-HALF_WIDE, -HALF_LONG, 0), at(-HALF_WIDE + WALL, HALF_LONG, WALL_HIGH)),
    // The navy middle, with both backboards' frames
    Box(at(-HALF_WIDE, -8, TRAY_LOW), at(HALF_WIDE, 8, CAGE_HIGH + 4)),
) + handle.zipWithNext { from, to -> Rod(from, to, 7.0) }).toTypedArray()

/** These balls once they have moved for a tick, with how often they were heard. */
internal fun List<Ball>.ticked(): Tick {
    val moving = map { if (it.lying == Lying.Loose) Moving(it) else null }
    val through = arrayOfNulls<Int>(size)
    // A basket knocks into its funnel as it drops through, as loud as a ball on the rim
    var funnelKnocks = 0

    // By index, so that nothing is made anew each step
    repeat(STEPS) {
        for (at in indices) {
            val ball = moving[at]
            if (ball == null || through[at] != null) continue

            ball.fall(STEP)
            for (shape in toy.indices) toy[shape].push(ball)
            // Against an end wall or its top, which has pushed it back to just touching
            if (abs(ball.y) > HALF_LONG - WALL - BALL - 0.5 && ball.z < END_HIGH + BALL) ball.isHome = true
            for (other in indices) {
                val them = moving[other]
                val there = this[other]
                when {
                    other == at || through[other] != null -> Unit
                    them != null -> ball.knock(them)
                    !there.isMoving -> if (ball.near(there.at.x, there.at.y, there.at.z, 2.0 * BALL, Stuff.PLASTIC) && there.lying is Lying.Tray) ball.isHome = true
                }
            }
            val hoop = hoopOf(ball)
            if (hoop != null) {
                through[at] = 1 - hoop
                funnelKnocks++
            }
        }
    }

    val balls = mapIndexed { at, ball -> ball.after(moving[at], through[at]) }.toMutableList()
    var trayHits = 0
    for ((at, ball) in balls.withIndex()) {
        // Into a free slot of the tray it settles in or is fetched to, one at a time, so that no two take the same
        val isHome = moving[at]?.isHome == true
        val end = ball.trayTo(isHome) ?: continue
        if (isHome && ball.isRollingOut) trayHits++
        balls[at] = ball.fetched(end, balls.mapNotNull { (it.lying as? Lying.Tray)?.takeIf { tray -> tray.end == end }?.slot })
    }

    return Tick(balls, funnelKnocks + moving.sumOf { it?.rimHits ?: 0 }, moving.sumOf { it?.cageHits ?: 0 }, moving.sumOf { it?.bounces ?: 0 }, trayHits)
}

/** The end whose hoop it has just dropped through, if it has: its middle has gone down through the rim, inside the rim's tube. */
private fun hoopOf(ball: Moving): Int? {
    if (ball.lastZ < RIM_Z || ball.z >= RIM_Z) return null

    return when {
        hypot(ball.x, ball.y + RIM_Y) < RIM - RIM_TUBE -> 0
        hypot(ball.x, ball.y - RIM_Y) < RIM - RIM_TUBE -> 1
        else -> null
    }
}

/** Pushes this and [other] apart where they overlap, as two balls bounce off each other. */
private fun Moving.knock(other: Moving) {
    val ox = x - other.x
    val oy = y - other.y
    val oz = z - other.z
    val apart = sqrt(ox * ox + oy * oy + oz * oz)
    if (apart >= 2 * BALL || apart == 0.0) return

    val nx = ox / apart
    val ny = oy / apart
    val nz = oz / apart
    val deep = (2 * BALL - apart) / 2
    x += nx * deep
    y += ny * deep
    z += nz * deep
    other.x -= nx * deep
    other.y -= ny * deep
    other.z -= nz * deep

    val coming = (dx - other.dx) * nx + (dy - other.dy) * ny + (dz - other.dz) * nz
    if (coming >= 0) return
    val each = -(1 + Stuff.PLASTIC.give) * coming / 2
    dx += nx * each
    dy += ny * each
    dz += nz * each
    other.dx -= nx * each
    other.dy -= ny * each
    other.dz -= nz * each
}

/** What it is once a tick has gone by: [moved] as worked out if it was loose, or through a hoop and down the chute toward [chute]. */
private fun Ball.after(moved: Moving?, chute: Int?): Ball {
    val lying = lying

    return when {
        chute != null -> Ball(at(0, ahead(chute) * RIM_Y, RIM_Z - BALL), Lying.Chute(chute), shooter = shooter)
        moved != null -> moved.landed(this)
        lying is Lying.Chute && lying.left > 1 -> copy(at = at - at(0, 0, SINK), lying = lying.copy(left = lying.left - 1))
        // Out of the chute onto the court it leads to, rolling toward that court's tray
        lying is Lying.Chute -> Ball(at(0, -ahead(lying.toward) * CHUTE_OUT, floor(CHUTE_OUT) + BALL), Lying.Loose, at(0, -ahead(lying.toward) * CHUTE_SPEED, 0), shooter = lying.toward, isRollingOut = true)
        lying is Lying.Out -> copy(lying = lying.copy(left = lying.left - 1))
        else -> this
    }
}

/**
 * The ball that this was, once it has moved: on the table out of the toy once it touches that, or else loose. Out, it lies against the side of
 * the base nearest where it fell, where either player's board shows it, as one past the pedestals or beside them would not be.
 */
private fun Moving.landed(was: Ball): Ball {
    if (z <= BALL) {
        val along = (HALF_LONG - WALL).toDouble()
        return Ball(at(if (x < 0) -(HALF_WIDE + BALL) else HALF_WIDE + BALL, y.coerceIn(-along, along), BALL), Lying.Out(), shooter = was.shooter)
    }

    return was.copy(
        at = at(x, y, z),
        speed = at(dx, dy, dz),
        isAloft = was.isAloft && !hasLanded,
        still = if (speed < STILL) was.still + 1 else 0,
        loose = was.loose + 1,
    )
}

/**
 * The tray it is to go into now, if any: one it has come to rest in or rolled in against the end of, or a ball lying there, as it [isHome], the
 * tray of its side once it has been still a while, and its shooter's once it is fetched off the table.
 */
private fun Ball.trayTo(isHome: Boolean): Int? {
    val lying = lying
    val isInTray = abs(at.y) > TRAY_END - BALL / 2 && abs(at.y) < HALF_LONG && abs(at.x) < HALF_WIDE && at.z < floor(at.y) + BALL + 6

    return when {
        lying is Lying.Out -> if (lying.left <= 0) side else null
        lying != Lying.Loose -> null
        isHome || isInTray && still > 0 -> endAt(at.y)
        still >= STILL_TICKS || loose >= LOOSE_TICKS -> side
        else -> null
    }
}
