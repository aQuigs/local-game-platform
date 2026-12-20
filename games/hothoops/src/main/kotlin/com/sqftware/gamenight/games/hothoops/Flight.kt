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
import com.sqftware.gamenight.table.Hoops.Companion.CUP_IN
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
import com.sqftware.gamenight.table.Hoops.Hits
import com.sqftware.gamenight.table.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

/** How long a tick is, and in how many steps it is worked out: enough that no ball moves more than a few millimeters a step. */
internal val TICK = 66.milliseconds
private const val STEPS = 66
internal val TICK_SECONDS = TICK.toDouble(DurationUnit.SECONDS)
private val STEP = TICK_SECONDS / STEPS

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

/**
 * A ball is a thin hollow shell, whose moment of inertia is 2/3 of its mass times its radius squared: so it is turned by what it touches as much
 * as it is slowed, and rolling down a slope, it speeds up at 3/5 of what it would sliding. How much speed rolling loses each second, a guess.
 */
private const val HOLLOW = 2.0 / 3
private const val ROLLING = 40.0

/** How far across a ball touches what it stands on, a guess for a hollow plastic shell: friction over so wide a spot soon stops it spinning in place. */
private const val PATCH = 3.0

/** How far the middle of a ball in a cup is from its lever's pivot, about which the lever turns it as it flings it. */
internal val ARM = hypot((BLADE - CUP_IN).toDouble(), BALL.toDouble())

/** How fast a ball must come at something to be heard, and to bounce off it rather than settle on it. */
private const val LOUD = 150.0
private const val SETTLE = 60.0

/** How slow a ball is still, going or turning, its surface at most so many millimeters a second. */
private const val STILL = 20.0

/**
 * In ticks: how long a ball lies still, on the toy or the table, or is loose at all, before a hand fetches it to its tray, how long one that has
 * rolled into a tray is still before it lies at rest there, and how long a basket takes from the rim down the chute, as on film it is out on the
 * other court about 0.4 s after it drops through the rim.
 */
private const val STILL_TICKS = 8
private const val LOOSE_TICKS = 150
internal const val REST_TICKS = 3
internal const val CHUTE_TICKS = 6

/** How far a ball tried somewhere may sink into what it touches, as rounding has it, and how thick from its middle the frame of a cage's open end is. */
internal const val TOUCH = 0.5
internal const val FRAME = 6.5

/** How far every way from the middle the table reaches, past anywhere a ball could roll. */
private const val TABLE = 10_000

/**
 * Where a basket rolls out, just clear of the foot of the other hoop's elbow, so far from the middle, and how fast it rolls out toward the tray:
 * fast enough to be in it about 0.13 s later, as on film.
 */
internal const val CHUTE_OUT = 108.0
private const val CHUTE_SPEED = 800.0

/** How fast, in millimeters a second, a basket rolls out aside for each millimeter aside of its rim's middle that it dropped through, a guess: the chute keeps some of it. */
private const val CHUTE_ASIDE = 8.0

/** How far a basket sinks down the funnel each tick, from where its top is at the rim: within two ticks it is gone into the elbow. */
private const val SINK = 40.0

/**
 * What a surface is made of: what is left of how fast a ball comes at it once it bounces off, how much it grips a ball sliding along it, what a
 * ball is [heard] to hit in it, and how much speed a ball rolling on it loses each second. All but the clear backboard, held stiff in its frame,
 * are hollow or thin plastic that gives, as on film a ball drops dead off the rim or the cage. The table is felt, which soon stops a light ball
 * rolling, a guess.
 */
private enum class Stuff(val give: Double, val grip: Double, val heard: Hits = Hits(), val slows: Double = ROLLING) {
    FLOOR(0.2, 0.3),
    PLASTIC(0.3, 0.2),
    BACKBOARD(0.5, 0.2, Hits(cage = 1)),
    RIM(0.3, 0.3, Hits(rim = 1)),
    LATTICE(0.2, 0.4, Hits(cage = 1)),
    NET(0.1, 0.5),
    FELT(0.2, 0.5, slows = 4_000.0),
}

/** The same, at the other end of the toy. */
private val Vector3.mirrored: Vector3 get() = Vector3(x, -y, z)

/**
 * Where a ball is: in an end's cup, loose in the toy, in an end's tray, rolling still or at rest, in a hand, down the chute toward an end, having
 * dropped through its rim so far [across] its middle, or out on the table, to be fetched to an [end]'s tray, a shot that [isShot] there or not.
 */
sealed interface Lying {
    data class Cup(val end: Int) : Lying

    data object Loose : Lying

    data class Tray(val end: Int) : Lying

    /**
     * In a hand, which carries it along its [way] from where it lay to where it puts it down in [end]'s tray or, [isToLever], in its lever's cup, in
     * so many [ticks], [gone] so far, letting go of it on the last.
     */
    data class Carried(val end: Int, val isToLever: Boolean, val way: List<Vector3>, val ticks: Int, val gone: Int = 0) : Lying

    data class Chute(val toward: Int, val left: Int = CHUTE_TICKS, val across: Double = 0.0) : Lying

    data class Out(val end: Int, val isShot: Boolean) : Lying
}

/** Which way a ball is turned from how it was molded, as a unit quaternion. */
data class Quaternion(val w: Double, val x: Double, val y: Double, val z: Double) {
    /** Turned further about the way [ax], [ay] and [az] point, by as many radians as they are long. */
    fun turned(ax: Double, ay: Double, az: Double): Quaternion {
        val angle = sqrt(ax * ax + ay * ay + az * az)
        if (angle == 0.0) return this

        val along = sin(angle / 2) / angle
        val bw = cos(angle / 2)
        val bx = ax * along
        val by = ay * along
        val bz = az * along
        val turned = Quaternion(bw * w - bx * x - by * y - bz * z, bw * x + bx * w + by * z - bz * y, bw * y + by * w + bz * x - bx * z, bw * z + bz * w + bx * y - by * x)
        // Made whole again, or rounding would skew it over thousands of steps
        val long = sqrt(turned.w * turned.w + turned.x * turned.x + turned.y * turned.y + turned.z * turned.z)

        return Quaternion(turned.w / long, turned.x / long, turned.y / long, turned.z / long)
    }

    companion object {
        val NONE = Quaternion(1.0, 0.0, 0.0, 0.0)
    }
}

/**
 * A ball where its middle is [at], in millimeters as [com.sqftware.gamenight.table.Hoops] has it, how fast it goes, and [spins], in radians a
 * second about the way that points, which way it is [turned], and how it is [lying]: one the end [shooter] shot is [isAloft] until it first lands
 * on a court or a tray, and a basket [isRollingOut] from its chute until it lies in a tray. A loose one, or one in a tray, has been [still] so
 * many ticks, and loose [loose] so many.
 */
data class Ball(
    val at: Vector3,
    val lying: Lying,
    val speed: Vector3 = Vector3.NONE,
    val spins: Vector3 = Vector3.NONE,
    val turned: Quaternion = Quaternion.NONE,
    val shooter: Int? = null,
    val isAloft: Boolean = false,
    val still: Int = 0,
    val loose: Int = 0,
    val isRollingOut: Boolean = false,
) {
    /** The end it counts for: where it is, but in the air its shooter's, down the chute the end it rolls out at, and off the toy the one it goes back to. */
    val side: Int get() = when (lying) {
        is Lying.Cup -> lying.end
        is Lying.Tray -> lying.end
        is Lying.Carried -> lying.end
        is Lying.Chute -> lying.toward
        is Lying.Out -> lying.end
        Lying.Loose -> shooter?.takeIf { isAloft } ?: endAt(at.y)
    }

    /** At rest in a tray, where a hand may take it from, and where it lies until another ball knocks it. */
    val isAtRest: Boolean get() = lying is Lying.Tray && still >= REST_TICKS

    /** Whether it moves by itself, or will: but in a cup or at rest in a tray. */
    val isMoving: Boolean get() = lying !is Lying.Cup && !isAtRest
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

internal const val SLOTS = 4

/** At rest in [slot] of [end]'s tray. */
internal fun lyingIn(end: Int, slot: Int) = Ball(slot(end, slot), Lying.Tray(end), still = REST_TICKS)

/** How fast a pull of [far] thousandths of all the way flings a ball, as the lever's spring has it. */
internal fun flung(far: Int): Double = SPRING * far / 1000

/**
 * This ball in [end]'s cup, flung by a pull [far] thousandths of all the way back with its lever swiveled [turn] tenths of a degree clockwise
 * as its player sees it, as far as it goes, each a little astray as [unsteady] and [astray] say, from -1 to 1. The lever turns the ball with it
 * as it swings it about its pivot, so it flies off spinning as fast as the lever swung, its top forward.
 */
internal fun Ball.shot(end: Int, turn: Int, far: Int, unsteady: Double, astray: Double): Ball {
    val swivel = (turn / 10.0).coerceIn(-SWIVEL.toDouble(), SWIVEL.toDouble()) * PI / 180
    val way = swivel + astray * ASTRAY * PI / 180
    val fast = flung(far) * (1 + unsteady * UNSTEADY)
    val up = ELEVATION * PI / 180
    val ahead = ahead(end)
    val speed = Vector3(ahead * sin(way), ahead * cos(way), 0.0) * (fast * cos(up)) + Vector3(0.0, 0.0, fast * sin(up))
    // About the pivot, which lies level and square to the lever
    val spins = Vector3(-ahead * cos(swivel), ahead * sin(swivel), 0.0) * (fast / ARM)

    return copy(at = cup(end, swivel), lying = Lying.Loose, speed = speed, spins = spins, shooter = end, isAloft = true, still = 0, loose = 0)
}

/** What a tick comes to: the balls, and what they were heard to hit. */
internal class Tick(val balls: List<Ball>, val hits: Hits)

/** A ball where its middle is, as the toy's shapes push it: one that moves, or one only tried somewhere. */
private interface Body {
    val x: Double
    val y: Double
    val z: Double

    /** Meets what has its nearest point to the middle at [px], [py] and [pz], if that is nearer than [reach], and says whether it did. */
    fun near(px: Double, py: Double, pz: Double, reach: Double, stuff: Stuff): Boolean

    /** Pushed out of what it overlaps by [deep] along [nx], [ny] and [nz], which point from that toward its middle. */
    fun meet(nx: Double, ny: Double, nz: Double, deep: Double, stuff: Stuff)
}

/** A ball only tried at [x], [y] and [z], blocked by anything of the toy nearer than [margin] to it, but by a floor or the table only once in it. */
private class Probe(override val x: Double, override val y: Double, override val z: Double, private val margin: Double) : Body {
    var isBlocked = false

    override fun near(px: Double, py: Double, pz: Double, reach: Double, stuff: Stuff): Boolean {
        val by = if (stuff == Stuff.FLOOR || stuff == Stuff.FELT) -TOUCH else margin
        val ox = x - px
        val oy = y - py
        val oz = z - pz
        if (ox * ox + oy * oy + oz * oz < (reach + by) * (reach + by)) isBlocked = true
        return isBlocked
    }

    override fun meet(nx: Double, ny: Double, nz: Double, deep: Double, stuff: Stuff) {
        isBlocked = true
    }
}

/** Whether a ball [at] there is clear by [margin] of the toy, which it may only touch where it lies on it, and of the balls lying at [others]. */
internal fun isClear(at: Vector3, margin: Double, others: List<Vector3>): Boolean {
    val probe = Probe(at.x, at.y, at.z, margin)
    for (shape in toy) {
        shape.push(probe)
        if (probe.isBlocked) return false
    }

    return others.all { (it - at).length >= 2 * BALL + margin }
}

/**
 * What a ball that moves is while a tick is worked out: where it is, how fast it goes and spins, which way it is turned, what it last stood on, if
 * it is on anything, and which way that faces, and whether it [isOff] the toy, having touched the table.
 */
private class Moving(ball: Ball) : Body {
    override var x = ball.at.x
    override var y = ball.at.y
    override var z = ball.at.z
    var dx = ball.speed.x
    var dy = ball.speed.y
    var dz = ball.speed.z
    var wx = ball.spins.x
    var wy = ball.spins.y
    var wz = ball.spins.z
    var turned = ball.turned
    var lastZ = z
    var standsX = 0.0
    var standsY = 0.0
    var standsZ = 0.0
    private var standsOn: Stuff? = null
    var hasLanded = false
    var isOff = false
    var hits = Hits()
    private val isAloft = ball.isAloft

    /** Whether it has come up against the end wall of a tray, or a ball lying in one, as a ball rolling into its tray stops there. */
    var isHome = false

    val speed: Double get() = sqrt(dx * dx + dy * dy + dz * dz)

    /** How fast its surface goes as it spins. */
    val spinning: Double get() = sqrt(wx * wx + wy * wy + wz * wz) * BALL

    /**
     * Whether it is down in a tray, inside the walls, against its end wall or, as [onBall], a ball lying there in the tray. Not on a court, beside
     * the toy or past its end, nor on a pedestal, where a shot that flies off it may come down.
     */
    fun isAtTray(onBall: Boolean): Boolean =
        abs(x) < HALF_WIDE - WALL && abs(y) < HALF_LONG - WALL && z < END_HIGH + BALL && abs(y) > if (onBall) TRAY_END - BALL / 2.0 else HALF_LONG - WALL - BALL - 0.5

    /** Whether it overlaps a ball [at] there, coming at it faster than a still ball goes. */
    fun comesAt(at: Vector3): Boolean {
        val ox = at.x - x
        val oy = at.y - y
        val oz = at.z - z

        return ox * ox + oy * oy + oz * oz < 4.0 * BALL * BALL && ox * dx + oy * dy + oz * dz > STILL * 2 * BALL
    }

    /** Pushed out of what it overlaps by [deep] along [nx], [ny] and [nz], which point from that toward its middle, and bouncing off it. */
    override fun meet(nx: Double, ny: Double, nz: Double, deep: Double, stuff: Stuff) {
        x += nx * deep
        y += ny * deep
        z += nz * deep
        if (nz > 0.5) {
            standsX = nx
            standsY = ny
            standsZ = nz
            standsOn = stuff
        }
        val isLanding = stuff == Stuff.FLOOR && isAloft && !hasLanded
        if (stuff == Stuff.FLOOR) hasLanded = true
        if (stuff == Stuff.FELT) isOff = true

        val coming = dx * nx + dy * ny + dz * nz
        if (coming >= 0) return
        // As on film, a shot is heard as it lands, but not after, nor anything else of the base, nor balls on each other
        if (-coming >= LOUD) hits += if (isLanding) Hits(court = 1) else stuff.heard

        val back = -(1 + if (-coming >= SETTLE) stuff.give else 0.0) * coming
        dx += nx * back
        dy += ny * back
        dz += nz * back
        grip(nx, ny, nz, stuff.grip * back)
    }

    /**
     * Friction where it touches what lies the other way from [nx], [ny] and [nz], at most [most] of a kick for each unit of its mass, as a
     * surface grips so much of how hard it is pressed: it pushes against how the touching point slides, as the middle goes and the ball spins,
     * and so slows the sliding and turns the ball alike, until the point slides no more and the ball rolls.
     */
    private fun grip(nx: Double, ny: Double, nz: Double, most: Double) {
        val ux = dx + BALL * (ny * wz - nz * wy)
        val uy = dy + BALL * (nz * wx - nx * wz)
        val uz = dz + BALL * (nx * wy - ny * wx)
        val into = ux * nx + uy * ny + uz * nz
        val sx = ux - nx * into
        val sy = uy - ny * into
        val sz = uz - nz * into
        val sliding = sqrt(sx * sx + sy * sy + sz * sz)
        if (sliding == 0.0) return

        // What stops the point sliding: of a shell, a kick of 2/5 of how fast it slides, since that turns it 3/2 as much as it slows it
        val held = minOf(sliding * HOLLOW / (1 + HOLLOW), most) / sliding
        dx -= sx * held
        dy -= sy * held
        dz -= sz * held
        kicked(nx, ny, nz, sx, sy, sz, held)
    }

    /** Turned by a kick of [held] times [sx], [sy] and [sz] for each unit of its mass, against how its point that touches against [nx], [ny] and [nz] slides. */
    fun kicked(nx: Double, ny: Double, nz: Double, sx: Double, sy: Double, sz: Double, held: Double) {
        val by = held / (HOLLOW * BALL)
        wx += (ny * sz - nz * sy) * by
        wy += (nz * sx - nx * sz) * by
        wz += (nx * sy - ny * sx) * by
    }

    override fun near(px: Double, py: Double, pz: Double, reach: Double, stuff: Stuff): Boolean {
        val ox = x - px
        val oy = y - py
        val oz = z - pz
        val apart = ox * ox + oy * oy + oz * oz
        if (apart >= reach * reach) return false

        // Right on it, which way is out is anyone's guess: up
        val far = sqrt(apart)
        if (far == 0.0) meet(0.0, 0.0, 1.0, reach, stuff) else meet(ox / far, oy / far, oz / far, reach - far, stuff)
        return true
    }

    /** A step of falling, slowing in the air and on what it stands on, as it rolls and as it spins there, and turning as it spins. */
    fun fall(time: Double) {
        val fast = speed
        val on = standsOn
        if (on != null) {
            // Rolling, it slows, and turns as much slower, so that it still rolls; spinning in place, friction over the spot it touches stops it
            val slowing = if (fast > 0) 1 - minOf(on.slows * time, fast) / fast else 1.0
            val about = wx * standsX + wy * standsY + wz * standsZ
            val pivot = about - about.sign * minOf(2.0 / 3 * on.grip * GRAVITY * standsZ * PATCH / (HOLLOW * BALL * BALL) * time, abs(about))
            wx = (wx - standsX * about) * slowing + standsX * pivot
            wy = (wy - standsY * about) * slowing + standsY * pivot
            wz = (wz - standsZ * about) * slowing + standsZ * pivot
            dx *= slowing
            dy *= slowing
            dz *= slowing
        }
        val drag = DRAG * fast
        dx -= dx * drag * time
        dy -= dy * drag * time
        dz -= (GRAVITY + dz * drag) * time
        lastZ = z
        x += dx * time
        y += dy * time
        z += dz * time
        turned = turned.turned(wx * time, wy * time, wz * time)
        standsX = 0.0
        standsY = 0.0
        standsZ = 0.0
        standsOn = null
    }
}

/** Something a ball can hit, made of [stuff]. */
private sealed class Shape(val stuff: Stuff) {
    abstract fun push(ball: Body)

    /** The same, at the other end of the toy. */
    abstract fun mirrored(): Shape
}

/** A box from its corner [low] to its corner [high]. */
private class Box(private val low: Vector3, private val high: Vector3, stuff: Stuff = Stuff.PLASTIC) : Shape(stuff) {
    override fun push(ball: Body) {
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

    override fun push(ball: Body) {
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

    override fun push(ball: Body) {
        val a = (((ball.x - from.x) * along.x + (ball.y - from.y) * along.y + (ball.z - from.z) * along.z) / long).coerceIn(0.0, 1.0)

        ball.near(from.x + along.x * a, from.y + along.y * a, from.z + along.z * a, BALL + thick, stuff)
    }

    override fun mirrored() = Rod(from.mirrored, to.mirrored, thick, stuff)
}

/** A rim: a level ring around [middle], [RIM] from it and [RIM_TUBE] thick. */
private class Ring(private val middle: Vector3) : Shape(Stuff.RIM) {
    override fun push(ball: Body) {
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
    override fun push(ball: Body) {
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
        Rod(roofFrom, at(HALF_WIDE, -CAGE_FROM, CAGE_LOW), FRAME, Stuff.LATTICE),
        Rod(at(-HALF_WIDE, -CAGE_FROM, WALL_HIGH), roofFrom, FRAME, Stuff.LATTICE),
        Rod(at(HALF_WIDE, -CAGE_FROM, WALL_HIGH), at(HALF_WIDE, -CAGE_FROM, CAGE_LOW), FRAME, Stuff.LATTICE),
        // The clear backboard on its navy frame, and the net's funnel on its bracket, with the elbow under it bulging toward the shooter; the
        // funnel's foot and depth and the elbow's bulge are guessed by eye from photos
        Box(at(-65.5, -11.5, RIM_Z - 18), at(65.5, -8, RIM_Z + 85.5), Stuff.BACKBOARD),
        Box(at(-5, -RIM_Y + RIM, RIM_Z - 3), at(5, -11.5, RIM_Z + 3)),
        Ring(at(0, -RIM_Y, RIM_Z)),
        Net(at(0, -RIM_Y, RIM_Z), RIM.toDouble(), NET_FOOT.toDouble(), NET_DOWN.toDouble()),
        Rod(at(0, -RIM_Y - 8, 98), at(0, -RIM_Y - 8, 82), 32.0),
    )
}

private const val HANDLE_THICK = 7.0

private val handle = listOf(at(0, -62, CAGE_HIGH - 6), at(0, -58, CAGE_HIGH + 26), at(0, -40, CAGE_HIGH + 38), at(0, 40, CAGE_HIGH + 38), at(0, 58, CAGE_HIGH + 26), at(0, 62, CAGE_HIGH - 6))

private val toy: Array<Shape> = (end + end.map { it.mirrored() } + listOf(
    Box(at(-HALF_WIDE, -HALF_LONG, 0), at(HALF_WIDE, HALF_LONG, TRAY_LOW - 2)),
    Box(at(HALF_WIDE - WALL, -HALF_LONG, 0), at(HALF_WIDE, HALF_LONG, WALL_HIGH)),
    Box(at(-HALF_WIDE, -HALF_LONG, 0), at(-HALF_WIDE + WALL, HALF_LONG, WALL_HIGH)),
    // The navy middle, with both backboards' frames
    Box(at(-HALF_WIDE, -8, TRAY_LOW), at(HALF_WIDE, 8, CAGE_HIGH + 4)),
    Box(at(-TABLE, -TABLE, -TABLE), at(TABLE, TABLE, 0), Stuff.FELT),
) + handle.zipWithNext { from, to -> Rod(from, to, HANDLE_THICK) }).toTypedArray()

/** These balls once they have moved for a tick, with how often they were heard, any at rest in a tray that nothing holds there any more rolling again. */
internal fun List<Ball>.ticked(): Tick {
    val unheld = unheld()

    return mapIndexed { at, ball -> if (at in unheld) ball.copy(still = 0) else ball }.moved()
}

/**
 * Which of these at rest in a tray nothing holds there any more: as a tray slopes down to its end wall, a ball rests only against that, or against
 * one nearer it that is held or moving in the toy, as one a hand carries away is not.
 */
private fun List<Ball>.unheld(): Set<Int> {
    val held = indices.filterTo(mutableSetOf()) { at ->
        val ball = this[at]
        ball.lying == Lying.Loose || ball.lying is Lying.Tray && (!ball.isAtRest || abs(ball.at.y) > HALF_LONG - WALL - BALL - 0.5)
    }
    do {
        val leaning = indices.filter { at ->
            val ball = this[at]
            ball.isAtRest && at !in held && held.any { other -> abs(this[other].at.y) > abs(ball.at.y) && (this[other].at - ball.at).length < 2 * BALL + 0.5 }
        }
        held += leaning
    } while (leaning.isNotEmpty())

    return indices.filterTo(mutableSetOf()) { this[it].isAtRest && it !in held }
}

/**
 * These balls once they have moved for a tick, with how often they were heard. A ball in a hand goes where the hand takes it, and one that moves
 * meets it there as it would a wall, but that the hand stops where it comes down on a ball, and carries on from there.
 */
private fun List<Ball>.moved(): Tick {
    val hands = Array(size) { at -> (this[at].lying as? Lying.Carried)?.let { handed(at, it) } }
    val moving = Array(size) { at -> this[at].takeIf { it.lying == Lying.Loose || it.lying is Lying.Out || it.lying is Lying.Tray && !it.isAtRest }?.let(::Moving) }
    val through = arrayOfNulls<Int>(size)
    val held = arrayOfNulls<Vector3>(size)
    val stopped = BooleanArray(size)

    // By index, so that no list is made anew each step
    repeat(STEPS) { step ->
        for (at in indices) {
            val hand = hands[at] ?: continue
            if (!stopped[at]) held[at] = this[at].at + (hand.at - this[at].at) * ((step + 1.0) / STEPS)
            // One at rest that a ball in a hand comes at rolls out of its way
            for (other in indices) if (moving[other] == null && this[other].isAtRest && (this[other].at - held[at]!!).length < 2 * BALL - TOUCH) moving[other] = Moving(this[other])
        }
        for (at in indices) {
            val ball = moving[at]
            if (ball == null || through[at] != null) continue

            ball.fall(STEP)
            for (shape in toy.indices) toy[shape].push(ball)
            var isOnTrayBall = false
            for (other in indices) {
                val there = this[other]
                val hand = held[other]
                if (other == at || through[other] != null) continue

                // One at rest in a tray rolls again once a ball comes at it, and against one that only leans on it, it holds as a wall does
                if (moving[other] == null && there.isAtRest && ball.comesAt(there.at)) moving[other] = Moving(there)
                val them = moving[other]
                when {
                    hand != null -> if (ball.near(hand.x, hand.y, hand.z, 2.0 * BALL, Stuff.PLASTIC) && ball.z < hand.z - BALL) stopped[other] = true
                    them != null -> if (ball.knock(them) && there.lying is Lying.Tray) isOnTrayBall = true
                    there.isAtRest -> if (ball.near(there.at.x, there.at.y, there.at.z, 2.0 * BALL, Stuff.PLASTIC)) isOnTrayBall = true
                    there.lying is Lying.Cup -> ball.near(there.at.x, there.at.y, there.at.z, 2.0 * BALL, Stuff.PLASTIC)
                }
            }
            if (ball.isAtTray(isOnTrayBall)) ball.isHome = true
            val hoop = hoopOf(ball)
            if (hoop != null) {
                through[at] = 1 - hoop
                // It knocks into its funnel as it drops through, as loud as a ball on the rim
                ball.hits += Stuff.RIM.heard
            }
        }
    }
    for (at in indices) if (stopped[at]) hands[at] = stoppedAt(at, held[at]!!, hands[at]!!.lying as? Lying.Carried ?: this[at].lying as Lying.Carried)

    val balls = mapIndexed { at, ball -> hands[at] ?: ball.after(moving[at], through[at]) }.toMutableList()
    // Kept in the chute behind a ball that lies where it comes out
    for ((at, ball) in balls.withIndex()) {
        val isBlocked = balls.withIndex().any { (other, it) -> other != at && it.lying !is Lying.Chute && (it.at - ball.at).length < 2 * BALL }
        if (this[at].lying is Lying.Chute && ball.lying == Lying.Loose && isBlocked) balls[at] = this[at]
    }
    for ((at, ball) in balls.withIndex()) {
        val isHome = moving[at]?.isHome == true
        val isLong = ball.still >= STILL_TICKS || ball.loose >= LOOSE_TICKS
        if (ball.lying == Lying.Loose && (isHome || ball.isInTray && (ball.still > 0 || isLong))) {
            // Rolled into a tray, where it rolls on
            if (ball.isRollingOut) moving[at]?.let { it.hits += Hits(tray = 1) }
            balls[at] = ball.copy(lying = Lying.Tray(endAt(ball.at.y)), isRollingOut = false)
        } else if ((ball.lying == Lying.Loose || ball.lying is Lying.Out) && isLong) {
            balls[at] = balls.fetched(at, ball.side)
        }
    }

    return Tick(balls, moving.filterNotNull().fold(Hits()) { all, ball -> all + ball.hits })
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

/**
 * Pushes this and [other] apart where they overlap, as two balls bounce off each other, and says whether they touched. Where they touch, each
 * grips the other as a surface does, but the two turn alike, so it takes half the kick to stop them sliding on each other.
 */
private fun Moving.knock(other: Moving): Boolean {
    val ox = x - other.x
    val oy = y - other.y
    val oz = z - other.z
    val apart = sqrt(ox * ox + oy * oy + oz * oz)
    if (apart >= 2 * BALL) return false

    // Right on each other, this one goes up and the other down
    val nx = if (apart == 0.0) 0.0 else ox / apart
    val ny = if (apart == 0.0) 0.0 else oy / apart
    val nz = if (apart == 0.0) 1.0 else oz / apart
    val deep = (2 * BALL - apart) / 2
    x += nx * deep
    y += ny * deep
    z += nz * deep
    other.x -= nx * deep
    other.y -= ny * deep
    other.z -= nz * deep

    val coming = (dx - other.dx) * nx + (dy - other.dy) * ny + (dz - other.dz) * nz
    if (coming >= 0) return true
    val each = -(1 + if (-coming >= SETTLE) Stuff.PLASTIC.give else 0.0) * coming / 2
    dx += nx * each
    dy += ny * each
    dz += nz * each
    other.dx -= nx * each
    other.dy -= ny * each
    other.dz -= nz * each

    val ux = dx - other.dx + BALL * (ny * (wz + other.wz) - nz * (wy + other.wy))
    val uy = dy - other.dy + BALL * (nz * (wx + other.wx) - nx * (wz + other.wz))
    val uz = dz - other.dz + BALL * (nx * (wy + other.wy) - ny * (wx + other.wx))
    val into = ux * nx + uy * ny + uz * nz
    val sx = ux - nx * into
    val sy = uy - ny * into
    val sz = uz - nz * into
    val sliding = sqrt(sx * sx + sy * sy + sz * sz)
    if (sliding == 0.0) return true

    val held = minOf(sliding * HOLLOW / (1 + HOLLOW) / 2, Stuff.PLASTIC.grip * each) / sliding
    dx -= sx * held
    dy -= sy * held
    dz -= sz * held
    other.dx += sx * held
    other.dy += sy * held
    other.dz += sz * held
    kicked(nx, ny, nz, sx, sy, sz, held)
    other.kicked(nx, ny, nz, sx, sy, sz, held)
    return true
}

/** What it is once a tick has gone by, but in a hand: [moved] as worked out if it moved, or through a hoop and down the chute toward [chute]. */
private fun Ball.after(moved: Moving?, chute: Int?): Ball {
    val lying = lying

    return when {
        moved != null && chute != null -> Ball(at(0, ahead(chute) * RIM_Y, RIM_Z - BALL), Lying.Chute(chute, across = moved.x), spins = at(moved.wx, moved.wy, moved.wz), turned = moved.turned, shooter = shooter)
        moved != null -> moved.landed(this)
        // Sinking down the funnel, it spins on as it went through the rim
        lying is Lying.Chute && lying.left > 1 -> copy(at = at - at(0, 0, SINK), lying = lying.copy(left = lying.left - 1), turned = turned.turned(spins.x * TICK_SECONDS, spins.y * TICK_SECONDS, spins.z * TICK_SECONDS))
        // Out of the chute onto the court it leads to, rolling toward that court's tray, and aside as it dropped aside through the rim
        lying is Lying.Chute -> {
            val way = -ahead(lying.toward) * CHUTE_SPEED
            val aside = lying.across * CHUTE_ASIDE
            Ball(at(lying.across, -ahead(lying.toward) * CHUTE_OUT, floor(CHUTE_OUT) + BALL), Lying.Loose, at(aside, way, 0), at(-way / BALL, aside / BALL, 0), turned, shooter = lying.toward, isRollingOut = true)
        }
        else -> this
    }
}

/** The ball that this was, once it has moved: out on the table once it has touched that, and still long enough in a tray, at rest there. */
private fun Moving.landed(was: Ball): Ball {
    val ball = was.copy(
        at = at(x, y, z),
        lying = if (isOff && was.lying !is Lying.Out) was.offTheToy() else was.lying,
        speed = at(dx, dy, dz),
        spins = at(wx, wy, wz),
        turned = turned,
        isAloft = was.isAloft && !hasLanded && !isOff,
        isRollingOut = was.isRollingOut && !isOff,
        still = if (speed < STILL && spinning < STILL) was.still + 1 else 0,
        loose = was.loose + 1,
    )

    return if (ball.isAtRest) ball.copy(speed = Vector3.NONE, spins = Vector3.NONE) else ball
}

/** Out on the table: a shot still in the air, to be fetched to its shooter's tray, or a ball knocked or rolled off, to the tray of the side it was on. */
private fun Ball.offTheToy(): Lying.Out {
    val by = shooter?.takeIf { lying == Lying.Loose && isAloft && !isRollingOut }

    return Lying.Out(by ?: side, isShot = by != null)
}

/** Whether it lies in a tray, inside it and low. */
internal val Ball.isInTray: Boolean get() = abs(at.y) > TRAY_END - BALL / 2 && abs(at.y) < HALF_LONG && abs(at.x) < HALF_WIDE && at.z < floor(at.y) + BALL + 6
