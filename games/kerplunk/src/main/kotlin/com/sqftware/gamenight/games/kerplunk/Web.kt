package com.sqftware.gamenight.games.kerplunk

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.Stick.Hole
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Vector3
import kotlin.math.abs
import kotlin.random.Random

internal const val STICKS = 30

/** How many columns a stick comes out from right across at most, which leaves no room for a marble beside them all. */
private const val ASIDE = 9

/** How far sticks are from touching, between their middles. */
private const val CLEAR = 2 * Stick.THICK + 0.02

/** How many others are tried in place of a stick, and how often it is gone over them all, since to look for a web with no two that brush could take seconds. */
private const val TRIES = 50
private const val ROUNDS = 50

/** Sticks that cross every which way, as many to each side, clear of each other but for a few that may brush. */
internal fun web(random: Random): List<Stick> {
    val sticks = MutableList(STICKS) { stick(random, it) }

    repeat(ROUNDS) {
        for (index in sticks.indices) {
            val others = (sticks - sticks[index]).map { it.rod }
            fun room(stick: Stick) = stick.rod.let { rod -> others.minOf { it.apartFrom(rod) } }
            var most = room(sticks[index])

            for (attempt in 1..TRIES) {
                if (most > CLEAR) break

                val other = stick(random, index)
                val room = room(other)
                if (room > most) {
                    sticks[index] = other
                    most = room
                }
            }
        }
    }

    return sticks
}

/** One that lies a little further around than the one before. */
private fun stick(random: Random, index: Int): Stick {
    val aside = random.nextInt(-ASIDE, ASIDE + 1)
    val column = index * Stick.COLUMNS / STICKS - aside / 2

    fun hole(column: Int) = Hole(column.mod(Stick.COLUMNS), random.nextInt(Stick.ROWS))

    return Stick(hole(column), hole(column + Stick.COLUMNS / 2 + aside), if (index % 2 == 0) Dye.RED else Dye.YELLOW)
}

/** How much higher a marble is on those that lie on the floor of a tray. */
private const val HIGHER = 1.7

/** The rows of a layer and of the one over the gap between them: how far out each is, and how many the walls of the tray leave room for. */
private val rows = listOf(listOf(7.1 to 4, 9.05 to 5), listOf(8.0 to 4))

/** Where each marble of a tray at the first side lies. */
private val spots = (0..4).flatMap { layer ->
    rows[layer % 2].flatMap { (far, many) ->
        List(many) {
            val aside = (it - (many - 1) / 2.0) * 2.05 / far

            Vector3(sin(aside) * far, -cos(aside) * far, Tube.FLOOR + layer * HIGHER)
        }
    }.sortedBy { abs(it.x) }
}

/** The place of a marble in the tray at a side, of which the others are clockwise from the first. */
internal fun spot(side: Int, index: Int): Vector3 = (0 until side).fold(spots[index]) { at, _ -> Vector3(at.y, -at.x, at.z) }
