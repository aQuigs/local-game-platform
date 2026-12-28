package com.sqftware.gamenight.games.kerplunk

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.table.Round
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.Vector3
import kotlin.math.abs

/** How many steps a tick is worked out in, and how long each is, in seconds. */
private const val STEPS = 16
private const val STEP = 1 / 240.0

/** Far less than real for marbles this small, for them to be seen on their way. */
private const val GRAVITY = 300.0
private const val GRIP = 0.35
private const val DRAG = 0.995
private const val ROUNDS = 6

/** A marble that gets no further than this in a tick comes to rest, and one at rest stays where it is, or those at rest would creep until they fell in someone's turn. */
private const val STILL = 0.02

/** The same for one that is on its way back already, or many more would be pushed to and fro by those beside them until patience ends. */
private const val BACK = 0.1

/** How much faster or slower a marble is at once, in radii a second, for what it hit to be heard. */
private const val HARD = 12

/** Below this no stick is in the way. */
private const val THROUGH = -1.5

/** A stick as a line through its [middle] along [way], which starts [from] so far along that and has no end near the tube. */
internal class Rod(val middle: Vector3, val way: Vector3, val from: Double) {
    /** How far above or below its middle it can touch a marble in the tube. */
    val tall = (Stick.RADIUS + 1) * abs(way.z) + 1 + Stick.THICK

    /** How near the two lines come to each other where both are sticks. */
    fun apartFrom(other: Rod): Double {
        val between = middle - other.middle
        val alike = way dot other.way
        val (along, across) = (way dot between) to (other.way dot between)
        val turned = 1 - alike * alike
        if (turned < 1e-4) return between.length

        val here = (alike * across - along) / turned
        val there = (across - alike * along) / turned

        return if (maxOf(abs(here), abs(there)) > Stick.HALF) Double.MAX_VALUE else (between + way * here - other.way * there).length
    }
}

internal val Stick.rod: Rod get() {
    val (start, end) = listOf(from, to).map { Vector3(it.x, it.y, it.z) }
    val across = end - start

    return Rod((start + end) * 0.5, across * (1 / across.length), out / 100.0 - Stick.HALF)
}

private val Ball = Round(1.0)

/** A marble on its way through the tube, or at rest in it. It rolls over whatever it touches, so hardly anything but a hollow holds it. */
private class Body(private val marble: Marble) {
    var at = marble.at
    var speed = marble.speed
    var spins = marble.spins
    var turned = marble.turned
    private var was = at

    fun fall() {
        was = at
        speed += Vector3(0.0, 0.0, -GRAVITY * STEP)
        at += speed * STEP
    }

    /** How fast its surface goes on the side that faces [toward]. */
    fun surface(toward: Vector3) = Ball.surface(toward, (at - was) * (1 / STEP), spins)

    /** Out of what is [deep] in its way, the way that leads [off] it, which grips it if its surface is [sliding] over that. */
    fun push(off: Vector3, deep: Double, sliding: Vector3?) {
        at += off * deep
        if (sliding == null) return

        val toward = off * -1.0
        val spun = Ball.spunBy(toward, sliding, GRIP * deep / STEP)
        spins += spun
        at += Ball.spedBy(toward, spun) * STEP
    }

    /** Whether it has hit something hard. */
    fun land(): Boolean {
        val fell = speed
        speed = (at - was) * (DRAG / STEP)
        spins *= DRAG
        turned = turned.turned(spins * STEP)

        return (speed - fell).length > HARD
    }

    /** What has become of the [marble] by the end of the tick. */
    fun now(): Marble {
        val moved = at - marble.at
        val rests = moved.length < if (moved dot speed > 0) STILL else BACK

        return when {
            !rests -> marble.copy(at = at, speed = speed, spins = spins, turned = turned)
            marble.speed == Vector3.NONE -> marble
            else -> marble.copy(at = at, speed = Vector3.NONE, spins = Vector3.NONE, turned = turned)
        }
    }
}

/** The [marbles] a tick later, and how many milliseconds of it had passed each time that one hit something hard. */
internal class Fall(val marbles: List<Marble>, val hits: List<Int>)

/** These marbles a tick later, of which only those in the tube move. */
internal fun List<Marble>.fallen(sticks: List<Stick>): Fall {
    val all = map { marble -> Body(marble).takeIf { marble.isLoose } }
    val bodies = all.filterNotNull()
    val rods = sticks.map { it.rod }

    val hits = (0 until STEPS).filter {
        bodies.forEach { it.fall() }
        repeat(ROUNDS) { round ->
            // Only as it first meets something, when it is deepest in it: to turn it in every round would take as long as all the rest
            val turns = round == 0

            for (body in bodies) body.heldBy(rods, turns)
            for (i in bodies.indices) for (j in 0 until i) bodies[i].apartFrom(bodies[j], turns)
        }
        // Every one of them is to land, however many have been heard
        bodies.map { it.land() }.any { it }
    }

    return Fall(zip(all) { marble, body -> body?.now() ?: marble }, hits.map { (it * STEP * 1_000).toInt() })
}

private fun Body.heldBy(rods: List<Rod>, turns: Boolean) {
    fun push(off: Vector3, deep: Double) = push(off, deep, if (turns) surface(off * -1.0) else null)

    val far = hypot(at.x, at.y)
    val deep = far - (Stick.RADIUS - 1)
    if (deep > 0) push(Vector3(-at.x / far, -at.y / far, 0.0), deep)
    if (at.z < THROUGH) return

    for (rod in rods) {
        if (abs(at.z - rod.middle.z) > rod.tall) continue

        val from = at - rod.middle
        val off = from - rod.way * maxOf(from dot rod.way, rod.from)
        val length = off.length

        if (length in 1e-9..1 + Stick.THICK) push(off * (1 / length), 1 + Stick.THICK - length)
    }
}

private fun Body.apartFrom(other: Body, turns: Boolean) {
    if (abs(at.z - other.at.z) >= 2) return

    val between = at - other.at
    val length = between.length
    if (length in 1e-9..2.0) {
        val off = between * (1 / length)
        val sliding = if (turns) (surface(off * -1.0) - other.surface(off)) * 0.5 else null

        push(off, 1 - length / 2, sliding)
        other.push(off * -1.0, 1 - length / 2, sliding?.let { it * -1.0 })
    }
}
