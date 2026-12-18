package com.sqftware.gamenight.games.puppyracers

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.Yard.Companion.BALL
import com.sqftware.gamenight.table.Yard.Companion.GATE
import com.sqftware.gamenight.table.Yard.Companion.HALF
import com.sqftware.gamenight.table.Yard.Companion.LANE
import com.sqftware.gamenight.table.Yard.Companion.TRACK
import com.sqftware.gamenight.table.strike
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit

// In centimeters across the yard from its middle, up it from the near edge of the buttons and up from the table, as tools/puppyracers.html
// draws it, and in seconds

/** How long a tick is, how many steps it is worked out in, and how many times in each whatever overlaps is pushed apart. */
internal val TICK = 66.milliseconds
private const val STEPS = 4
private const val ROUNDS = 3
private val SECONDS = TICK.toDouble(DurationUnit.SECONDS)
private val STEP = SECONDS / STEPS

/**
 * The floor of the bowl: lowest just in front of each gate, from which it rises across a trough along each track, over a low ridge
 * between the two, more steeply toward the gate than away from it, and curls up at the far side, where the racers turn. It is as shallow
 * as the drawing of it, which is shallower than the toy, so the balls are pulled down it harder than by gravity, to roll back in front of
 * a racer as quickly as in the toy, and its ridge is low enough for a ball a racer knocks aside to roll over now and then.
 */
private const val FLOOR = 0.5
private const val LOWEST = 32.5
private const val ACROSS = 0.0047
private const val TROUGH = 0.035
private const val ROUNDED = 0.5
private const val NEAR = 0.072
private const val FAR = 0.018
private const val CURLS = 40.0
private const val CURL = 0.15
private const val PULL = 3000.0

/** Its rim: straight sides, and a far end round as half an ellipse about [MIDDLE]. */
private const val SIDE = 9.2
private const val MIDDLE = 35.6
private const val DEEP = 7.0

/** How much of its speed a ball loses each second as it rolls, and how much it keeps as it bounces off something. */
private const val DRAG = 6.0
private const val BOUNCE = 0.5

/** A ball that gets no further than this in a tick stays where it is, or those at rest would creep. */
private const val STILL = 0.02

/** How fast a racer shoves a ball as it steps, and how hard a press jolts each in the bowl. */
private const val SHOVE = 20.0
private const val JOLT = 3.0

/** How hard someone tips the toy toward their own side, enough to roll a ball over the ridge from the other. */
private const val TIP = 50.0

/** Where a ball goes once through a gate: the first into each side yard nearest the buttons and the next behind it, as fast as at most, and how much faster each second. */
private val YARD = Vector(7.3, 17.6)
private const val APART = 3.9
private const val LAST = 2
private const val YARD_Z = 2.85
private const val FASTEST = 60.0
private const val FASTER = 120.0

/** A ball rolling in the bowl as its [marble] has it, or once through the gate on [side], on its way to the so manyth [place] in its side yard, until it [isHome] there. */
data class Ball(val marble: Marble, val side: Int? = null, val place: Int = 0, val isHome: Boolean = false) {
    val isInBowl: Boolean get() = side == null

    val isStill: Boolean get() = isHome || isInBowl && marble.roll == Vector.NONE

    /** Of [dye], where it is to the nearest millimeter. */
    fun shown(dye: Dye): Yard.Ball {
        val (x, y) = marble.at
        val z = if (isInBowl) floor(marble.at) + BALL else YARD_Z

        return Yard.Ball(dye, (x * 10).roundToInt(), (y * 10).roundToInt(), (z * 10).roundToInt(), isHome)
    }

    /** A tick nearer its place in its side yard. */
    fun homeward(): Ball {
        val side = side ?: return this
        if (isHome) return this

        val there = Vector(if (side == 0) -YARD.x else YARD.x, YARD.y + minOf(place, LAST) * APART)
        val speed = minOf(marble.roll.length + FASTER * SECONDS, FASTEST)
        val left = there - marble.at

        return if (left.length <= speed * SECONDS) copy(marble = Marble(there, Vector.NONE), isHome = true) else copy(marble = Marble(marble.at + left.to(speed * SECONDS), left.to(speed)))
    }
}

/** As the box has them, in a row in front of the doghouse, each a little out of line, to roll down into the bowl. */
internal fun startingBalls(random: Random): List<Ball> = listOf(-6.9, -3.5, 0.0, 3.5, 6.9).map { x ->
    Ball(Marble(Vector(x + random.nextDouble(-0.3, 0.3), random.nextDouble(37.5, 39.0)), Vector.NONE))
}

/** These once a tick has gone by with the [racers] where they are. */
internal fun List<Ball>.rolled(racers: List<Yard.Racer>): List<Ball> {
    val inBowl = indices.filter { this[it].isInBowl }
    val marbles = inBowl.map { this[it].marble }.toMutableList()
    val was = marbles.map { it.at }

    repeat(STEPS) {
        for (i in marbles.indices) {
            val roll = marbles[i].run { (roll - slope(at) * (PULL * STEP)) * maxOf(0.0, 1 - DRAG * STEP) }
            marbles[i] = Marble(marbles[i].at + roll * STEP, roll)
        }
        repeat(ROUNDS) {
            for (i in marbles.indices) for (j in 0 until i) marbles.strike(i, j, 2 * BALL, BOUNCE)
            for (i in marbles.indices) marbles[i] = marbles[i].shovedBy(racers, 0.0).inBowl(racers)
        }
    }

    val balls = map { it.homeward() }.toMutableList()
    inBowl.forEachIndexed { i, at -> balls[at] = balls[at].copy(marble = if ((marbles[i].at - was[i]).length < STILL) Marble(was[i], Vector.NONE) else marbles[i]) }

    return balls.throughTheGates()
}

/** These once [racers] have moved for a press, which jolts the whole toy, and [random] which way each ball in the bowl, and with it [tippedTo] a track if so. */
internal fun List<Ball>.pressedBy(racers: List<Yard.Racer>, random: Random, tippedTo: Int?): List<Ball> = map { ball ->
    if (!ball.isInBowl) return@map ball

    val tip = tippedTo?.let { Vector(trackX(it).sign * TIP, 0.0) } ?: Vector.NONE
    val jolt = random.nextDouble(2 * PI).let { Vector(cos(it), sin(it)) * JOLT } + tip
    ball.copy(marble = ball.marble.pushed(jolt).shovedBy(racers, SHOVE).inBowl(racers))
}.throughTheGates()

/** How high the floor of the bowl is at [p]. */
private fun floor(p: Vector): Double {
    val (across, along) = fromLowest(p)

    return FLOOR + ACROSS * across * across + TROUGH * hypot(across, ROUNDED) + (if (along < 0) NEAR else FAR) * along * along +
        CURL * maxOf(p.y - CURLS, 0.0).let { it * it }
}

/** How steeply the floor rises at [p], and which way. */
private fun slope(p: Vector): Vector {
    val (across, along) = fromLowest(p)

    return Vector(2 * ACROSS * across + TROUGH * across / hypot(across, ROUNDED), 2 * (if (along < 0) NEAR else FAR) * along + 2 * CURL * maxOf(p.y - CURLS, 0.0))
}

/** How far [p] is across from the nearer track, and up from where the floor is lowest along it. */
private fun fromLowest(p: Vector) = Vector(p.x - trackX(sideOf(p)), p.y - LOWEST)

private fun trackX(track: Int) = if (track == 0) -TRACK else TRACK

private fun sideOf(p: Vector) = if (p.x < 0) 0 else 1

/**
 * Which way a ball at [p] is pushed out of the racer on [track] and how far, if it is in its way. Going up, the racer meets it with its round
 * head, which glances it aside; coming back, its head flipped over pushes it square.
 */
private fun Yard.Racer.out(track: Int, p: Vector): Pair<Vector, Double>? {
    val x = trackX(track)

    if (!isComingBack) {
        val off = p - Vector(x, p.y.coerceIn(span.start + HALF, span.endInclusive - HALF))
        return if (off.length >= HALF + BALL) null else (if (off == Vector.NONE) Vector(1.0, 0.0) else off.to(1.0)) to HALF + BALL - off.length
    }

    val off = p - Vector(p.x.coerceIn(x - HALF, x + HALF), p.y.coerceIn(span))
    if (off != Vector.NONE) return if (off.length < BALL) off.to(1.0) to BALL - off.length else null

    return listOf(Vector(-1.0, 0.0) to p.x - (x - HALF), Vector(1.0, 0.0) to x + HALF - p.x, Vector(0.0, -1.0) to p.y - span.start, Vector(0.0, 1.0) to span.endInclusive - p.y)
        .minBy { it.second }
        .let { (way, deep) -> way to deep + BALL }
}

/** Out of the way of the [racers], each of which gives it at least so much [speed] out of its way. */
private fun Marble.shovedBy(racers: List<Yard.Racer>, speed: Double): Marble = racers.foldIndexed(this) { track, marble, racer ->
    val (way, deep) = racer.out(track, marble.at) ?: return@foldIndexed marble
    val along = marble.roll dot way

    Marble(marble.at + way * deep, if (along < speed) marble.roll + way * (speed - along) else marble.roll)
}

/** Back in the bowl if it has rolled out, but through a gate that a racer coming back holds open from just before its nose reaches it until its tail is through. */
private fun Marble.inBowl(racers: List<Yard.Racer>): Marble {
    val reach = Vector(SIDE - BALL, DEEP - BALL)
    val (x, y) = at
    val ends = Vector(x / reach.x, (y - MIDDLE) / reach.y)
    val walled = when {
        y > MIDDLE - 1 && ends.length > 1 -> bounced(Vector(ends.x / reach.x, ends.y / reach.y).to(1.0), (ends.length - 1) * minOf(reach.x, reach.y), BOUNCE)
        abs(x) > reach.x -> bounced(Vector(x.sign, 0.0), abs(x) - reach.x, BOUNCE)
        else -> this
    }
    val isLetThrough = racers.withIndex().any { (track, racer) ->
        racer.isComingBack && abs(walled.at.x - trackX(track)) < LANE && racer.span.start < GATE + 2 * BALL && racer.span.endInclusive > GATE
    }

    return if (walled.at.y < GATE + BALL && !isLetThrough) walled.bounced(Vector(0.0, -1.0), GATE + BALL - walled.at.y, BOUNCE) else walled
}

/** These, with each ball in the bowl that has gone through a gate taking the next place in that side's yard. */
private fun List<Ball>.throughTheGates(): List<Ball> {
    val balls = toMutableList()

    for (i in balls.indices) {
        val ball = balls[i]
        if (!ball.isInBowl || ball.marble.at.y >= GATE) continue

        val side = sideOf(ball.marble.at)
        balls[i] = ball.copy(side = side, place = balls.count { it.side == side })
    }

    return balls
}
