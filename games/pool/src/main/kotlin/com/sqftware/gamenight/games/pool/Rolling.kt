package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.exact.exp
import com.sqftware.gamenight.exact.pow
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolTable.Pocket
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Round
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.meets
import com.sqftware.gamenight.table.with
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** How long a tick is, in seconds, and in how many steps friction is worked out. What balls meet is worked out to the moment, however long a step is. */
internal const val TICK = Spun.TICK / 1000.0
private const val STEPS = 16
private const val STEP = TICK / STEPS

private const val R = PoolTable.BALL
private const val GRAVITY = 9.81

// As measured of pool balls and cloth: drdavepoolinfo.com/faq/physics/physical-properties
/** How much cloth grips a ball that slides on it, for how hard it is pressed to it, and how much it holds back one that rolls. */
private const val SLIDING = 0.2
private const val ROLLING = 0.01

/** How much a ball that spins in place slows each second, in radians a second. */
private const val PIVOTING = 10.9

/** What is left of how fast two balls come together, once they part. */
internal const val IVORY = 0.95

/** What is left of the energy of a ball pressed into a cushion, as a speed, how much its rubber grips the ball, and the speed past which it gives more than it gives back. */
private const val RUBBER = 0.98
private const val RUBBER_GRIPS = 0.14
private const val RIGID = 2.5
private const val GIVES = 0.4

/** In how many parts the push of a cushion is worked out, up to when the ball has stopped going into it. */
private const val PARTS = 100

/** Two that come together slower, in meters a second, part no faster than that, or they would go on meeting ever sooner. */
private const val SETTLES = 0.02

/** The slowest that anything rolls, in meters a second, before it is at rest. */
private const val STILL = 0.004

/** The most that can meet within one step, as in a rack as it breaks. */
private const val MEETINGS = 400

/** A ball falls into a pocket until it is so far down, in meters, and leaves its back wall with so much of its speed. */
private const val DROP = 0.13
private const val LEATHER = 0.3

/** How fast something is met that is heard as loud as any, in meters a second: a break and the stroke for it are far faster than all else. */
private val PoolTable.On.loudest
    get() = when (this) {
        PoolTable.On.CUE, PoolTable.On.RACK -> 6.0
        PoolTable.On.BALL, PoolTable.On.CUSHION, PoolTable.On.POCKET -> 4.0
    }

/** Balls bend their way no more often than this within a tick, in milliseconds, as closer than that no eye tells. */
private const val APART = 4

private val Down = Vector3(0.0, 0.0, -1.0)
private val Rounded = Round(R)

private fun Vector.level() = Vector3(x, y, 0.0)

/** How far the middle of a ball is from the edge of a cushion that it touches, whose nose is so [high] over the table, in its radii. */
internal fun reach(high: Double = PoolTable.NOSE / R): Double = R * sqrt(1 - (high - 1) * (high - 1))

private val Reach = reach()

/**
 * The ball of that [number]: where its middle is and how fast it goes, in meters to the right of the middle of the table and up it, and meters a second, how it
 * [spins], and how it is [turned]. One that is [fallen] so far into a [pocket] goes [falling] on, in meters a second.
 */
@Serializable
data class Ball(
    val number: Int,
    val at: Vector,
    val speed: Vector = Vector.NONE,
    val spins: Vector3 = Vector3.NONE,
    val turned: Quaternion = Quaternion.NONE,
    val pocket: Pocket? = null,
    val fallen: Double = 0.0,
    val falling: Double = 0.0,
) {
    val isOnTable: Boolean get() = pocket == null

    /** By the rules, one that only spins in place too. */
    val isMoving: Boolean get() = speed != Vector.NONE || spins != Vector3.NONE || !isOnTable

    private fun surface(toward: Vector3) = Rounded.surface(toward, speed.level(), spins)

    /** Rubbed by what lies [toward] it, over which its surface is [sliding], and which grips it by [most] at the most, for each unit of its mass. */
    private fun rubbed(toward: Vector3, sliding: Vector3, most: Double): Ball {
        val spun = Rounded.spunBy(toward, sliding, most)
        val sped = Rounded.spedBy(toward, spun)

        // The cloth and its own weight keep it on the table
        return copy(speed = speed + Vector(sped.x, sped.y), spins = spins + spun)
    }

    /** As the cloth slows it for so long: it slides until it rolls, which holds it back far less. */
    internal fun slowed(time: Double): Ball {
        if (!isMoving) return this
        val sliding = surface(Down).let { it.copy(z = 0.0) }
        val slides = minOf(sliding.length / (3.5 * SLIDING * GRAVITY), time)
        val rubbed = if (slides > 0) rubbed(Down, sliding, SLIDING * GRAVITY * slides) else this
        val upright = rubbed.spins.z.let { it - it.sign * minOf(PIVOTING * time, abs(it)) }
        if (slides == time) return rubbed.copy(spins = rubbed.spins.copy(z = upright))

        val fast = rubbed.speed.length
        val left = fast - ROLLING * GRAVITY * (time - slides)
        if (left < STILL) return rubbed.copy(speed = Vector.NONE, spins = Vector3(0.0, 0.0, upright))
        val speed = rubbed.speed * (left / fast)

        return rubbed.copy(speed = speed, spins = Vector3(-speed.y / R, speed.x / R, upright))
    }

    internal fun gone(time: Double) = if (speed == Vector.NONE) this else copy(at = at + speed * time)

    internal fun turnedOn(time: Double) = if (spins == Vector3.NONE) this else copy(turned = turned.turned(spins * time))

    /** On into the pocket it has fallen in, whose back wall keeps it there. */
    internal fun sunk(time: Double): Ball {
        val hole = checkNotNull(pocket)
        val on = copy(at = at + speed * time, fallen = fallen + falling * time, falling = falling + GRAVITY * time)
        val off = on.at - hole.at
        val room = hole.radius - R
        if (off.length <= room || (on.speed dot off) <= 0) return on
        val out = off.to(1.0)

        return on.copy(speed = on.speed - out * ((1 + LEATHER) * (on.speed dot out)))
    }

    /** Whether it lay against the wall of its pocket already where it is [now], rather than having come across to it. */
    internal fun isAgainstWall(now: Ball): Boolean {
        val hole = checkNotNull(pocket)
        val off = at - hole.at

        return off.length > hole.radius - R && (off dot (now.at - hole.at)) > 0
    }

    /** Both once they part, as they come together so fast along the [way] from this to the other: each rubs the other as they do, which throws it off its line and spins it. */
    internal fun struck(other: Ball, way: Vector, coming: Double): Pair<Ball, Ball> {
        val push = coming * (1 + if (coming < SETTLES) 0.0 else IVORY) / 2
        val toward = way.level()
        val sliding = surface(toward) - other.surface(toward * -1.0)
        val most = grip((sliding - toward * (sliding dot toward)).length) * push
        val (one, next) = copy(speed = speed - way * push) to other.copy(speed = other.speed + way * push)

        return one.rubbed(toward, sliding * 0.5, most) to next.rubbed(toward * -1.0, sliding * -0.5, most)
    }

    /**
     * Off a cushion that lies [out] of it, as Mathavan, Jackson and Parkin have it ("A theoretical analysis of billiard ball dynamics under cushion impacts", 2010):
     * its nose, so [high] in radii, pushes the ball back and down into the cloth, a little at a time, and both rub it as they do, until the rubber has given back what it
     * has taken in but for what is lost in it.
     */
    internal fun cushioned(out: Vector, high: Double = PoolTable.NOSE / R, sliding: Double = SLIDING): Ball {
        val coming = speed dot out
        if (coming < SETTLES) return copy(speed = speed - out * coming)

        val up = high - 1
        val toward = (out * (reach(high) / R)).level().copy(z = up)
        val part = coming / PARTS
        val kept = RUBBER * if (coming > RIGID) pow(RIGID / coming, GIVES) else 1.0
        var now = this
        var taken = 0.0

        fun pushed() {
            val over = now.surface(toward).let { it - toward * (it dot toward) }
            val rub = if (over.length > 0) over * (-RUBBER_GRIPS / over.length) else Vector3.NONE
            // How hard the cloth is pressed for each part of the push
            val pressed = maxOf(up - rub.z, 0.0)
            val on = now.surface(Down).let { it.copy(z = 0.0) }
            val drag = if (on.length > 0) on * (-sliding * pressed / on.length) else Vector3.NONE
            val force = toward * -1.0 + rub + drag

            now = now.copy(
                speed = now.speed + Vector(force.x, force.y) * part,
                spins = now.spins + ((toward cross rub) + (Down cross drag)) * (2.5 / R * part),
            )
        }

        while ((now.speed dot out) > 0) {
            taken += (now.speed dot out) * part
            pushed()
        }
        var given = 0.0
        while (given < kept * kept * taken) {
            pushed()
            given -= (now.speed dot out) * part
        }

        return now
    }
}

/** How much balls grip each other, as Alciatore fitted it to what was measured: less the faster they slide on each other. */
internal fun grip(fast: Double): Double = 0.00995 + 0.108 * exp(-1.088 * fast)

/** What a ball met, by its number: the cue ball, past the head string or not, a cushion, or a pocket that it fell into. */
internal sealed interface Meeting {
    data class WithCueBall(val ball: Int, val isPastLine: Boolean) : Meeting

    data class WithCushion(val ball: Int) : Meeting

    data class WithPocket(val ball: Int, val pocket: Pocket) : Meeting
}

/** What a tick of rolling comes to: the balls that are still seen, what met in it, in order, what was heard, and where each ball's way bent, by its number. */
internal class Roll(val balls: List<Ball>, val met: List<Meeting>, val hits: List<PoolTable.Hit>, val bends: Map<Int, List<PoolTable.Bend>>)

/** These balls once they have rolled for a tick. */
internal fun List<Ball>.rolled(): Roll = Rolling(this).run {
    repeat(STEPS) { step() }
    ended()
}

private class Rolling(start: List<Ball>) {
    private var balls = start
    private val met = mutableListOf<Meeting>()
    private val hits = mutableListOf<PoolTable.Hit>()
    private val bends = mutableMapOf<Int, MutableList<PoolTable.Bend>>()
    private var time = 0.0

    /** How long of the next step is over already, as balls that clash take longer than one. */
    private var ahead = 0.0

    private val millis get() = (time * 1000).toInt()

    /** Half of what the cloth does comes before and half after, so that a ball gets as far as it does as it slows. */
    fun step() {
        balls = balls.map { if (it.isOnTable) it.slowed(STEP / 2) else it }
        travel()
        balls = balls.mapNotNull { ball ->
            if (ball.isOnTable) ball.slowed(STEP / 2).turnedOn(STEP).pocketed() else ball.fell()
        }
    }

    /** Heard as it comes against the back wall of its pocket, but not as it slides around it, and as it lands, after which it is gone. */
    private fun Ball.fell(): Ball? {
        val on = sunk(STEP)
        if (!isAgainstWall(on)) heard(PoolTable.On.POCKET, (on.speed - speed).length)
        if (on.fallen < DROP) return on

        heard(PoolTable.On.POCKET, on.falling)
        return null
    }

    private fun Ball.pocketed(): Ball {
        if (speed == Vector.NONE || abs(at.x) < PoolTable.WIDE / 2 - HOLES) return this
        val hole = Pocket.entries.firstOrNull { (at - it.at).length < it.radius } ?: return this
        met += Meeting.WithPocket(number, hole)

        return copy(pocket = hole)
    }

    /** Alike hits as near as this are heard as one, the louder: the same recording played twice so close would buzz. */
    private fun heard(on: PoolTable.On, fast: Double) {
        if (fast < SETTLES) return
        val hit = PoolTable.Hit(on, millis, on.loudness(fast))
        val at = hits.indexOfLast { it.on == on && hit.after - it.after < AS_ONE }

        if (at < 0) hits += hit else if (hits[at].loud < hit.loud) hits[at] = hits[at].copy(loud = hit.loud)
    }

    private fun Ball.bent() {
        val own = bends.getOrPut(number, ::mutableListOf)
        if (own.isEmpty() || millis - own.last().after >= APART) own += PoolTable.Bend(millis, PoolTable.fine(at.x), PoolTable.fine(at.y))
    }

    /** From one meeting to the next, each at the moment it comes. */
    private fun travel() {
        var left = STEP - ahead
        var meetings = 0

        while (meetings++ < MEETINGS) {
            val next = nextMeeting(left) ?: break
            go(next.after)
            left -= next.after
            left -= next.meet()
        }
        go(maxOf(left, 0.0))
        ahead = maxOf(-left, 0.0)
    }

    private fun go(by: Double) {
        balls = balls.map { if (it.isOnTable) it.gone(by) else it }
        time += by
    }

    /** What comes next, after so long, and what makes it happen, which says how long that takes. */
    private class Next(val after: Double, val meet: () -> Double)

    private fun nextMeeting(within: Double): Next? {
        var next: Next? = null
        fun offer(after: Double?, meet: () -> Double) {
            if (after != null && after <= (next?.after ?: within)) next = Next(after, meet)
        }

        for (i in balls.indices) {
            val ball = balls[i]
            if (!ball.isOnTable) continue

            for (j in 0 until i) {
                val other = balls[j]
                if (!other.isOnTable || ball.speed == Vector.NONE && other.speed == Vector.NONE) continue
                // Most are too far apart, which plain numbers tell far sooner
                val offX = other.at.x - ball.at.x
                val offY = other.at.y - ball.at.y
                val closing = offX * (ball.speed.x - other.speed.x) + offY * (ball.speed.y - other.speed.y)
                if (closing <= 0 || offX * offX + offY * offY - 4 * R * R > 2 * closing * within) continue
                offer(meets(other.at - ball.at, ball.speed - other.speed, 2 * R)) { strike(i, j) }
            }
            // Nothing but the middle of the table is that far from every edge
            if (ball.speed == Vector.NONE || abs(ball.at.x) < PoolTable.WIDE / 2 - NEAR && abs(ball.at.y) < PoolTable.LONG / 2 - NEAR) continue

            for (edge in Edges) offer(meets(edge, ball)) { cushion(i, edge.out) }
            for (tip in Tips) offer(meets(tip - ball.at, ball.speed, Reach)) { cushion(i, (tip - balls[i].at).to(1.0)) }
        }

        return next
    }

    private fun meets(edge: Edge, ball: Ball): Double? {
        val closing = ball.speed dot edge.out
        if (closing <= 0) return null
        val off = ball.at - edge.from
        val short = -(off dot edge.out) - Reach
        // One that is behind it is in a pocket's mouth, past its tip
        if (short < -Reach) return null
        val after = maxOf(short / closing, 0.0)
        val along = (off + ball.speed * after) dot edge.way

        return after.takeIf { along in 0.0..edge.long }
    }

    private fun strike(i: Int, j: Int): Double {
        val (one, other) = balls[i] to balls[j]
        val way = (other.at - one.at).to(1.0)
        val coming = (one.speed - other.speed) dot way

        listOf(one, other).takeIf { both -> both.any { it.number == 0 } }?.first { it.number != 0 }?.let { met += Meeting.WithCueBall(it.number, isPastLine = it.at.y > PoolTable.HEAD_STRING) }

        val touching = balls.touching(one) + other
        heard(if (touching.size > RACKED) PoolTable.On.RACK else PoolTable.On.BALL, coming)
        val (parted, took) = if (touching.size > 2 && coming > SETTLES) touching.toList().clashed(coming) else one.struck(other, way, coming).toList() to 0.0
        val sent = parted.associateBy { it.number }
        touching.forEach { it.bent() }
        balls = balls.map { sent[it.number] ?: if (it.isOnTable) it.gone(took) else it }
        time += took

        return took
    }

    private fun cushion(i: Int, out: Vector): Double {
        val ball = balls[i]

        met += Meeting.WithCushion(ball.number)
        heard(PoolTable.On.CUSHION, ball.speed dot out)
        balls = balls.with(i, ball.cushioned(out))
        ball.bent()

        return 0.0
    }

    /** Of two that are heard alike at once, only the louder is, or they would add up. */
    fun ended() = Roll(balls, met, hits, bends)

    private companion object {
        /** How far from a side of the table a ball may meet a cushion within a step. */
        const val NEAR = 0.12

        /** How far in from a side of the table a pocket reaches. */
        const val HOLES = 0.03

        /** How many lie against each other, at least, in what is still a rack. */
        const val RACKED = 10

        /** In milliseconds. */
        const val AS_ONE = 15
    }
}

/** How loud it is heard as it is met so fast, from 0 for not at all to 100: twice as loud for twice as fast, so that a soft touch and a hard hit are plain to tell apart. */
internal fun PoolTable.On.loudness(fast: Double): Int = (100 * (fast / loudest).coerceIn(0.0, 1.0)).roundToInt()
