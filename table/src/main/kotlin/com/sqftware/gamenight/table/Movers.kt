package com.sqftware.gamenight.table

import kotlin.random.Random

/** What nobody waits for a seat to say. */
private val unhurried = setOf(notDone, callTimeOut)

/** Whether [seat], whose this is, can do nothing that the others wait for: only take back that it was done, call a time-out, or where cards are read, say whether it wants to be asked and give something away. */
fun Snapshot.isIdle(seat: Seat?): Boolean = seat != null && seat !in toAct && moves.isNotEmpty() && moves.all(unhurried::contains)

/**
 * Those able to move. Mostly not one that [isIdle]: picked as often as those whom the game waits for, it would keep a hand from ever being dealt, or a
 * round from ending.
 */
fun Match<*>.movers(random: Random): Set<Seat> {
    val idle = able.filterTo(mutableSetOf()) { snapshot(it).isIdle(it) }

    return if (idle.isEmpty() || idle == able || random.nextInt(8) == 0) able else able - idle
}
