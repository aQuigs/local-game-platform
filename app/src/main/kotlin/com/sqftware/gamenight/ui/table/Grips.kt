package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat

/** Where the dots of a mat are drawn: the one a point is on, and whether a finger at a point is still on a dot, which takes a little more. */
internal interface Dots {
    fun under(at: Offset): Int?

    fun isOn(at: Offset, spot: Int): Boolean
}

/**
 * Which finger of which seat each pointer on a [Mat] is, as fingers come down on its dots and leave them, and the moves that makes, where
 * every seat plays on this phone. A pointer becomes the called finger of the seat whose turn it is once it rests on a dot where that finger may
 * go, if it came down since the call was offered, or was that finger already and has slid there. Any other pointer is a thumb, a knuckle or the
 * other hand, and counts for nothing. A held finger whose pointer has gone has let go, but one that never had one here, as after a resume, or
 * whose pointer went with others in one event, as when the system takes them all, has [GRACE] milliseconds to be put back on its dot first.
 *
 * What it makes it makes again for each new mat while the mat does not show it, as a move made twice on one snapshot is dropped as stale.
 */
internal class Grips(private val pile: PileId, private val dots: Dots) {
    private class Pointer(val since: Long, var at: Offset, var finger: Fingertip? = null)

    private val pointers = mutableMapOf<Long, Pointer>()
    private val known = mutableSetOf<Fingertip>()
    private val grace = mutableMapOf<Fingertip, Long>()
    private var offeredAt: Long? = null
    private var sentFor: Mat? = null
    private val sent = mutableSetOf<Pair<Seat, Move>>()

    fun down(id: Long, at: Offset, now: Long) {
        pointers[id] = Pointer(now, at)
    }

    fun moved(id: Long, at: Offset) {
        pointers[id]?.at = at
    }

    fun up(ids: Collection<Long>, now: Long) {
        val fingers = ids.mapNotNull { pointers.remove(it)?.finger }
        // The system lets go of every pointer at once, where a player lets go of one finger at a time
        if (fingers.size > 1) fingers.forEach { grace[it] = now + GRACE }
    }

    /** What each seat makes now of [mat], as its host last said it is, where [offered] are the moves each seat has and [live] those it can make this moment. */
    fun moves(mat: Mat, offered: Map<Seat, List<Move>>, live: Map<Seat, List<Move>>, now: Long): List<Pair<Seat, Move>> {
        if (mat !== sentFor) {
            sentFor = mat
            sent.clear()
        }

        fun Map<Seat, List<Move>>.touches(seat: Seat) = get(seat).orEmpty().filterIsInstance<Move.Touch>().filter { it.pile == pile }
        val puts = live.touches(mat.turn).filter { it.isDown }.map { it.spot }.toSet()
        offeredAt = if (offered.touches(mat.turn).none { it.isDown }) null else offeredAt ?: now

        val made = mutableListOf<Pair<Seat, Move>>()
        fun make(seat: Seat, move: Move.Touch) {
            if (move in live.touches(seat) && sent.add(seat to move)) made += seat to move
        }

        val held = mat.held.withIndex().mapNotNull { (spot, finger) -> finger?.let { it to spot } }.toMap()
        for ((finger, spot) in held) {
            if (finger !in known && pointers.values.none { it.finger == finger }) grace[finger] = now + GRACE
            known += finger
            if (finger in grace) pointers.values.firstOrNull { it.finger == null && dots.isOn(it.at, spot) }?.let { it.finger = finger }
        }
        grace.entries.removeAll { (finger, until) -> until <= now || finger !in held || pointers.values.any { it.finger == finger } }

        val called = Fingertip(mat.turn, mat.call.finger).takeIf { offeredAt != null }
        if (called != null) {
            // A called finger still down counts only by sliding to where it may go, and a new pointer only while it is not down
            val putting = pointers.values.firstOrNull { it.finger == called }
                ?: pointers.values.firstOrNull { it.finger == null && it.since >= checkNotNull(offeredAt) && dots.under(it.at) in puts }
            val onto = putting?.let { dots.under(it.at) }?.takeIf { it in puts }
            if (putting != null && onto != null) {
                putting.finger = called
                make(mat.turn, Move.Touch(pile, onto))
            }
        }

        for ((finger, spot) in held) {
            val pointer = pointers.values.firstOrNull { it.finger == finger }
            if (finger != called && finger !in grace && (pointer == null || !dots.isOn(pointer.at, spot))) make(finger.seat, Move.Touch(pile, spot, isDown = false))
        }

        return made
    }

    companion object {
        const val GRACE = 3_000L
    }
}
