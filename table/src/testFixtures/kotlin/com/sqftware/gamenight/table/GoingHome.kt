package com.sqftware.gamenight.table

import kotlin.random.Random

private val Snapshot.isLate get() = version > 300 && (cashOut in moves || buyIn in moves || view.piles.any { it.id == rack })

/** Whether its seat has cashed out for good. */
val Snapshot.hasGoneHome: Boolean get() = isLate && moves == listOf(buyIn)

/** What takes a seat out of a game that lasts until all have cashed out, once it is late: a large stack outlasts any evening. */
fun Snapshot.goingHome(random: Random): Move? {
    val going = moves.filter { it !is Move.Arrange }.takeIf { isLate }.orEmpty()

    return cashOut.takeIf { it in going } ?: going.randomOrNull(random)
}

/** Any move, though few leave at once, for there to be a game. */
fun Snapshot.mostlyStaying(random: Random): Move = moves.random(random).let { if (it == cashOut && random.nextInt(8) > 0) moves.random(random) else it }
