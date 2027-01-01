package com.sqftware.gamenight.table

import kotlin.random.Random

internal val Snapshot.isLate get() = version > 300 && (cashOut in moves || buyIn in moves || view.piles.any { it.id == rack })

/** Whether its seat has cashed out for good. */
val Snapshot.hasGoneHome: Boolean get() = isLate && moves == listOf(buyIn)

/** What takes a seat out of a game that lasts until all have cashed out, once it is late: a large stack outlasts any evening. */
fun Snapshot.goingHome(random: Random): Move? {
    val going = moves.filter { it !is Move.Arrange }.takeIf { isLate }.orEmpty()

    return cashOut.takeIf { it in going } ?: going.randomOrNull(random)
}

/** Any move, though few leave at once or take back all they bet, for there to be a game. */
fun Snapshot.mostlyStaying(random: Random): Move = moves.random(random).let { if ((it == cashOut || it == clearBets) && random.nextInt(8) > 0) moves.random(random) else it }

/** What nobody waits for a seat to say. */
private val unhurried = setOf(clearBets, notDone, callTimeOut)

/** Whether [seat], whose this is, can do nothing that the others wait for: only take back its bets or that it was done, call a time-out, say what it likes, or where cards are read, say whether it wants to be asked and give something away. */
fun Snapshot.isIdle(seat: Seat?): Boolean = seat != null && seat !in toAct && moves.isNotEmpty() && (view.isRead || moves.all { it in unhurried || it is Move.Like })

/**
 * Those able to move, but for whoever [hasGoneHome], since at a large table someone would always be buying back in. Mostly not one that [isIdle] either:
 * picked as often as those whom the game waits for, it would keep a hand from ever being dealt, or a round from ending.
 */
fun Match<*>.movers(random: Random): Set<Seat> {
    val staying = able.filterNotTo(mutableSetOf()) { snapshot(it).hasGoneHome }.ifEmpty { able }
    val idle = staying.filterTo(mutableSetOf()) { snapshot(it).isIdle(it) }

    return if (idle.isEmpty() || idle == staying || random.nextInt(8) == 0) staying else staying - idle
}
