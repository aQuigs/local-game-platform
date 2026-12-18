package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Vector
import kotlin.math.abs
import kotlin.random.Random

/** How far out a head is at each step of a chomp: at rest, up over the marbles, all the way out, slapped down there, and on its way home. */
private val REACH = listOf(0, 50, 100, 100, 50)

/** Where it slaps down, from the middle of the pond, and how far to either side it eats. */
private val BITE = 45.0..185.0
private const val HALF_MOUTH = 45.0
private val middle = Vector(0.0, 115.0)

/** How far a tick what it hits rolls on, and at most how far each way all the rest do as it hits the pond. */
private const val KNOCK = 26.0
private const val SHAKE = 6.0

/** One at one of the four sides, clockwise from the bottom, so many steps into a chomp, with the marbles in its mouth and those it has eaten. */
data class Hippo(val side: Int, val step: Int = 0, val mouth: List<Int> = emptyList(), val tray: List<Int> = emptyList()) {
    val isOut get() = step > 0
    val isUp get() = step in 1..2
    val slaps get() = step == 3
    val reach get() = REACH[step]

    fun next() = if (step == REACH.lastIndex) Hippo(side, tray = tray + mouth) else if (isOut) copy(step = step + 1) else this

    fun bites(marble: Marble) = marble.at.turned(-side).run { abs(x) <= HALF_MOUTH && y in BITE }

    /** [marble] as this slaps down beside it, perhaps on the edge of it. */
    fun shaken(marble: Marble, random: Random): Marble {
        val at = marble.at.turned(-side)
        val isHit = abs(at.x) < HALF_MOUTH + 2 * RADIUS && at.y in BITE.start - 2 * RADIUS..BITE.endInclusive + 2 * RADIUS

        return marble.pushed(random.push(SHAKE) + if (isHit) (at - middle).to(KNOCK).turned(side) else Vector.NONE)
    }

    /** Where it would eat a marble that rests in front of its nose. */
    val bait get() = Vector(0.0, 80.0).turned(side)

    /** Where each marble is that it has eaten: in its mouth, or in two rows to the right of it and then over those. */
    val eaten get() = mouth.map { it to Vector(0.0, NOSE - reach + HALF_MOUTH).turned(side) } +
        tray.mapIndexed { index, marble -> marble to Vector(170.0 + index % 5 * 41 + index / 10 * 20, 356.0 + index / 5 % 2 * 37 + index / 10 * 18).turned(side) }
}
