package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Round
import com.sqftware.gamenight.table.Vector3
import java.lang.StrictMath.cos
import java.lang.StrictMath.sin
import kotlin.math.abs
import kotlin.math.sqrt

// In centimeters, grams and seconds. Its sines are StrictMath's, which are the same to the last digit on every device, as kotlin.math's need not be

internal const val GRAVITY = 981.0

/** How long a step is: enough of them that no marble moves half a millimeter in one. */
internal const val STEP = 1.0 / 1200

/** The steel marbles of the set, 5/8 inch across. */
internal const val RADIUS = 0.8
internal const val MARBLE = 16.7

/** How much faster a solid ball rolls down a slope than it would turn in place: 5/7 of what it would slide. */
internal const val ROLLS = 5.0 / 7

/** How much of its speed steel keeps as it bounces off molded plastic, how fast it must come to bounce at all, its friction, and what rolling costs it there and on the cloth of a table. */
private const val BOUNCE = 0.3
private const val SETTLES = 12.0
private const val GRIP = 0.25
private const val RESISTANCE = 0.012
private const val CLOTH = 0.12

/** How much of the way out of what it is pressed into a marble goes in one step. */
private const val EASED = 0.6

/** A place on the board: so far from its left edge, up from it, and from its far edge toward whoever turns the crank. */
internal fun at(right: Double, up: Double, near: Double) = Vector3(right, -near, up)

/** Which way is out of something that a marble presses into, how deep it is in it, and how much that slows its rolling. */
internal class Touch(val out: Vector3, val deep: Double, val slows: Double = RESISTANCE)

/** Something for a marble to roll on. */
internal fun interface Surface {
    /** All that a marble with its middle [at] a place touches of it. */
    fun touches(at: Vector3): List<Touch>
}

private val ball = Round(RADIUS)

internal data class Marble(val at: Vector3, val going: Vector3, val spinning: Vector3 = Vector3.NONE) {
    /** After one step under its own weight, in which it bounces off, rubs against and rolls on whatever it touches. */
    fun rolled(on: List<Surface>): Marble {
        var at = at
        var going = going + Vector3(0.0, 0.0, -GRAVITY * STEP)
        var spinning = spinning

        for (touch in on.flatMap { it.touches(at) }) {
            at += touch.out * (touch.deep * EASED)
            val into = -(going dot touch.out)
            if (into <= 0) continue

            val push = into * if (into > SETTLES) 1 + BOUNCE else 1.0
            going += touch.out * push

            // Where it touches, it slips until friction has it rolling
            val toward = touch.out * -1.0
            val spun = ball.spunBy(toward, ball.surface(toward, going, spinning), GRIP * push)
            going += ball.spedBy(toward, spun)
            spinning += spun

            val slowed = touch.slows * push * INERTIA / RADIUS
            spinning = if (spinning.length > slowed) spinning * (1 - slowed / spinning.length) else Vector3.NONE
        }

        return Marble(at + going * STEP, going, spinning)
    }

    private companion object {
        /** One over the 2/5 of a solid ball's moment of inertia. */
        const val INERTIA = 2.5
    }
}

/** A box, with its middle at a place, half as long as [half] along each of its [axes]. */
private class Slab(private val middle: Vector3, private val half: List<Double>, private val axes: List<Vector3>) : Surface {
    private val reach = sqrt(half.sumOf { it * it }) + RADIUS

    override fun touches(at: Vector3): List<Touch> {
        val off = at - middle
        if (off dot off > reach * reach) return emptyList()

        val beyond = axes.indices.map { axis -> (off dot axes[axis]).let { it - it.coerceIn(-half[axis], half[axis]) } }
        val out = axes[0] * beyond[0] + axes[1] * beyond[1] + axes[2] * beyond[2]

        return if (out.length > 0 && out.length < RADIUS) listOf(Touch(out * (1 / out.length), RADIUS - out.length)) else emptyList()
    }
}

/** How thick the board is, with its top at 0, and how long each of its sides. */
internal const val THICK = 0.55
internal const val BOARD_WIDE = 50.0

/** The board itself, and the table that it lies on. */
internal val ground: List<Surface> = listOf(
    Slab(at(BOARD_WIDE / 2, -THICK / 2, BOARD_WIDE / 2), listOf(BOARD_WIDE / 2, BOARD_WIDE / 2, THICK / 2), listOf(Vector3(1.0, 0.0, 0.0), Vector3(0.0, 1.0, 0.0), Vector3(0.0, 0.0, 1.0))),
    Surface { at -> if (at.z < RADIUS - THICK) listOf(Touch(Vector3(0.0, 0.0, 1.0), RADIUS - THICK - at.z, CLOTH)) else emptyList() },
)

/** How steeply each step falls to one side, by turns, and to the next, in radians, so that a marble crosses all of each before it drops to the one below. */
private const val ASIDE = 0.1
private const val ONWARD = 0.16

/** The six steps, each with a lip that leads the marble to its low end and a wall there. A knock that has them [slump] lies them so much flatter. */
internal fun stairs(slump: Double = 0.0): List<Surface> = (0 until 6).flatMap { step ->
    val way = if (step % 2 == 0) -1 else 1
    val top = at(10.8 + step * 0.3, 9.5 - step * 0.86, 31.1 - step * 2.15)

    val (roll, pitch) = way * ASIDE to ONWARD - slump
    val right = Vector3(cos(roll), 0.0, -sin(roll))
    val away = Vector3(-sin(roll) * sin(pitch), cos(pitch), -cos(roll) * sin(pitch))
    val up = right cross away
    fun part(x: Double, y: Double, z: Double, halfX: Double, halfY: Double, halfZ: Double) =
        Slab(top + right * x + away * y + up * z, listOf(halfX, halfY, halfZ), listOf(right, away, up))

    listOf(
        part(0.0, 0.0, -0.85, 3.45, 1.25, 0.85),
        part(-way * 1.1, 1.15, 0.2, 2.35, 0.15, 0.35),
        part(way * 3.35, 0.0, 0.2, 0.15, 1.15, 0.4),
    )
}

/** The rain gutter: a round trough along a line that winds down from the stairs to the foot of the helping hand's rod. */
internal object Gutter : Surface {
    private const val TROUGH = 1.2

    /** How far over the line the middle of its round is, and where its rims are, aside and up from the line. */
    private const val LIFT = 0.78
    private const val RIM_ASIDE = 1.25
    private const val RIM_UP = 0.95

    private val turns = listOf(
        at(14.2, 4.1, 18.2), at(15.3, 3.95, 16.2), at(17.4, 3.8, 14.7), at(19.5, 3.6, 15.9), at(19.5, 3.35, 18.6), at(18.4, 3.1, 21.4), at(18.6, 2.9, 24.0),
        at(20.6, 2.7, 25.7), at(23.0, 2.5, 25.0), at(25.2, 2.35, 23.4), at(27.6, 2.2, 22.6), at(30.4, 2.05, 23.0), at(33.0, 1.9, 24.5), at(35.2, 1.75, 26.3),
    )

    /** The turns with four points more between each two, on a curve through all of them. */
    private val line = (listOf(turns[0] * 2.0 - turns[1]) + turns + (turns.last() * 2.0 - turns[turns.size - 2])).windowed(4).flatMap { (before, from, to, after) ->
        (0 until 5).map { it / 5.0 }.map { t ->
            (from * 2.0 + (to - before) * t + (before * 2.0 - from * 5.0 + to * 4.0 - after) * (t * t) + (from * 3.0 - before - to * 3.0 + after) * (t * t * t)) * 0.5
        }
    } + turns.last()

    /** From each point of the line to the next. */
    private val ways = line.zipWithNext { from, to -> to - from }

    override fun touches(at: Vector3): List<Touch> {
        if (at.z > 7 || at.x < 12) return emptyList()

        // As a marble rolls, nearly all the time goes into this, so it makes nothing
        var from = 0
        var nearest = Double.MAX_VALUE
        for (piece in ways.indices) {
            val far = apart(piece, at)
            if (far < nearest) {
                nearest = far
                from = piece
            }
        }
        val along = along(from, at)
        if (from == 0 && along < -0.2 || from == line.size - 2 && along > 1.05) return emptyList()

        // Square to the way it runs, which goes down, so that a marble feels its slope
        val way = ways[from]
        val side = Vector3(way.y, -way.x, 0.0).let { it * (1 / it.length) }
        val up = (side cross way).let { it * (1 / it.length) }
        val off = at - (line[from] + way * along.coerceIn(0.0, 1.0))
        val (aside, high) = (off dot side) to (off dot up)
        fun out(aside: Double, high: Double, deep: Double) = Touch((side * aside + up * high).let { it * (1 / it.length) }, deep)

        val far = sqrt(aside * aside + (high - LIFT) * (high - LIFT))
        val isUnderRim = (high - LIFT) * TROUGH < (RIM_UP - LIFT) * far
        if (isUnderRim && far > TROUGH - RADIUS && far < TROUGH + 0.3) return listOf(out(-aside, LIFT - high, far - (TROUGH - RADIUS)))

        return listOf(-RIM_ASIDE, RIM_ASIDE).mapNotNull { rim ->
            val apart = sqrt((aside - rim) * (aside - rim) + (high - RIM_UP) * (high - RIM_UP))
            if (apart < RADIUS) out(aside - rim, high - RIM_UP, RADIUS - apart) else null
        }
    }

    /** How far along the piece of the line that starts at a point a place is, seen from above, which may be before or past it. */
    private fun along(from: Int, at: Vector3): Double {
        val start = line[from]
        val way = ways[from]

        return ((at.x - start.x) * way.x + (at.y - start.y) * way.y) / (way.x * way.x + way.y * way.y)
    }

    /** How far from that piece it is, seen from above, squared. */
    private fun apart(from: Int, at: Vector3): Double {
        val along = along(from, at).coerceIn(0.0, 1.0)
        val right = at.x - (line[from].x + ways[from].x * along)
        val away = at.y - (line[from].y + ways[from].y * along)

        return right * right + away * away
    }
}
