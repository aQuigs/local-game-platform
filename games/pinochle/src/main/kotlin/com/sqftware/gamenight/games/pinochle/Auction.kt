package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.inTurnAfter
import kotlinx.serialization.Serializable

internal val pass = Move.Say("Pass")

internal fun bidding(points: Int) = Move.Say("Bid ${points.grouped}", bid = Bid(points))

/** The last bid of each seat [stillIn], in turn from the one after the [dealer]. Whoever passes is out of it. */
@Serializable
data class Auction(val dealer: Seat, val stillIn: List<Seat>, val turn: Seat = stillIn.inTurnAfter(dealer).first(), val bids: Map<Seat, Int> = emptyMap()) {
    /** Who has it, once the others have passed: the dealer, if nobody bids. */
    val winner: Seat? get() = stillIn.singleOrNull()

    /** What it stands at, or is won for. */
    val high: Int get() = bids.values.maxOrNull() ?: LOWEST

    fun legal(): List<Move.Say> {
        val next = if (bids.isEmpty()) LOWEST else high + STEP

        return List(JUMPS) { bidding(next + it * STEP) } + pass
    }

    fun calling(call: Move.Say): Auction {
        val called = call.bid?.let { copy(bids = bids + (turn to it.count)) } ?: copy(stillIn = stillIn - turn, bids = bids - turn)

        return called.copy(turn = called.stillIn.inTurnAfter(turn).first())
    }

    companion object {
        const val LOWEST = 250
        const val STEP = 10

        /** Nobody gains by a bid higher than this many steps over the last, which is all that a table lists. */
        private const val JUMPS = 50
    }
}
