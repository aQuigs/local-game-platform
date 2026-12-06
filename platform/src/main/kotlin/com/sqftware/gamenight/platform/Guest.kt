package com.sqftware.gamenight.platform

import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// How often a guest asks for its seat back, and how long it waits each time for an answer
private val ASK_EVERY = 2.seconds
private val ANSWERED_WITHIN = 5.seconds

/**
 * How a guest stands with a host's table: [place] once it is seated, [key] to get that seat back should its line drop,
 * and [parted] once it is no longer at the table. [sign] is the table's as its host gives it on seating a guest, which
 * is the first that a guest who reached the table without finding it learns of whose it is and what is played there.
 * A guest that is [returning] has lost its line and is asking for its seat back: [place] is then as it last was.
 */
data class Visit<M, V>(
    val place: Place<M, V>? = null,
    val key: String? = null,
    val parted: Parting? = null,
    val sign: Sign? = null,
    val returning: Boolean = false,
)

/**
 * A player on a device that is not the host's. It knows only what the host sends: where it stands, and what its own seat
 * may see. Its game is played through the same [SeatLink] as a game hosted here. It trusts the host with the game, not
 * with its own screen: what it reads out is cut to fit, and a table that names a seat nobody has is one it cannot read.
 */
class Guest<M, V>(private val wire: Wire<M, V>) {
    private inner class Link(val match: Int, override val seat: Seat, first: Snapshot<M, V>) : SeatLink<M, V> {
        val latest = MutableStateFlow(first)

        override val snapshots: Flow<Snapshot<M, V>> get() = latest

        override fun play(move: M, seen: Int) {
            outbox.trySend(FromGuest.Play(match, seen, wire.written(move)).written())
        }
    }

    // A move is made from a screen, which cannot wait on the line, so it is queued for the one coroutine that sends
    private val outbox = Channel<String>(Channel.UNLIMITED)
    private val standing = MutableStateFlow(Visit<M, V>())
    private var link: Link? = null

    val visit: StateFlow<Visit<M, V>> = standing.asStateFlow()

    /**
     * Asks over [line] for a seat as [name], or with [key] for the seat it had, then follows the table until the host says
     * goodbye or the line goes down. It returns when that happens. Call this or [stay], once.
     */
    suspend fun join(line: Connection, name: String, key: String? = null) = untilParted { follow(line, name, key) }

    /**
     * As [join], except that once seated, a guest whose line goes down asks for its seat back, for as long as [patience].
     * Each time it asks over a new line, which [reach] runs it with, or fails with an [IOException] if there is none to
     * be had.
     */
    suspend fun stay(name: String, key: String?, patience: Duration, reach: suspend (suspend (Connection) -> Unit) -> Unit) = untilParted {
        suspend fun visit(key: String?) = try {
            reach { line -> follow(line, name, key) }
        } catch (unreachable: IOException) {
            // As good as a line that went down at once
        }

        visit(key)

        while (standing.value.run { place != null && parted == null && !returning }) {
            standing.update { it.copy(returning = true) }

            unlessStillReturningAfter(patience) {
                while (standing.value.returning) {
                    delay(ASK_EVERY)
                    unlessStillReturningAfter(ANSWERED_WITHIN) { visit(standing.value.key) }
                }
            }
        }
    }

    /** Runs [attempt] to its end, unless [wait] goes by without this guest getting its seat back. */
    private suspend fun unlessStillReturningAfter(wait: Duration, attempt: suspend () -> Unit) = coroutineScope {
        val attempting = launch { attempt() }
        val waiting = launch {
            delay(wait)
            if (standing.value.returning) attempting.cancel()
        }

        attempting.join()
        waiting.cancel()
    }

    private suspend fun untilParted(visit: suspend () -> Unit) {
        try {
            visit()
        } finally {
            // However the line went down, even by failing, the screen following this visit has to hear that it is over
            if (standing.value.parted == null) parted(Parting.LOST)
        }
    }

    private suspend fun follow(line: Connection, name: String, key: String?) = coroutineScope {
        // Moves meant for a line that went down are sent ahead of asking for a seat, and so come to nothing: the table may
        // have moved on since
        val sending = launch { for (message in outbox) line.send(message) }
        outbox.trySend(FromGuest.Join(PROTOCOL, wire.version, name, key).written())

        // What cannot be read is passed over: a later host may say things this app has yet to learn
        line.incoming.takeWhile { text -> readFromHost(text)?.let(::heard) ?: true }.collect()
        sending.cancel()
    }

    /** Takes in one message from the host, and answers whether there is any more to listen for. */
    private fun heard(message: FromHost): Boolean {
        when (message) {
            is FromHost.Seated -> {
                // A seat nobody at the table has leaves this app as little to draw as a deal it has never heard of
                if ((message.away + message.seat).any { it.index !in message.players.indices }) {
                    return parted(Parting.OTHER_VERSION)
                }

                // A game is followed on only from the same seat at a table of as many: what it last showed may fit no
                // other. And only with the same key, since another is to a seat at a table that has begun afresh
                val before = standing.value
                val players = message.players.map { it.shown() }
                val same = before.key == message.key && before.place?.players?.size == players.size
                link = link?.takeIf { same && it.match == message.match && it.seat == message.seat }
                val place = Place(players, message.seat, link, message.away, message.guide.shown())
                standing.value = Visit(place, message.key, sign = Sign(players.first(), message.game.shown()))
            }

            is FromHost.Showing -> standing.value.place?.let { place ->
                val showing = link?.takeIf { it.match == message.match }
                val snapshot = wire.readSnapshot(message)?.takeIf { it.seats.all { seat -> seat.index in place.players.indices } }

                if (snapshot == null) {
                    // The host has dealt something this app has never heard of, or named a seat nobody at the table
                    // has, and a table it cannot draw is no use to its player
                    return parted(Parting.OTHER_VERSION)
                } else if (showing != null) {
                    showing.latest.value = snapshot
                } else {
                    link = Link(message.match, place.seat, snapshot)
                    standing.update { it.copy(place = place.copy(link = link)) }
                }
            }

            is FromHost.Parted -> return parted(message.why)
        }

        return true
    }

    /** Leaves the table for [why], and answers that there is nothing more to listen for. */
    private fun parted(why: Parting): Boolean {
        standing.update { it.copy(parted = why, returning = false) }

        return false
    }
}

/** Every seat a snapshot names. */
private val Snapshot<*, *>.seats get() = toAct + outcome?.places.orEmpty().flatten()
