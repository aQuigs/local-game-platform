package com.sqftware.gamenight.platform

import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Where one device stands at a table: who is there in seat order, which seat is its own, and its game once one is dealt.
 * [away] are the seats kept for guests whose lines have dropped, and [guide] is how the game is played here.
 */
data class Place<M, V>(val players: List<String>, val seat: Seat, val link: SeatLink<M, V>?, val away: Set<Seat>, val guide: Guide)

/**
 * A table of players gathered on the host's device, and the game they play. The host's own player has seat 0. Everyone
 * else is a guest on another device, reached through a [Connection]: a guest is sent only where it stands and what its
 * own seat may see, so nothing hidden from a player ever leaves this device.
 */
class Room<S, M, V>(
    private val game: Game<S, M, V>,
    private val wire: Wire<M, V>,
    host: String,
    private val rules: Rules = Rules.DEFAULT,
    private val seeds: () -> Long = Random::nextLong,
) {
    /** A device's line, and the scope that serves it. */
    private class Line(val connection: Connection, private val serving: CoroutineScope) {
        /** Closes the line without waiting for it, however long that takes and whatever becomes of who asked. */
        fun hangUp() = serving.launch { connection.close() }
    }

    /** [key] is what a guest shows to get its seat back, and [line] is null while it has no line: always, for the host. */
    private data class Member(val name: String, val key: String?, val line: Line?) {
        val here get() = key == null || line != null
    }

    private class Dealt<S, M, V>(val number: Int, val match: HostedMatch<S, M, V>) {
        val links = match.seats.map(match::link)
    }

    /**
     * Seats are the members in order. Nobody joins or moves seat while a game is [dealt]. [deals] counts the games dealt
     * at this table, and numbers each, so that a move made in one can never be taken for a move in another.
     */
    private data class Seating<S, M, V>(val members: List<Member>, val dealt: Dealt<S, M, V>?, val deals: Int = 0, val open: Boolean = true) {
        val away get() = members.indices.filterNot { members[it].here }.map(::Seat).toSet()

        /** A guest whose line dropped during a game kept its seat only for that game. */
        fun withoutTheGone() = copy(members = members.filter { it.here })
    }

    private val guide = game.guide(rules)
    private val seating = MutableStateFlow(Seating<S, M, V>(listOf(Member(host.shown(), key = null, line = null)), dealt = null))

    /** Where the host's own player stands, now and as it changes. */
    val place: Flow<Place<M, V>> = seating.map { it.placeOf(0) }.distinctUntilChanged()

    /**
     * Deals a game to everyone at the table. A guest whose line dropped during the last game has gone, and is not dealt
     * in. Answers false, dealing nothing, when the game does not take that many players.
     */
    fun deal(): Boolean {
        while (true) {
            val before = seating.value
            val staying = before.withoutTheGone()
            if (!before.open || staying.members.size !in game.players) {
                return false
            }

            val next = Dealt(before.deals + 1, HostedMatch(Match.start(game, staying.members.size, rules, seeds())))
            if (seating.compareAndSet(before, staying.copy(dealt = next, deals = next.number))) {
                return true
            }
        }
    }

    /** Puts the game away so that the table can change: guests may join again, and those whose lines dropped have gone. */
    fun gather() = seating.update { it.withoutTheGone().copy(dealt = null) }

    /**
     * Sends everyone home, and lets nobody in from then on. Each line is told and closed by whatever is serving it, so
     * that one guest who has stopped listening holds nobody else up.
     */
    fun close() = seating.update { it.copy(members = it.members.take(1), dealt = null, open = false) }

    /**
     * Looks after one device's line until it goes down, or until the device is turned away. An adapter calls this for
     * each device that connects, and closes the line when it returns.
     */
    suspend fun serve(connection: Connection) = coroutineScope {
        val line = Line(connection, serving = this)
        var seated = false
        launch { follow(line) }

        try {
            connection.incoming.takeWhile { text ->
                val message = readFromGuest(text)

                if (message is FromGuest.Join && !seated) {
                    when (val answer = admit(message, line)) {
                        is Answer.Seated -> {
                            seated = true
                            answer.replaced?.hangUp()
                        }

                        is Answer.TurnedAway -> {
                            connection.send(FromHost.Parted(answer.why).written())
                            connection.close()
                            return@takeWhile false
                        }
                    }
                } else if (message is FromGuest.Play) {
                    play(line, message)
                }

                true
            }.collect()
        } finally {
            coroutineContext.cancelChildren()
            gone(line)
        }
    }

    private sealed interface Answer {
        /** [replaced] is the line the guest was on before, when it has come back on a new one. */
        class Seated(val replaced: Line?) : Answer

        class TurnedAway(val why: Parting) : Answer
    }

    /**
     * Seats a guest, or answers why it is turned away. One called the same as someone at the table is numbered, so that they
     * can be told apart. A guest that comes back on a new line takes its seat from the old one.
     */
    private fun admit(join: FromGuest.Join, line: Line): Answer {
        while (true) {
            val before = seating.value
            val returning = before.members.indexOfFirst { it.key != null && it.key == join.key }
            val refusal = when {
                join.protocol != PROTOCOL || join.wire != wire.version -> Parting.OTHER_VERSION
                !before.open -> Parting.ENDED
                returning >= 0 -> null
                before.dealt != null -> Parting.UNDER_WAY
                before.members.size >= game.players.last -> Parting.FULL
                else -> null
            }

            if (refusal != null) {
                return Answer.TurnedAway(refusal)
            }

            val key = before.members.getOrNull(returning)?.key ?: newKey()
            val member = before.members.getOrNull(returning)?.copy(line = line) ?: Member(join.name.shown().toldFrom(before.members.map { it.name }), key, line)
            val members = if (returning >= 0) before.members.with(returning, member) else before.members + member

            if (seating.compareAndSet(before, before.copy(members = members))) {
                return Answer.Seated(replaced = before.members.getOrNull(returning)?.line)
            }
        }
    }

    /**
     * Sends a line what the guest on it should hear, afresh each time the table changes: where the guest stands and its
     * game, for as long as [line] holds its seat. On a table that has ended it says so and closes the line. Once a guest
     * is seated, nothing else sends on its line.
     */
    private suspend fun follow(line: Line) {
        seating.collectLatest { now ->
            val seat = now.members.indexOfFirst { it.line === line }
            val key = now.members.getOrNull(seat)?.key

            if (!now.open) {
                line.connection.send(FromHost.Parted(Parting.ENDED).written())
                line.connection.close()
            } else if (key != null) {
                val names = now.members.map { it.name }
                line.connection.send(FromHost.Seated(game.name, names, Seat(seat), key, now.dealt?.number, now.away, guide).written())
                now.dealt?.run { links[seat].snapshots.collect { line.connection.send(wire.showing(number, it).written()) } }
            }
        }
    }

    // A move that cannot be read, is for another match or is not legal changes nothing: the snapshots say what is true
    private fun play(line: Line, played: FromGuest.Play) {
        val now = seating.value
        val seat = now.members.indexOfFirst { it.line === line }
        val dealt = now.dealt?.takeIf { it.number == played.match }
        val move = wire.readMove(played.move)

        if (seat >= 0 && dealt != null && move != null) {
            dealt.match.play(Seat(seat), move, played.seen)
        }
    }

    /** A guest whose line drops gives up its seat, unless a game is dealt: then the seat is kept for it to come back to. */
    private fun gone(line: Line) = seating.update { now ->
        val seat = now.members.indexOfFirst { it.line === line }

        when {
            seat < 0 -> now
            now.dealt == null -> now.copy(members = now.members - now.members[seat])
            else -> now.copy(members = now.members.with(seat, now.members[seat].copy(line = null)))
        }
    }

    private fun Seating<S, M, V>.placeOf(seat: Int) = Place(members.map { it.name }, Seat(seat), dealt?.links?.get(seat), away, guide)

    // Made apart from the shuffles, so that the key a guest is given tells it nothing about the cards
    private fun newKey() = UUID.randomUUID().toString()
}

private fun <T> List<T>.with(index: Int, item: T) = toMutableList().also { it[index] = item }
