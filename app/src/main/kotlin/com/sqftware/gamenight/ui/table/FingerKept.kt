package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId

/**
 * The finger that a seat keeps on the [spot] of [pile] that is its own, and the moves that makes, as the page's spots.js has it: a change to one is a change to both.
 * One that is lifted or that its spot leaves behind has let go. One that is down as far as the host knows, but never was here, as after a resume, or since the game
 * was held, or that the system took, has [Grips.GRACE] milliseconds to be put back first.
 *
 * What it makes it makes again whenever what can be made changes while the host does not have it, as a finger put back before it may be.
 */
internal class FingerKept(private val pile: PileId, private val spot: Int) {
    /** The pointer that is on the spot, if any. */
    var pointer: Long? = null
        private set

    private var wasHere = false
    private var madeOf: List<Move>? = null
    private var made: Move? = null

    /** When to ask for its [move] again though no finger moves. */
    var due: Long? = null
        private set

    fun down(id: Long, isOn: Boolean) {
        if (pointer == null && isOn) pointer = id
    }

    fun letGo(id: Long? = pointer, isTaken: Boolean = false) {
        if (id != pointer) return

        pointer = null
        if (isTaken) wasHere = false
    }

    /** What its seat makes now, where the host has its finger down or not and [live] is all that seat can do this moment: nothing while the game [isHolding]. */
    fun move(isDown: Boolean, live: List<Move>, now: Long, isHolding: Boolean): Move? {
        if (live != madeOf) {
            madeOf = live
            made = null
        }
        if (isHolding) {
            wasHere = false
            due = null
            return null
        }

        if (pointer != null) wasHere = true
        if (pointer != null || !isDown) due = null else if (!wasHere && due == null) due = now + Grips.GRACE
        due?.let { if (it > now) return null }

        val move = Move.Touch(pile, spot, isDown = pointer != null)
        if (move.isDown == isDown || move == made || move !in live) return null

        due = null
        wasHere = true
        made = move
        return move
    }
}
