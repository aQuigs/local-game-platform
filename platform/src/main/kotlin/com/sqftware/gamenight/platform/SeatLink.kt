package com.sqftware.gamenight.platform

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One seat's line to a game in progress, the same whether the match runs on this device or on a host across the room. */
interface SeatLink<M, V> {
    val seat: Seat

    /** The snapshot now showing, then the latest each time it changes. */
    val snapshots: Flow<Snapshot<M, V>>

    /** Asks to make [move] against the snapshot numbered [seen]. A move that is refused changes nothing. */
    fun play(move: M, seen: Int)
}

/** When what happens by itself in a game happens. */
fun interface Pace {
    fun inAMoment(next: () -> Unit)

    companion object {
        /** Once players have had long enough to see what came before. */
        @OptIn(DelicateCoroutinesApi::class)
        val UNHURRIED = Pace { next ->
            // A moment is all it can outlast its game by
            GlobalScope.launch {
                delay(1.seconds)
                next()
            }
        }
    }
}

/** Runs this match on this device, and answers with a link to each of its seats. [onOver] is told once how it ends. */
fun <S, M, V> Match<S, M, V>.hosted(pace: Pace = Pace.UNHURRIED, onOver: (Outcome) -> Unit = {}): List<SeatLink<M, V>> {
    val current = MutableStateFlow(this)

    fun reached(match: Match<S, M, V>) {
        // Only the last move of all leads to an outcome, since nothing is legal after it
        match.outcome?.let(onOver)
        match.onward?.let { next -> pace.inAMoment { if (current.compareAndSet(match, next)) reached(next) } }
    }
    reached(this)

    return seats.map { seat ->
        object : SeatLink<M, V> {
            override val seat = seat
            override val snapshots = current.map { it.snapshot(seat) }

            override fun play(move: M, seen: Int) {
                var played: Match<S, M, V>? = null
                current.update { now -> now.play(seat, move, seen).also { played = it } ?: now }

                played?.let(::reached)
            }
        }
    }
}
