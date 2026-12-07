package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** One seat's line to a game in progress, the same whether the match runs on this device or on a host across the room. */
interface SeatLink<M, V> {
    val seat: Seat

    /** The snapshot now showing, then the latest each time it changes. */
    val snapshots: Flow<Snapshot<M, V>>

    /** Asks to make [move] against the snapshot numbered [seen]. A move that is refused changes nothing. */
    fun play(move: M, seen: Int)
}

/** Runs this match on this device, and answers with a link to each of its seats. */
fun <M, V> Match<*, M, V>.hosted(): List<SeatLink<M, V>> {
    val current = MutableStateFlow(this)

    return seats.map { seat ->
        object : SeatLink<M, V> {
            override val seat = seat
            override val snapshots = current.map { it.snapshot(seat) }

            override fun play(move: M, seen: Int) = current.update { it.play(seat, move, seen) ?: it }
        }
    }
}
