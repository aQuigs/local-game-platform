package com.sqftware.gamenight.platform

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * How a guest stands with a host's table: [place] once it is seated, [key] to get that seat back should its line drop,
 * and [parted] once it is no longer at the table. [sign] is the table's as its host gives it on seating a guest, which
 * is the first that a guest who reached the table without finding it learns of whose it is and what is played there.
 */
data class Visit<M, V>(val place: Place<M, V>? = null, val key: String? = null, val parted: Parting? = null, val sign: Sign? = null)

/**
 * A player on a device that is not the host's. It knows only what the host sends: where it stands, and what its own seat
 * may see. Its game is played through the same [SeatLink] as a game hosted here. It trusts the host with the game, not
 * with its own screen: what it reads out is cut to fit, and a table that names a seat nobody has is one it cannot read.
 */
class Guest<M, V>(private val line: Connection, private val wire: Wire<M, V>) {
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
     * Asks for a seat as [name], or with [key] for the seat it had, then follows the table until the host says goodbye
     * or the line goes down. It returns when that happens. Call it once.
     */
    suspend fun join(name: String, key: String? = null) {
        try {
            coroutineScope {
                val sending = launch { for (message in outbox) line.send(message) }
                outbox.trySend(FromGuest.Join(PROTOCOL, wire.version, name, key).written())

                // What cannot be read is passed over: a later host may say things this app has yet to learn
                line.incoming.takeWhile { text -> readFromHost(text)?.let(::heard) ?: true }.collect()
                sending.cancel()
            }
        } finally {
            // However the line went down, even by failing, the screen following this visit has to hear that it is over
            standing.update { if (it.parted == null) it.copy(parted = Parting.LOST) else it }
        }
    }

    /** Takes in one message from the host, and answers whether there is any more to listen for. */
    private fun heard(message: FromHost): Boolean {
        when (message) {
            is FromHost.Seated -> {
                // A seat nobody at the table has leaves this app as little to draw as a deal it has never heard of
                if ((message.away + message.seat).any { it.index !in message.players.indices }) {
                    return parted(Parting.OTHER_VERSION)
                }

                // A game is followed on only from the same seat at a table of as many: what it last showed may fit no other
                val before = standing.value.place?.players?.size
                val players = message.players.map { it.shown() }
                link = link?.takeIf { it.match == message.match && it.seat == message.seat && before == players.size }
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
        standing.update { it.copy(parted = why) }

        return false
    }
}

/** Every seat a snapshot names. */
private val Snapshot<*, *>.seats get() = toAct + outcome?.places.orEmpty().flatten()
