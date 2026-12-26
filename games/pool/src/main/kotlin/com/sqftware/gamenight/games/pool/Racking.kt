package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Vector
import kotlin.random.Random

/** How far apart balls are left in even a tight rack, in meters, by which no two breaks are alike. */
private const val LOOSE = 0.0001

/** How far apart the balls of a row are, and how far each row is behind the one before it. */
private const val BESIDE = 2 * PoolTable.BALL + LOOSE
internal const val BEHIND = BESIDE * 0.8660254037844386

/** The balls of these numbers racked tightly, row by row from the front ball, which lies so far up the table, with so many in each of the [rows]. */
internal fun List<Int>.racked(rows: Iterable<Int>, front: Double, random: Random): List<Ball> {
    val numbers = iterator()
    fun loose() = random.nextDouble(-LOOSE / 3, LOOSE / 3)

    return rows.flatMapIndexed { row, wide ->
        List(wide) { place ->
            val number = numbers.next()

            Ball(number, Vector((place - (wide - 1) / 2.0) * BESIDE + loose(), front + row * BEHIND + loose()), turned = Quaternion.strewn(number + random.nextInt(100)))
        }
    }
}

/** With that ball on the foot spot, or as near to it as there is room for it on the line from there to the foot of the table, or else on that up from there. */
internal fun List<Ball>.withSpotted(number: Int): List<Ball> {
    val behind = generateSequence(PoolTable.FOOT_SPOT) { it + SPOTTED }.takeWhile { it < PoolTable.LONG / 2 - PoolTable.BALL }
    val before = generateSequence(PoolTable.FOOT_SPOT) { it - SPOTTED }
    val at = (behind + before).map { Vector(0.0, it) }.first { place -> all { (it.at - place).length > 2 * PoolTable.BALL } }

    return this + Ball(number, at)
}

private const val SPOTTED = 0.0005
