package com.sqftware.gamenight.games.bridge

import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

internal val everyone = seats(4)

internal val Seat.side: Set<Seat> get() = partners.first { this in it }
internal val Seat.partner: Seat get() = (side - this).single()
internal val Seat.left: Seat get() = everyone.inTurnAfter(this).first()

internal val pass = Move.Say("Pass")
internal val double = Move.Say("Double")
internal val redouble = Move.Say("Redouble")

internal val bids: List<Move.Say> = (1..7).flatMap { level -> (Suit.entries + null).map { Move.Say("Bid ${said(level, it)}", bid = Bid(level, suit = it)) } }

/** As a player says it: "1 spade", "3 no trump". */
private fun said(level: Int, trump: Suit?): String {
    val word = trump?.word?.lowercase() ?: "no trump"

    return "$level ${if (level == 1) word.removeSuffix("s") else word}"
}

/** To take six tricks and [level] more with [trump], if any, for so many [times] the points. [declarer] plays it. */
@Serializable
data class Contract(val declarer: Seat, val level: Int, val trump: Suit?, val times: Int) {
    val dummy: Seat get() = declarer.partner

    override fun toString() = said(level, trump) + when (times) {
        1 -> ""
        2 -> " doubled"
        else -> " redoubled"
    }
}

/** What has been called so far, in turn from the [dealer]. */
@Serializable
data class Auction(val dealer: Seat, val calls: List<Move.Say> = emptyList()) {
    val turn: Seat get() = caller(calls.size)

    val isOver: Boolean get() = calls.size >= everyone.size && calls.takeLast(3).all { it == pass }

    /** What the last bid would come to, if there is one. */
    @Transient
    val contract: Contract? = calls.indexOfLast { it.bid != null }.takeIf { it >= 0 }?.let { last ->
        val bid = checkNotNull(calls[last].bid)
        val side = caller(last).side
        // Whoever of that side named it first
        val declarer = caller(calls.indices.first { calls[it].bid?.isLike(bid) == true && caller(it) in side })
        val since = calls.drop(last)

        Contract(declarer, bid.count, bid.suit, times = if (redouble in since) 4 else if (double in since) 2 else 1)
    }

    fun caller(call: Int): Seat = everyone[(dealer.index + call) % everyone.size]

    fun legal(): List<Move.Say> = buildList {
        add(pass)
        if (contract != null) {
            val isOurs = turn in contract.declarer.side

            if (!isOurs && contract.times == 1) add(double)
            if (isOurs && contract.times == 2) add(redouble)
        }
        addAll(bids.drop(bids.indexOf(calls.lastOrNull { it.bid != null }) + 1))
    }
}
