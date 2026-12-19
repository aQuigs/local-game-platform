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

/** Any move, though few leave at once or take back all they bet, for there to be a game. */
fun Snapshot.mostlyStaying(random: Random): Move = moves.random(random).let { if ((it == cashOut || it == clearBets) && random.nextInt(8) > 0) moves.random(random) else it }

/**
 * Those able to move, but mostly not one that can only take back its bets while the others still bet:
 * picked as often as those who bet, it would keep a hand from ever being dealt.
 */
fun Match<*>.movers(random: Random): Set<Seat> {
    val idle = (able - toAct).filterTo(mutableSetOf()) { snapshot(it).moves == listOf(clearBets) }

    return if (idle.isEmpty() || idle == able || random.nextInt(8) == 0) able else able - idle
}
