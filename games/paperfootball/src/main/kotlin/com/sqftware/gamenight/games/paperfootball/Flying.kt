package com.sqftware.gamenight.games.paperfootball

import com.sqftware.gamenight.exact.atan2
import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Desk.Football
import com.sqftware.gamenight.table.Move.Flick
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** How long a tick is, in seconds, and in how many steps it is worked out. */
internal const val TICK = 0.066
private const val STEPS = 16
private const val STEP = TICK / STEPS

private const val GRAVITY = 9.81

/** How much speed paper loses on wood in a second, and what is left of it where it lands. */
private const val SLOWING = 2.6
private const val BOUNCE = 0.3
private const val SKID = 0.55

/** How low the floor is, and how far away a kick is out of sight. */
private const val FLOOR = -0.7
private const val AWAY = 1.5

/** The goal: half the gap between the fingers, how far aside each finger is and the far side of each hand, and how high the thumbs and the fingertips are. */
private const val HALF = 0.0535
private const val FINGER = 0.0625
private const val HANDS = 0.13
internal const val THUMBS = 0.052
internal const val FINGERTIPS = 0.14

private const val KICKED = 50 * PI / 180

/** How high the middle of the ball is when it stands on one sharp point with the other straight above it, and while it lies flat. */
private const val STANDING = 0.0385
private const val LYING = Desk.THICK / 2

/** Where the ball is and how it lies, as a [Football] does but in meters and radians, or how fast all that changes. */
@Serializable
data class Pose(val x: Double, val y: Double, val z: Double = 0.0, val turned: Double = 0.0, val tipped: Double = 0.0, val rolled: Double = 0.0) {
    internal val isOnDesk get() = abs(x) < Desk.WIDE / 2 && y in 0.0..Desk.LONG
    internal val isOnFloor get() = z <= FLOOR

    /** Whether it lies on the desk with a point of it over the far edge. */
    internal val isHanging get() = isOnDesk && Desk.outline.any { (a, b) -> y + a * sin(turned) + b * cos(turned) > Desk.LONG }

    internal fun after(speed: Pose, time: Double) =
        Pose(x + speed.x * time, y + speed.y * time, z + speed.z * time, turned + speed.turned * time, tipped + speed.tipped * time, rolled + speed.rolled * time)

    internal fun shown() = Football(tenths(x), tenths(y), tenths(z), degrees(turned), degrees(tipped), degrees(rolled))

    private fun tenths(meters: Double) = (meters * 10_000).roundToInt()

    private fun degrees(radians: Double) = (radians * 180 / PI).roundToInt()
}

/** Where a turn starts, turned any way. */
internal fun laid(random: Random) = Pose(0.0, 0.07, LYING, turned = random.nextDouble(2 * PI))

/** Upright for a kick from where it lies, or as near to that as whoever kicks can see all of it and flick it. */
internal fun Pose.stood() = Pose(x.coerceIn(-0.1, 0.1), y.coerceIn(0.12, 0.7), STANDING)

private val Flick.fast get() = hypot(aside.toDouble(), ahead.toDouble())

/** The speed of a ball that goes so fast the way the finger went, but straighter. */
private fun Flick.sent(speed: Double, straighter: Double) = (atan2(aside.toDouble(), ahead.toDouble()) * straighter).let { Pose(sin(it) * speed, cos(it) * speed) }

/** The speed of a ball flicked across the desk. It spins a little, whichever way it was hit. */
internal fun Flick.slid(random: Random) = min(fast / 1750, 2.6).let { sent(it, 0.8).copy(turned = random.nextDouble(-5.0, 5.0) * min(1.0, it)) }

internal fun Flick.kicked() = min(1.5 + fast / 2300, 4.0).let { sent(it * cos(KICKED), 0.7).copy(z = it * sin(KICKED), tipped = 15.0) }

internal enum class Kick(val said: String) { GOOD("It’s good!"), POST("Off the finger"), LOW("Too low"), WIDE("Wide"), SHORT("Short") }

/** A ball [at] a place, its [speed] until it is at rest or gone, and what has [come] of it if it was kicked. */
internal data class Flight(val at: Pose, val speed: Pose?, val come: Kick? = null) {
    /** This a tick later, with [step] taken for each part of it. The first that comes of a kick counts. */
    fun next(step: Flight.(Pose) -> Flight) = (1..STEPS).fold(this) { now, _ -> now.speed?.let { now.step(it) }?.let { it.copy(come = now.come ?: it.come) } ?: now }

    /** One part of a tick later on its way across the desk, or over the edge of it, where it tips as it falls. */
    fun slide(speed: Pose): Flight {
        val fast = hypot(speed.x, speed.y)
        val next = at.after(speed.copy(turned = speed.turned * min(1.0, fast * 4)), STEP)

        if (!at.isOnDesk) {
            fun tipping(along: Double) = along.sign * 7 * min(1.0, abs(along) * 4)

            return Flight(next, speed.copy(z = speed.z - GRAVITY * STEP, tipped = tipping(speed.y), rolled = tipping(speed.x)).takeUnless { next.isOnFloor })
        }

        val left = 1 - SLOWING * STEP / fast
        return if (left > 0) Flight(next, speed.copy(x = speed.x * left, y = speed.y * left, turned = speed.turned * (1 - 3.2 * STEP))) else copy(speed = null)
    }

    /** One part of a tick later through the air. */
    fun fly(speed: Pose): Flight {
        val falling = speed.copy(z = speed.z - GRAVITY * STEP)
        val next = at.after(falling, STEP)
        val off = abs(next.x)
        val isAtGoal = at.y < Desk.GOAL && next.y >= Desk.GOAL

        return when {
            isAtGoal && next.z < FINGERTIPS && abs(off - FINGER) < 0.022 -> Flight(at, falling.copy(x = next.x.sign * if (off < FINGER) -0.2 else 0.4, y = -0.35 * falling.y), Kick.POST)
            isAtGoal && next.z < THUMBS && off < HANDS -> Flight(at, falling.copy(y = -0.25 * falling.y), Kick.LOW)
            isAtGoal -> Flight(next, falling, if (off < HALF) Kick.GOOD else Kick.WIDE)
            at.z >= LYING && next.z < LYING && next.isOnDesk -> next.copy(z = LYING).bounced(falling)
            next.isOnFloor || next.y > AWAY -> Flight(next, speed = null, Kick.SHORT)
            else -> Flight(next, falling)
        }
    }

    /** Off the desk again, or flat on whichever side it is nearer to. */
    private fun Pose.bounced(falling: Pose) =
        if (falling.z < -0.6) Flight(this, Pose(falling.x * SKID, falling.y * SKID, -BOUNCE * falling.z, tipped = falling.tipped * SKID), Kick.SHORT)
        else Flight(copy(tipped = (floor(tipped / PI) + 0.5) * PI), speed = null, Kick.SHORT)
}
