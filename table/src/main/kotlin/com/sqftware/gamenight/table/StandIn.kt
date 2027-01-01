package com.sqftware.gamenight.table

import kotlin.random.Random

/** The next move to make for a seat whose player is among those [gone], for nobody who is here to wait on them, or null where the match goes on without one. */
fun Match<*>.standIn(gone: Set<Seat>): Pair<Seat, Move>? {
    if (goesOnward || outcome != null) return null

    gone.forEach { seat -> standIn(seat)?.let { return seat to it } }
    if (!gone.containsAll(toAct)) return null
    val seat = toAct.firstOrNull(able::contains) ?: return null

    return moveFrom(shownTo(seat))?.let { seat to it }
}

/**
 * To say that it is done where it can, or to give up a board of its own, but never the game for everyone. Else any with some sense, unless its time runs out by
 * itself, but none that seats race to make where it has another, as a slap may be wrong.
 */
private fun Match<*>.moveFrom(shown: Snapshot): Move? {
    val ways = EarlyEnd.RESIGNING.run { if (resignsAlone) listOf(imDone, yes, ask) else listOf(imDone, no) }
    ways.firstOrNull { it in shown.moves }?.let { return it }
    if (isTimed && isDeadline) return null

    val unraced = (shown.moves - shown.raced).ifEmpty { shown.moves }

    return shown.copy(moves = unraced).sensibleMove(Random(version))
}
