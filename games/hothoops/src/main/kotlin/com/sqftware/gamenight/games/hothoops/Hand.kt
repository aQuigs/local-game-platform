package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Hoops.Companion.BALL
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_FROM
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_LOW
import com.sqftware.gamenight.table.Hoops.Companion.CUP_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.CUP_OUT
import com.sqftware.gamenight.table.Hoops.Companion.HALF_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.HINGE
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import com.sqftware.gamenight.table.Vector3
import kotlin.math.abs
import kotlin.math.ceil

/**
 * How a hand carries a ball: lifted at least so high over where it lies and where it goes, so far clear of the toy and of the balls lying still on
 * its way, and at most so far a tick at its fastest, about 1.8 m/s. It catches up a ball rolling in its tray so slowly, and waits on one rolling
 * or flying faster that could meet it.
 */
private const val LIFT = 30.0
private const val CLEAR = 5.0
private const val HAND = 120.0
private const val HANDY = 100.0

/** How high a hand need lift a ball to clear all of the toy, how finely its way is tried, and how far at most it slides a ball out from under the toy. */
private const val SKY = 360.0
private const val GRID = 4
private const val REACH = 260

/** How much faster than on average a hand goes at its fastest, half way along a leg, as [eased] has it. */
private const val PEAK = 1.5

/** From none at nothing to all at one, at first and at last slowly. */
private fun eased(part: Double) = part.coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }

/** Where a hand puts it down. */
internal val Lying.Carried.to: Vector3 get() = way.last()

/**
 * Where it is once [gone] ticks of the way have: each leg in so many ticks, soon up to speed and soon slowed again, as a hand moves. So a tick ends
 * at every turn, and a screen that glides it from tick to tick keeps to its way.
 */
internal fun Lying.Carried.at(gone: Int): Vector3 = way.along(walked(gone))

private fun Lying.Carried.walked(gone: Int): Double {
    var far = 0.0
    var left = gone
    for ((from, to) in way.zipWithNext()) {
        val leg = (to - from).length
        val ticks = ticksFor(leg)
        if (left < ticks) return far + leg * eased(left.toDouble() / ticks)
        far += leg
        left -= ticks
    }
    return far
}

private fun ticksFor(leg: Double) = maxOf(1, ceil(PEAK * leg / HAND).toInt())

private val List<Vector3>.long: Double get() = zipWithNext { from, to -> (to - from).length }.sum()

/** Where so [far] along it is. */
private fun List<Vector3>.along(far: Double): Vector3 {
    var left = far
    for ((from, to) in zipWithNext()) {
        val leg = (to - from).length
        if (left <= leg && leg > 0) return from + (to - from) * (left / leg)
        left -= leg
    }
    return last()
}

/** Points all along it, from so [far] along. */
private fun List<Vector3>.samples(far: Double = 0.0): List<Vector3> = (0..ceil((long - far) / GRID).toInt()).map { along(far + it * GRID) }

/** Whether a hand would take it from [end]'s tray to put on the lever: lying there at rest, or rolling in it so slowly that a hand easily catches it. */
internal fun Ball.isToHand(end: Int): Boolean = lying == Lying.Tray(end) && (isAtRest || speed.length < HANDY && isInTray)

/** Whether [end]'s hand is carrying a ball: it carries one at a time. */
internal fun List<Ball>.isHandBusy(end: Int): Boolean = any { (it.lying as? Lying.Carried)?.end == end }

/**
 * The ball at [me] of these taken up by hand from where it lies, to be put down [to] there in [end]'s tray or, [isToLever], in its lever's cup; or
 * not yet, while its way would cross what is left of another hand's, or a ball rolling or flying fast could meet it.
 */
internal fun List<Ball>.takenUp(me: Int, end: Int, isToLever: Boolean, to: Vector3): Ball? {
    val carried = carry(this[me], me, end, isToLever, to)
    val way = (carried.lying as Lying.Carried).way.samples()
    val isInWay = withIndex().any { (at, ball) ->
        val other = ball.lying as? Lying.Carried
        at != me && other != null && other.way.samples(other.walked(other.gone)).any { there -> way.any { (it - there).length < 2 * BALL + CLEAR } }
    }

    return carried.takeUnless { isInWay || isComing(me, this[me].at, this[me].at) }
}

/** The same, as [ball] is now, whether or not another hand is in the way. */
private fun List<Ball>.carry(ball: Ball, me: Int, end: Int, isToLever: Boolean, to: Vector3): Ball {
    val way = wayOf(ball.at, to, lyingStill(me))
    val carried = Lying.Carried(end, isToLever, way, way.zipWithNext { from, next -> ticksFor((next - from).length) }.sum())

    return ball.copy(lying = carried, speed = Vector3.NONE, spins = Vector3.NONE, isAloft = false, isRollingOut = false, still = 0, loose = 0)
}

/** The ball at [me] of these fetched by [end]'s hand to its tray, once that hand is free, there is a place for it, and no other hand is in its way. */
internal fun List<Ball>.fetched(me: Int, end: Int): Ball {
    if (isHandBusy(end)) return this[me]
    val place = placeIn(end, places(me), this[me].at.x) ?: return this[me]

    return takenUp(me, end, isToLever = false, place) ?: this[me]
}

/**
 * The ball at [me] of these a tick further along its hand's way, [carried]: let go of on the last. Lowering it where a ball has come since, a hand
 * holds it until that lies still, then carries it on to a free place in its tray, back there from a lever's cup taken, as its hand is then free to
 * fetch the ball in it, or holds it until there is one. And it holds it while a ball rolling or flying fast could meet it.
 */
internal fun List<Ball>.handed(me: Int, carried: Lying.Carried): Ball {
    val ball = this[me]
    val gone = carried.gone + 1
    val isLowering = gone > carried.ticks - ticksFor((carried.to - carried.way[carried.way.size - 2]).length)
    if (isLowering && !carried.to.isFree(lying(me))) {
        // What came there may yet roll on or aside, so a hand chooses elsewhere only once it lies still
        if (!carried.to.isFree(lying(me) - lyingStill(me).toSet())) return ball
        val place = placeIn(carried.end, places(me), ball.at.x)
        return place?.let { takenUp(me, carried.end, isToLever = false, it) } ?: ball
    }
    val next = carried.at(gone)
    if (isComing(me, ball.at, next)) return ball
    if (gone == carried.ticks) return ball.copy(at = carried.to, lying = if (carried.isToLever) Lying.Cup(carried.end) else Lying.Tray(carried.end))

    return ball.copy(at = next, lying = carried.copy(gone = gone))
}

/** The ball at [me] of these, [carried], stopped by its hand [at] there, where it came down on a ball, and carried on from there. */
internal fun List<Ball>.stoppedAt(me: Int, at: Vector3, carried: Lying.Carried): Ball = carry(this[me].copy(at = at), me, carried.end, carried.isToLever, carried.to)

/**
 * Whether a ball but [me] rolling or flying fast could come within reach of one a hand carries [from] there [to] there in a tick, as far as it goes
 * in one: a hand waits on it rather than have it bounce off the ball in its hand, which a screen, gliding each ball straight from tick to tick,
 * would show going into it.
 */
private fun List<Ball>.isComing(me: Int, from: Vector3, to: Vector3): Boolean =
    withIndex().any { (at, ball) -> at != me && ball.speed.length > HANDY && ball.at.apartFrom(from, to) < 2 * BALL + CLEAR + ball.speed.length * TICK_SECONDS }

/** How far it is from the nearest point [from] there [to] there. */
private fun Vector3.apartFrom(from: Vector3, to: Vector3): Double {
    val way = to - from
    val long = way dot way
    val along = if (long == 0.0) 0.0 else (((this - from) dot way) / long).coerceIn(0.0, 1.0)

    return (this - (from + way * along)).length
}

/** Where the balls but [me] lie still, as a hand keeps clear of them: in a cup, at rest in a tray, or still on the toy or the table. */
private fun List<Ball>.lyingStill(me: Int) =
    filterIndexed { at, ball -> at != me && (ball.lying is Lying.Cup || ball.isAtRest || (ball.lying == Lying.Loose || ball.lying is Lying.Out) && ball.still > 0) }.map { it.at }

/** Where the balls but [me] are, or will be once their hands put them down. */
private fun List<Ball>.places(me: Int) = filterIndexed { at, ball -> at != me && ball.lying !is Lying.Chute }.map { (it.lying as? Lying.Carried)?.to ?: it.at }

/** Where the balls but [me] are, but those in a hand or down a chute. */
private fun List<Ball>.lying(me: Int) = filterIndexed { at, ball -> at != me && ball.lying !is Lying.Chute && ball.lying !is Lying.Carried }.map { it.at }

private fun Vector3.isFree(of: List<Vector3>) = of.all { (it - this).length >= 2 * BALL }

/**
 * Where a hand puts a ball down in [end]'s tray, clear of the [places] of the others: in the lowest slot clear of them, of two the nearer [x]; with
 * none clear, anywhere along the tray's two rows, nearest [x]; or with nowhere clear, nowhere yet.
 */
private fun placeIn(end: Int, places: List<Vector3>, x: Double): Vector3? {
    val free = (0 until SLOTS).filter { slot(end, it).isFree(places) }
    if (free.isNotEmpty()) return slot(end, free.minWith(compareBy({ it / 2 }, { abs(slot(end, it).x - x) })))

    val most = HALF_WIDE - WALL - BALL
    for (row in 0..1) {
        val first = slot(end, row * 2)
        val place = (-most..most).map { Vector3(it.toDouble(), first.y, first.z) }.filter { it.isFree(places) }.minByOrNull { abs(it.x - x) }
        if (place != null) return place
    }
    return null
}

/**
 * The way a hand carries a ball [from] there [to] there, clear of the toy and of balls lying still at [others]: slid out along what it lies on from
 * under anything of the toy over it, lifted straight up, carried across high enough, beside the toy along its side first if it lay beside it, and
 * put straight down. One already over where it goes is put straight down.
 */
private fun wayOf(from: Vector3, to: Vector3, others: List<Vector3>): List<Vector3> {
    if (hypot(from.x - to.x, from.y - to.y) < TOUCH && from.z > to.z) return listOf(from, to)

    val slide = slid(from, others)
    val rise = slide.lastOrNull() ?: from
    val corners = if (abs(rise.x) > HALF_WIDE) listOf(Vector3(rise.x, to.y, 0.0)) else emptyList()
    var high = maxOf(rise.z, to.z) + LIFT
    while (true) {
        val over = (listOf(rise) + corners + to).map { Vector3(it.x, it.y, high) }
        val isOpen = over.zipWithNext().all { (a, b) -> isClearAlong(a, b, CLEAR, others) } && isClearAlong(over.last(), to + Vector3(0.0, 0.0, GRID.toDouble()), -TOUCH, others)
        if (isOpen || high >= SKY) return (listOf(from) + slide + over + to).inTurn()
        high += GRID
    }
}

/** Without any point the same as the one before it. */
private fun List<Vector3>.inTurn() = filterIndexed { at, it -> at == 0 || it != this[at - 1] }

/** Where a hand slides a ball [from] there along what it lies on, to lift it straight up: nowhere if it can already, or the nearest such place, one way and then another. */
private fun slid(from: Vector3, others: List<Vector3>): List<Vector3> {
    if (isOpenAbove(from, others)) return emptyList()

    for (far in GRID..REACH step GRID) for (dx in -far..far step GRID) for (dy in setOf(far - abs(dx), abs(dx) - far)) {
        val there = from + Vector3(dx.toDouble(), dy.toDouble(), 0.0)
        if (there.isUnder) continue
        for (corner in listOf(from + Vector3(dx.toDouble(), 0.0, 0.0), from + Vector3(0.0, dy.toDouble(), 0.0))) {
            if (isClearAlong(from, corner, -TOUCH, others) && isClearAlong(corner, there, -TOUCH, others) && isOpenAbove(there, others)) return listOf(from, corner, there).inTurn().drop(1)
        }
    }
    return emptyList()
}

/** Whether a cage, or a lever and the ball in its cup, roughly hangs over a ball there: a quick guess before [isOpenAbove] makes sure. */
private val Vector3.isUnder: Boolean
    get() = abs(x) < HALF_WIDE + FRAME + BALL && abs(y) < CAGE_FROM + FRAME + BALL && z < CAGE_LOW ||
        abs(x) < 2 * BALL && abs(y) > HINGE - BALL && abs(y) < HINGE + CUP_OUT + 2 * BALL && z < CUP_HIGH + BALL

/** Whether nothing is over a ball [at] there, so that a hand can lift it straight up. */
private fun isOpenAbove(at: Vector3, others: List<Vector3>) =
    generateSequence(SKY) { it - GRID }.takeWhile { it > at.z }.all { isClear(Vector3(at.x, at.y, it), -TOUCH, others) }

/** Whether a ball is clear all along [from] there [to] there, as [isClear] has it, but where it starts. */
private fun isClearAlong(from: Vector3, to: Vector3, margin: Double, others: List<Vector3>): Boolean {
    val steps = maxOf(1, ceil((to - from).length / GRID).toInt())

    return (1..steps).all { isClear(from + (to - from) * (it.toDouble() / steps), margin, others) }
}
