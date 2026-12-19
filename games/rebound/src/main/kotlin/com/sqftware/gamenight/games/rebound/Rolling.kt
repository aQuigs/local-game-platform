package com.sqftware.gamenight.games.rebound

import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Alley.Companion.LONG
import com.sqftware.gamenight.table.Alley.Companion.PIT
import com.sqftware.gamenight.table.Alley.Companion.PUCK
import com.sqftware.gamenight.table.Alley.Companion.RIB
import com.sqftware.gamenight.table.Alley.Companion.TIP
import com.sqftware.gamenight.table.Alley.Companion.WIDE
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.strike
import kotlin.math.pow

/** How long a tick is, in seconds, and in how many steps it is worked out: enough that no puck rolls through another between two. */
internal const val TICK = 0.066
private const val STEPS = 40
private const val STEP = TICK / STEPS

// In meters a second, and what is left of a speed. A film of the 1971 board played from above (youtube.com/watch?v=vqO4szvcgMc) measures
// the pushes, the slowing, and what the two cushions leave of a puck between them, which the rubber's give and grip share as a guess. The rest is judgment
/** How much speed a puck loses each second, riding on its steel ball over smooth plastic, and how much more of the speed it has. */
private const val SLOWING = 0.44
private const val DRAGGING = 0.35

/** Of how fast a puck comes at another, once they part, and of how fast it drops into the pit. */
private const val RINGS = 0.85
private const val DROPPED = 0.3

/** How fast a puck must come at something to be heard. */
private const val LOUD = 0.08

/**
 * A finger that goes so fast sends a puck so fast, and the farther apart fingers are the less apart pushes are, as a hand on a real puck is
 * steadier than a finger on glass. An ordinary flick, a little faster, lands on the 50, in the middle of the lines.
 */
private const val MEDIUM_FINGER = 3_000.0
private const val MEDIUM = 2.0
private const val EVENER = 0.5

/** How fast a finger that went [fast] sends a puck, as a [com.sqftware.gamenight.table.Move.Shoot] has it. */
internal fun pushed(fast: Int) = MEDIUM * (fast / MEDIUM_FINGER).pow(EVENER)

/** What an edge is made of, what is left of how fast a puck comes at it once it parts from it, and of how fast it goes along it, which rubber grips. */
private enum class Stuff(val give: Double, val grip: Double = 1.0) {
    RUBBER(0.75, 0.65),
    PLASTIC(0.45),
}

/**
 * A wall, the rib or a cushion, from one end to the other, so far from which a puck [keeps] its middle: on the side of it to the left where it
 * has one, and on either side of one that [isThin].
 */
private class Edge(private val from: Vector, to: Vector, val stuff: Stuff = Stuff.PLASTIC, private val keeps: Double = PUCK, private val isThin: Boolean = false) {
    private val along = to - from
    private val long = along dot along
    private val inward = Vector(-along.y, along.x).to(1.0)

    /** Which way it is from [at] and how deep [at] is into it, where it is. */
    fun into(at: Vector): Pair<Vector, Double>? {
        val reach = ((at - from) dot along) / long
        val away = at - (from + along * reach.coerceIn(0.0, 1.0))
        // Past an end, it is the end that it touches, from any side
        val out = if (reach in 0.0..1.0 && !isThin) inward else away.to(1.0)
        val deep = keeps - (away dot out)

        return if (deep > 0) out * -1.0 to deep else null
    }
}

private val Right = Vector(WIDE / 2, LONG)
private val Tip = Vector(0.0, TIP)
private val Left = Vector(-WIDE / 2, LONG)

private val surface = listOf(
    Edge(Vector(WIDE / 2, 0.0), Right),
    Edge(Right, Tip, Stuff.RUBBER),
    Edge(Tip, Left, Stuff.RUBBER),
    Edge(Left, Vector(-WIDE / 2, 0.0)),
    Edge(Vector(0.0, 0.0), Vector(WIDE / 2, 0.0)),
    Edge(Vector(0.0, 0.0), Vector(0.0, LONG), keeps = RIB + PUCK, isThin = true),
)

private val pit = listOf(
    Edge(Vector(-RIB, PIT), Vector(-WIDE / 2, PIT)),
    Edge(Vector(-WIDE / 2, PIT), Vector(-WIDE / 2, 0.0)),
    Edge(Vector(-WIDE / 2, 0.0), Vector(-RIB, 0.0)),
    Edge(Vector(-RIB, 0.0), Vector(-RIB, PIT)),
)

/** A puck of [dye] played by [by], where it is and how fast it rolls, in meters across from the rib and along from the near wall, and meters a second. One that [isDown] is in the pit. */
data class Puck(val dye: Dye, val by: Seat, val at: Vector, val speed: Vector = Vector.NONE, val isDown: Boolean = false) {
    val isRolling: Boolean get() = speed != Vector.NONE

    internal val marble get() = Marble(at, speed)

    internal fun moved(to: Marble) = copy(at = to.at, speed = to.roll)

    internal fun rolled(time: Double): Puck {
        val fast = speed.length
        val left = fast - (SLOWING + DRAGGING * fast) * time

        return copy(at = at + speed * time, speed = if (left > 0) speed * (left / fast) else Vector.NONE)
    }

    /** Into the pit, if its middle has gone over the edge of it. */
    internal fun dropped(): Puck? = takeIf { !isDown && Alley.isInPit(at) }?.copy(at = Vector(at.x, minOf(at.y, PIT - PUCK)), speed = speed * DROPPED, isDown = true)
}

/** What a tick of rolling comes to: the pucks, and how often they were heard to hit each other, a cushion, a wall or the rib, and to drop into the pit. */
internal class Roll(val pucks: List<Puck>, val clacks: Int, val bumps: Int, val knocks: Int, val drops: Int)

/** These pucks once they have rolled for a tick. */
internal fun List<Puck>.rolled(): Roll {
    val pucks = toMutableList()
    // Each is looked at once, and then while it moves, as one lying still may be shoved into a wall, over the pit or onto another
    val moving = BooleanArray(size) { true }
    var clacks = 0
    var bumps = 0
    var knocks = 0
    var drops = 0

    repeat(STEPS) {
        val marbles = pucks.mapTo(mutableListOf()) { it.marble }
        for (n in pucks.indices) {
            for (m in 0 until n) {
                if (pucks[n].isDown == pucks[m].isDown && (moving[n] || moving[m]) && marbles.strike(n, m, 2 * PUCK, RINGS) >= LOUD) clacks++
            }
        }
        for (i in pucks.indices) {
            val was = pucks[i]
            var puck = was.moved(marbles[i])
            if (!moving[i] && !puck.isRolling && puck.at == was.at) continue

            puck = puck.rolled(STEP)
            puck.dropped()?.let {
                puck = it
                drops++
            }
            for (edge in if (puck.isDown) pit else surface) {
                val (that, deep) = edge.into(puck.at) ?: continue
                val coming = puck.speed dot that
                if (coming >= LOUD) if (edge.stuff == Stuff.RUBBER) bumps++ else knocks++
                if (coming > 0) puck = puck.copy(speed = that * coming + (puck.speed - that * coming) * edge.stuff.grip)
                puck = puck.moved(puck.marble.bounced(that, deep, edge.stuff.give))
            }
            moving[i] = puck.at != was.at
            pucks[i] = puck
        }
    }

    return Roll(pucks, clacks, bumps, knocks, drops)
}
