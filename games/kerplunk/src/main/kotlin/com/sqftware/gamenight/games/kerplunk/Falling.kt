package com.sqftware.gamenight.games.kerplunk

import com.sqftware.gamenight.table.Stick
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** How many steps a tick is worked out in, and how long each is, in seconds. */
private const val STEPS = 16
private const val STEP = 1 / 240.0

/** Far less than real for marbles this small, for them to be seen on their way. */
private const val GRAVITY = 300.0
private const val GRIP = 0.35
private const val DRAG = 0.995
private const val ROUNDS = 6

/** A marble that gets no further than this in a tick stays where it is, or those at rest would creep until they fell in someone's turn. */
private const val STILL = 0.02

/** How much faster or slower a marble is at once, in radii a second, for what it hit to be heard. */
private const val HARD = 12

/** Below this no stick is in the way. */
private const val THROUGH = -1.5

/** In a marble's radii: to the right, away, and up from where the holes of the tube start. */
data class Point(val x: Double, val y: Double, val z: Double) {
    val length get() = sqrt(this dot this)

    infix fun dot(other: Point) = x * other.x + y * other.y + z * other.z

    operator fun plus(other: Point) = Point(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Point) = this + other * -1.0

    operator fun times(by: Double) = Point(x * by, y * by, z * by)

    companion object {
        val NONE = Point(0.0, 0.0, 0.0)
    }
}

/** A stick as a line through its [middle] along [way], which starts [from] so far along that and has no end near the tube. */
internal class Rod(val middle: Point, val way: Point, val from: Double) {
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
    val (start, end) = listOf(from, to).map { Point(it.x, it.y, it.z) }
    val across = end - start

    return Rod((start + end) * 0.5, across * (1 / across.length), out / 100.0 - Stick.HALF)
}

/** A marble on its way through the tube, or at rest in it. */
private class Body(var at: Point, var speed: Point) {
    private var was = at

    fun fall() {
        was = at
        speed += Point(0.0, 0.0, -GRAVITY * STEP)
        at += speed * STEP
    }

    /** Out of what is [deep] in its way, the way that leads [off] it, which also holds it back along that. */
    fun push(off: Point, deep: Double) {
        at += off * deep

        val moved = at - was
        val along = moved - off * (moved dot off)
        val far = along.length
        if (far > 0) at -= along * minOf(1.0, GRIP * deep / far)
    }

    /** Whether it has hit something hard. */
    fun land(): Boolean {
        val fell = speed
        speed = (at - was) * (DRAG / STEP)

        return (speed - fell).length > HARD
    }
}

/** The [marbles] a tick later, and how many milliseconds of it had passed each time that one hit something hard. */
internal class Fall(val marbles: List<Marble>, val hits: List<Int>)

/** These marbles a tick later, of which only those in the tube move. */
internal fun List<Marble>.fallen(sticks: List<Stick>): Fall {
    val all = map { marble -> Body(marble.at, marble.speed).takeIf { marble.isLoose } }
    val bodies = all.filterNotNull()
    val rods = sticks.map { it.rod }

    val hits = (0 until STEPS).filter {
        bodies.forEach { it.fall() }
        repeat(ROUNDS) {
            for (body in bodies) body.heldBy(rods)
            for (i in bodies.indices) for (j in 0 until i) bodies[i].apartFrom(bodies[j])
        }
        // Every one of them is to land, however many have been heard
        bodies.map { it.land() }.any { it }
    }

    val marbles = zip(all) { marble, body ->
        when {
            body == null -> marble
            (body.at - marble.at).length < STILL -> marble.copy(speed = Point.NONE)
            else -> marble.copy(at = body.at, speed = body.speed)
        }
    }

    return Fall(marbles, hits.map { (it * STEP * 1_000).toInt() })
}

private fun Body.heldBy(rods: List<Rod>) {
    val far = hypot(at.x, at.y)
    val deep = far - (Stick.RADIUS - 1)
    if (deep > 0) push(Point(-at.x / far, -at.y / far, 0.0), deep)
    if (at.z < THROUGH) return

    for (rod in rods) {
        if (abs(at.z - rod.middle.z) > rod.tall) continue

        val from = at - rod.middle
        val off = from - rod.way * maxOf(from dot rod.way, rod.from)
        val length = off.length

        if (length in 1e-9..1 + Stick.THICK) push(off * (1 / length), 1 + Stick.THICK - length)
    }
}

private fun Body.apartFrom(other: Body) {
    if (abs(at.z - other.at.z) >= 2) return

    val between = at - other.at
    val length = between.length
    if (length in 1e-9..2.0) {
        val off = between * (1 / length)

        push(off, 1 - length / 2)
        other.push(off * -1.0, 1 - length / 2)
    }
}
