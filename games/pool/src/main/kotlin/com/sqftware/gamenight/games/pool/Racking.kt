package com.sqftware.gamenight.games.pool

import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Vector
import kotlin.math.sqrt
import kotlin.random.Random

internal const val EIGHT = 8
internal val Solids = 1..7
internal val Stripes = 9..15

/** How far apart balls are left in even a tight rack, in meters, by which no two breaks are alike. */
private const val LOOSE = 0.0001

/** The fifteen in a triangle whose front ball lies on the foot spot: the 8 in the middle, a solid and a stripe in the corners at the back, and the rest as they come. */
internal fun racked(seed: Long): List<Ball> {
    val random = Random(seed)
    val corners = listOf(Solids.random(random), Stripes.random(random)).shuffled(random)
    val rest = ((Solids + Stripes) - corners.toSet()).shuffled(random).iterator()
    val apart = 2 * PoolTable.BALL + LOOSE

    return (0..4).flatMap { row -> (0..row).map { row to it } }.map { (row, place) ->
        val number = when (row to place) {
            2 to 1 -> EIGHT
            4 to 0 -> corners.first()
            4 to 4 -> corners.last()
            else -> rest.next()
        }
        fun loose() = random.nextDouble(-LOOSE / 3, LOOSE / 3)

        Ball(number, Vector((place - row / 2.0) * apart + loose(), PoolTable.FOOT_SPOT + row * apart * sqrt(3.0) / 2 + loose()), turned = Quaternion.strewn(number + random.nextInt(100)))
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
