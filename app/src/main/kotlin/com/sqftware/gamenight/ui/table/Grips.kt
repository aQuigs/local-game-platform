package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat

/** Where the dots of a mat are drawn: the one a point is on, and whether a finger at a point is still on a dot, which takes a little more. */
internal interface Dots {
    fun under(at: Offset): Int?

    fun isOn(at: Offset, spot: Int): Boolean
}

/**
 * Which finger of which seat each pointer on a [Mat] is, as fingers come down on its dots and leave them, and the moves that makes, for the seats that
 * play [here]. A pointer becomes the finger called of the one of them that has yet to land it once it rests on a dot where that finger may go, if it came
 * down since the arrow was spun, or was that finger already. One that slides further than [slop], maybe over other such dots on its way, rests once it has
 * stopped for [STOP] milliseconds. Any other pointer is a thumb, a knuckle or the other hand, and counts for nothing. A held finger whose pointer has gone
 * has let go, but one that never had one here, as after a resume, or whose pointer went with others in one event, as when the system takes them all, has
 * [GRACE] milliseconds to be put back on its dot first. So has every finger once a game that held goes on, since nobody need hold on meanwhile.
 *
 * What it makes it makes again whenever what can be made changes while the mat does not show it, as a move made twice on one snapshot is dropped as stale.
 */
internal class Grips(private val pile: PileId, private val here: Set<Seat>, private val dots: Dots, private val slop: Float) {
    private class Pointer(val since: Long, var at: Offset, var finger: Fingertip? = null) {
        var slidTo = at
        var restsFrom = since
    }

    private val pointers = mutableMapOf<Long, Pointer>()
    private val known = mutableSetOf<Fingertip>()
    private val grace = mutableMapOf<Fingertip, Long>()
    private var spun: Pair<Int, Long>? = null
    private var sentFor: Map<Seat, List<Move>>? = null
    private val sent = mutableSetOf<Pair<Seat, Move>>()
    private var landsAt: Long? = null
    private var triedAt: Int? = null

    /** When to ask for [moves] again though no finger moves: as the first given time to come back runs out of it, or one that slid has stopped. */
    val due: Long? get() = listOfNotNull(grace.values.minOrNull(), landsAt).minOrNull()

    /** The dot that the finger called was last put on here, though that of a seat elsewhere has it, maybe only just. */
    var taken: Int? = null
        private set

    fun down(id: Long, at: Offset, now: Long) {
        pointers[id] = Pointer(now, at)
    }

    fun moved(id: Long, at: Offset, now: Long) {
        val pointer = pointers[id] ?: return

        pointer.at = at
        if ((at - pointer.slidTo).getDistance() > slop) {
            pointer.slidTo = at
            pointer.restsFrom = now + STOP
        }
    }

    fun up(ids: Collection<Long>, now: Long) {
        val fingers = ids.mapNotNull { pointers.remove(it)?.finger }
        // The system lets go of every pointer at once, where a player lets go of one finger at a time
        if (ids.size > 1) fingers.forEach { grace[it] = now + GRACE }
    }

    /**
     * What each seat makes now of [mat] after so many [spins], as its host last said it is, where [live] are the moves each seat can make this moment:
     * none while the game [isHolding].
     */
    fun moves(mat: Mat, spins: Int, live: Map<Seat, List<Move>>, now: Long, isHolding: Boolean = false): List<Pair<Seat, Move>> {
        if (live != sentFor) {
            sentFor = live
            sent.clear()
        }
        // A finger may come down as the arrow turns
        if (spins != spun?.first) {
            spun = spins to now
            triedAt = null
        }
        val spunAt = checkNotNull(spun).second

        if (isHolding) {
            known.clear()
            grace.clear()
            landsAt = null
            pointers.values.forEach { it.finger = null }
            return emptyList()
        }

        val made = mutableListOf<Pair<Seat, Move>>()
        fun make(seat: Seat, move: Move) {
            if (move in live[seat].orEmpty() && sent.add(seat to move)) made += seat to move
        }
        fun pointerOf(finger: Fingertip) = pointers.values.firstOrNull { it.finger == finger }

        val held = mat.held.withIndex().mapNotNull { (spot, finger) -> finger?.takeIf { it.seat in here }?.let { it to spot } }.toMap()
        for ((finger, spot) in held) {
            if (known.add(finger) && pointerOf(finger) == null) grace[finger] = now + GRACE
            if (finger in grace) pointers.values.firstOrNull { it.finger == null && dots.isOn(it.at, spot) }?.finger = finger
        }
        grace.entries.removeAll { (finger, until) -> until <= now || finger !in held || pointerOf(finger) != null }

        val called = mat.called.firstOrNull { it.seat in here }
        val free = live[called?.seat].orEmpty().filterIsInstance<Move.Touch>().filter { it.isDown && it.pile == pile }.map { it.spot }
        fun isTaken(spot: Int) = mat.held[spot]?.let { it.seat !in here } == true
        fun onto(at: Offset) = dots.under(at)?.takeIf { it in free || free.isNotEmpty() && Mat.colorOf(it) == mat.call.dye && isTaken(it) }

        // A called finger still down counts only by sliding to where it may go, and a new pointer only while it is not down
        val putting = called?.let(::pointerOf) ?: pointers.values.filter { it.finger == null && it.since >= spunAt && onto(it.at) != null }.run { firstOrNull { onto(it.at) in free } ?: firstOrNull() }
        landsAt = null
        putting?.let { onto(it.at) }?.let { spot ->
            if (putting.restsFrom > now) {
                landsAt = putting.restsFrom
            } else {
                triedAt = spot
                if (called != null && spot in free) {
                    putting.finger = called
                    make(called.seat, Move.Touch(pile, spot))
                }
            }
        }
        taken = triedAt?.takeIf { called != null && isTaken(it) }

        for ((finger, spot) in held) {
            val pointer = pointerOf(finger)
            if (finger != called && finger !in grace && (pointer == null || !dots.isOn(pointer.at, spot))) make(finger.seat, Move.Touch(pile, spot, isDown = false))
        }

        return made
    }

    companion object {
        const val GRACE = 3_000L
        const val STOP = 200L
    }
}
