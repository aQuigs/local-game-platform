package com.sqftware.gamenight.games.rebound

import com.sqftware.gamenight.exact.hypot
import com.sqftware.gamenight.exact.pow
import com.sqftware.gamenight.table.Alley
import com.sqftware.gamenight.table.Alley.Companion.BACK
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
import kotlinx.serialization.Serializable

/** How long a tick is, in seconds, and in how many steps it is worked out: enough that no puck rolls through another between two. */
internal const val TICK = 0.066
private const val STEPS = 40
private const val STEP = TICK / STEPS

// In meters a second, and what is left of a speed. A film of the 1971 board played from above (youtube.com/watch?v=vqO4szvcgMc) measures
// the pushes, the slowing, and how a cushion takes a puck: about 50 ms, up to 15 mm deep, and back with some 0.7 of how fast it came at it
// and 0.65 of how fast it went along it. The rest is judgment
/** How much speed a puck loses each second, riding on its steel ball over smooth plastic, and how much more of the speed it has. */
private const val SLOWING = 0.44
private const val DRAGGING = 0.35

/** Of how fast a puck comes at another, once they part, at a wall, the rib or a plate, and of how fast it drops into the pit. */
private const val RINGS = 0.85
private const val GIVES = 0.45
private const val DROPPED = 0.3

/**
 * How hard a cushion's band pulls back a puck that presses into it, in meters a second each second, for how sharply it bends around the puck,
 * and how much harder for how far it is stretched; and how much of how fast the puck goes into it, and along it for how hard it pulls, the
 * rubber takes each second.
 */
private const val TAUT = 130.0
private const val STRETCHY = 40_000.0
private const val DAMPING = 12.5
private const val GRIP = 0.2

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
internal fun pushed(fast: Int) = MEDIUM * pow(fast / MEDIUM_FINGER, EVENER)

/**
 * A wall, the rib or a plate, from one end to the other, so far from which a puck [keeps] its middle: on the side of it to the left where it
 * has one, and on either side of one that [isThin]. One that [isMuffled] has a band in front of it, so is not heard.
 */
private class Edge(
    private val from: Vector,
    to: Vector,
    private val keeps: Double = PUCK,
    private val isThin: Boolean = false,
    val isMuffled: Boolean = false,
) {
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

/**
 * A cushion's rubber band, stretched from one post to the other with the alleys to its left, which a puck may press into as far as the plate
 * behind it, and is pulled back out by as a band is: harder the deeper it is in, and the nearer a post.
 */
private class Band(private val from: Vector, to: Vector) {
    private val span = (to - from).length
    private val along = (to - from).to(1.0)
    private val inward = along.turned(1)

    /** How hard it pulls back a puck whose middle is [at], if that presses it. */
    private fun pull(at: Vector): Double? {
        val off = at - from
        val reach = off dot along
        val deep = PUCK - (off dot inward)
        if (deep <= 0 || reach <= 0 || reach >= span) return null
        val near = hypot(reach, deep)
        val far = hypot(span - reach, deep)

        return (TAUT + STRETCHY * (near + far - span)) * (deep / near + deep / far)
    }

    /** [puck] once it has pulled it back for a step, if it presses it, taking some of how fast it goes into it and along it. */
    fun pressed(puck: Puck): Puck {
        val pull = pull(puck.at) ?: return puck
        val back = puck.speed + inward * ((pull - DAMPING * (puck.speed dot inward)) * STEP)
        val out = inward * (back dot inward)
        val slip = back - out

        return puck.copy(speed = out + slip.to(maxOf(0.0, slip.length - GRIP * pull * STEP)))
    }
}

private val Right = Vector(WIDE / 2, LONG)
private val Tip = Vector(0.0, TIP)
private val Left = Vector(-WIDE / 2, LONG)

private val bands = listOf(Band(Right, Tip), Band(Tip, Left))

/** The posts the bands meet at in the point of the V, either side of it, which a puck stretching both may reach, as in tools/rebound.html. */
private const val POST_X = 0.0065
private const val POST_UP = 0.0023
private const val POST = 0.0055

private val surface = listOf(
    Edge(Vector(WIDE / 2, 0.0), Vector(WIDE / 2, BACK)),
    Edge(Vector(WIDE / 2, BACK), Vector(0.0, BACK + WIDE / 2), isMuffled = true),
    Edge(Vector(0.0, BACK + WIDE / 2), Vector(-WIDE / 2, BACK), isMuffled = true),
    Edge(Vector(-WIDE / 2, BACK), Vector(-WIDE / 2, 0.0)),
    Edge(Vector(-POST_X, TIP + POST_UP), Vector(POST_X, TIP + POST_UP), keeps = PUCK + POST, isThin = true, isMuffled = true),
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
@Serializable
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

/** What a tick of rolling comes to: the pucks, and how often they were heard to hit each other, a wall or the rib, and to drop into the pit. */
internal class Roll(val pucks: List<Puck>, val clacks: Int, val knocks: Int, val drops: Int)

/** These pucks once they have rolled for a tick. */
internal fun List<Puck>.rolled(): Roll {
    val pucks = toMutableList()
    // Each is looked at once, and then while it moves, as one lying still may be shoved into a wall, over the pit or onto another
    val moving = BooleanArray(size) { true }
    var clacks = 0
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

            // Before it rolls, which stops one a band barely presses
            puck = bands.fold(puck) { now, band -> band.pressed(now) }
            puck = puck.rolled(STEP)
            puck.dropped()?.let {
                puck = it
                drops++
            }
            for (edge in if (puck.isDown) pit else surface) {
                val (that, deep) = edge.into(puck.at) ?: continue
                if (!edge.isMuffled && puck.speed dot that >= LOUD) knocks++
                puck = puck.moved(puck.marble.bounced(that, deep, GIVES))
            }
            moving[i] = puck.at != was.at
            pucks[i] = puck
        }
    }

    return Roll(pucks, clacks, knocks, drops)
}
