package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * One seat's line to a game in progress. A screen talks only to this, so it plays the same whether the match runs on
 * this device or on a host across the room.
 */
interface SeatLink<M, V> {
    val seat: Seat

    /** The snapshot now showing, then the latest each time it changes; a reader that falls behind skips to the latest. */
    val snapshots: Flow<Snapshot<M, V>>

    /**
     * Asks to make [move] against the snapshot numbered [seen]. Nothing comes back: a move that is refused changes
     * nothing, and [snapshots] always says what is true.
     */
    fun play(move: M, seen: Int)
}

/** A match run on this device, and the host's end of every seat's [SeatLink]. */
class HostedMatch<S, M, V>(match: Match<S, M, V>) {
    private val current = MutableStateFlow(match)

    val seats: List<Seat> get() = current.value.seats

    fun link(seat: Seat): SeatLink<M, V> = object : SeatLink<M, V> {
        override val seat = seat
        override val snapshots = current.map { it.snapshot(seat) }

        override fun play(move: M, seen: Int) {
            this@HostedMatch.play(seat, move, seen)
        }
    }

    /** Moves can arrive from several seats at once; each is judged against the match as the one before it left it. */
    fun play(seat: Seat, move: M, seen: Int): Refusal? {
        while (true) {
            val before = current.value

            when (val played = before.play(seat, move, seen)) {
                is Played.Refused -> return played.reason
                is Played.Accepted -> if (current.compareAndSet(before, played.match)) return null
            }
        }
    }
}
