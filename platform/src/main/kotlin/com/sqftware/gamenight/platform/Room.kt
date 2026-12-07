package com.sqftware.gamenight.platform

import java.util.UUID
import kotlin.random.Random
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

/** Where one device stands at a table: who is there in seat order, which seat is its own, and its game once one is dealt. */
data class Place<M, V>(val players: List<String>, val seat: Seat, val link: SeatLink<M, V>?)

/**
 * A table of players gathered on the host's device, and the game they play. The host's own player has seat 0. Everyone
 * else is a guest on another device, reached through a [Connection]: a guest is sent only where it stands and what its
 * own seat may see, so nothing hidden from a player ever leaves this device.
 */
class Room<S, M, V>(
    private val game: Game<S, M, V>,
    private val wire: Wire<M, V>,
    host: String,
    private val seeds: () -> Long = Random::nextLong,
) {
    /** [key] is what a guest shows to get its seat back, and [line] is null while it has no line: always, for the host. */
    private data class Member(val name: String, val key: String?, val line: Connection?) {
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
        /** A guest whose line dropped during a game kept its seat only for that game. */
        fun withoutTheGone() = copy(members = members.filter { it.here })
    }

    private val seating = MutableStateFlow(Seating<S, M, V>(listOf(Member(host.asName(), key = null, line = null)), dealt = null))

    /** Where the host's own player stands, now and as it changes. */
    val place: Flow<Place<M, V>> = seating.map { it.placeOf(0) }.distinctUntilChanged()

    /**
     * Deals a game to everyone at the table. A guest whose line dropped during the last game has gone, and is not dealt
     * in. Answers false, dealing nothing, when the game does not take that many players.
     */
    fun deal(rules: Rules): Boolean {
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
    suspend fun serve(line: Connection) = coroutineScope {
        var key: String? = null
        launch { follow(line) }

        try {
            line.incoming.takeWhile { text ->
                val message = readFromGuest(text)
                val seated = key

                if (message is FromGuest.Join && seated == null) {
                    when (val answer = admit(message, line)) {
                        is Answer.Seated -> {
                            key = answer.key
                            // Closed apart from this guest's new line, which a dead line that is slow to close must not hold up
                            answer.replaced?.let { old -> launch { old.close() } }
                        }

                        is Answer.TurnedAway -> {
                            line.send(FromHost.Parted(answer.why).written())
                            line.close()
                            return@takeWhile false
                        }
                    }
                } else if (message is FromGuest.Play && seated != null) {
                    play(seated, message)
                }

                true
            }.collect()
        } finally {
            coroutineContext.cancelChildren()
            key?.let { gone(it, line) }
        }
    }

    private sealed interface Answer {
        /** [replaced] is the line the guest was on before, when it has come back on a new one. */
        class Seated(val key: String, val replaced: Connection?) : Answer

        class TurnedAway(val why: Parting) : Answer
    }

    /**
     * Seats a guest, or answers why it is turned away. It does not suspend, so that a line cut at the wrong moment cannot
     * leave a seat taken with nobody holding the key to give it up by.
     */
    private fun admit(join: FromGuest.Join, line: Connection): Answer {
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
            val member = before.members.getOrNull(returning)?.copy(line = line) ?: Member(join.name.asName(), key, line)
            val members = if (returning >= 0) before.members.with(returning, member) else before.members + member

            if (seating.compareAndSet(before, before.copy(members = members))) {
                return Answer.Seated(key, replaced = before.members.getOrNull(returning)?.line)
            }
        }
    }

    /**
     * Sends a line what the guest on it should hear, afresh each time the table changes: where the guest stands and its
     * game, for as long as [line] holds its seat. On a table that has ended it says so and closes the line. Once a guest
     * is seated, nothing else sends on its line.
     */
    private suspend fun follow(line: Connection) {
        seating.collectLatest { now ->
            val seat = now.members.indexOfFirst { it.line === line }
            val key = now.members.getOrNull(seat)?.key

            if (!now.open) {
                line.send(FromHost.Parted(Parting.ENDED).written())
                line.close()
            } else if (key != null) {
                line.send(FromHost.Seated(game.name, now.members.map { it.name }, Seat(seat), key, now.dealt?.number).written())
                now.dealt?.run { links[seat].snapshots.collect { line.send(wire.showing(number, it).written()) } }
            }
        }
    }

    // A move that cannot be read, is for another match or is not legal changes nothing: the snapshots say what is true
    private fun play(key: String, played: FromGuest.Play) {
        val now = seating.value
        val seat = now.members.indexOfFirst { it.key == key }
        val dealt = now.dealt?.takeIf { it.number == played.match }
        val move = wire.readMove(played.move)

        if (seat >= 0 && dealt != null && move != null) {
            dealt.match.play(Seat(seat), move, played.seen)
        }
    }

    /** A guest whose line drops gives up its seat, unless a game is dealt: then the seat is kept for it to come back to. */
    private fun gone(key: String, line: Connection) = seating.update { now ->
        val seat = now.members.indexOfFirst { it.key == key && it.line === line }

        when {
            seat < 0 -> now
            now.dealt == null -> now.copy(members = now.members - now.members[seat])
            else -> now.copy(members = now.members.with(seat, now.members[seat].copy(line = null)))
        }
    }

    private fun Seating<S, M, V>.placeOf(seat: Int) = Place(members.map { it.name }, Seat(seat), dealt?.links?.get(seat))

    // Made apart from the shuffles, so that the key a guest is given tells it nothing about the cards
    private fun newKey() = UUID.randomUUID().toString()
}

private const val LONGEST_NAME = 24

/** A name as the table shows it, however it arrived: on one line, and short enough to sit beside a pile of cards. */
private fun String.asName(): String {
    val shown = filterNot(Char::isISOControl).trim()
    // Counted in whole characters, so that an emoji at the end is kept or dropped and never cut in half
    val kept = shown.offsetByCodePoints(0, minOf(LONGEST_NAME, shown.codePointCount(0, shown.length)))

    return shown.substring(0, kept).trim().ifEmpty { "?" }
}

private fun <T> List<T>.with(index: Int, item: T) = toMutableList().also { it[index] = item }
