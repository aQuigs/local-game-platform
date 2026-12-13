package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.wordsAfter
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val BETWEEN_REMARKS = 250.milliseconds
private val BETWEEN_STROKES = 60.milliseconds

/**
 * Where one device stands at a table of [players], in seat order. [away] are the seats kept for guests whose lines have
 * dropped, and [standings] how everyone has done there tonight. [match] tells the game dealt from any other, and is the
 * same each time the device comes back to it. [look] is how the host likes the table to look, in words only screens know.
 * [ballot] is what can be voted for, while the table votes on its next game, and [lineup] the games it plays for points, if it does.
 */
data class Place(
    val game: String,
    val players: List<String>,
    val seat: Seat,
    val link: SeatLink?,
    val away: Set<Seat>,
    val guide: Guide,
    val standings: List<Standing> = emptyList(),
    val match: String? = null,
    val look: Map<String, String> = emptyMap(),
    val ballot: List<Candidate>? = null,
    val lineup: Lineup? = null,
) {
    val host get() = players.first()

    val me get() = players[seat.index]
}

/** A game's name apart from every other: which it is of those dealt to the holder of [key], which is to one seat at one table. */
internal fun matchName(key: String, number: Int) = "$key $number"

/**
 * A table of players gathered on the host's device, and the games they play, one after another. The host's own player has seat 0. A guest is
 * sent only where it stands and what its own seat may see, so nothing hidden from a player ever leaves this device. Each game is [saved].
 * An [unfinished] one goes on at once, with the seat of every guest kept for them to come back to.
 */
class Room(
    game: Game<*>,
    host: String,
    rules: Rules = Rules.DEFAULT,
    private val seeds: () -> Long = Random::nextLong,
    night: Night = Night(),
    look: Map<String, String> = emptyMap(),
    // Not a clock that stops while the device sleeps
    private val now: () -> Instant = Instant::now,
    private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val pace: Pace = Pace.UNHURRIED,
    private val stock: Stock = Stock(),
    private val saved: SavedGame = SavedGame(),
    unfinished: KeptGame? = null,
) {
    private class Line(val connection: Connection, private val serving: CoroutineScope) {
        private val calls = AtomicInteger()
        private val unanswered = ConcurrentHashMap<Int, CompletableJob>()

        /** The latest version of moves and views that the device on it knows, once that has said. */
        @Volatile
        var wire = TABLE_WIRE

        fun canShow(game: Game<*>) = wire >= game.wire

        /** A game may come to show what is newer than it says, where no test has played it that far. */
        fun canShow(snapshot: Snapshot) = wire >= TABLE_WIRE || snapshot.wordsAfter(wire).isEmpty()

        /** Hears the guest out on what it did in a race, as a job that is over when it has answered or is waited for no longer. */
        fun hearOut(match: Int, upTo: Moment): Job = serving.launch {
            val call = calls.incrementAndGet()
            val answer = Job().also { unanswered[call] = it }

            withTimeoutOrNull(LONGEST_WAIT) {
                connection.send(FromHost.Call(match, call, upTo).written())
                answer.join()
            }
            unanswered -= call
        }

        fun heard(call: Int) = unanswered[call]?.complete()

        /** Closes the line without waiting for it, however long that takes and whatever becomes of who asked. */
        fun hangUp() = serving.launch { connection.close() }
    }

    /**
     * The host has no [key], and no [line]. [votes] are the names of the games it would like next. The [pass] is for the host to give a
     * guest who comes back without the key, as in another browser.
     */
    private data class Member(val name: String, val key: String?, val line: Line?, val votes: Set<String> = emptySet(), val pass: String = UUID.randomUUID().toString()) {
        val here get() = key == null || line != null
    }

    private class Dealt(val number: Int, val match: HostedMatch)

    /**
     * Nobody joins or moves seat while a game is [dealt]. [deals] numbers each game dealt at this table, so that a move made
     * in one can never be taken for a move in another. [voting] is on these games, where there is a vote.
     */
    private data class Seating(
        val members: List<Member>,
        val game: Game<*>,
        val rules: Rules,
        val look: Map<String, String>,
        val dealt: Dealt? = null,
        val deals: Int = 0,
        val open: Boolean = true,
        val night: Night = Night(),
        val voting: List<Game<*>>? = null,
        val lineup: Lineup? = null,
    ) {
        val names get() = members.map { it.name }

        val away get() = members.indices.filterNot { members[it].here }.map(::Seat).toSet()

        val guide get() = game.guide(rules.fitted(game.options, members.size))

        /** Only games that those at the table could be dealt, or a vote could turn one of them away. */
        /** Whether [game] would turn nobody away. */
        fun canAllShow(game: Game<*>) = members.all { it.line?.canShow(game) != false }

        val ballot get() = voting?.filter { members.size in it.players && canAllShow(it) }?.map { candidate ->
            Candidate(candidate.name, members.indices.filter { candidate.name in members[it].votes }.map(::Seat).toSet(), candidate.category.medium)
        }

        fun seatOf(line: Line) = members.indexOfFirst { it.line === line }

        /** A pass is good only during a game: between games, the device whose seat it took would come back as someone else. */
        fun seatKeptFor(join: FromGuest.Join): Int {
            val own = members.indexOfFirst { it.key != null && it.key == join.key }

            return if (own >= 0 || dealt == null) own else members.indexOfFirst { it.key != null && it.pass == join.pass }
        }

        fun with(seat: Int, change: Member.() -> Member) = copy(members = members.toMutableList().also { it[seat] = it[seat].change() })

        /** A guest whose line dropped during a game kept its seat only for that game. */
        fun withoutTheGone() = copy(members = members.filter { it.here })

        fun withoutVotes() = copy(members = members.map { it.copy(votes = emptySet()) }, voting = null)
    }

    private val id = unfinished?.table?.id ?: UUID.randomUUID().toString()
    private val seating = MutableStateFlow(
        Seating(
            unfinished?.table?.members?.map { Member(it.name, it.key, line = null, pass = it.pass) } ?: listOf(Member(host.shown(), key = null, line = null)),
            game,
            rules,
            look,
            night = night.at(now()),
        ),
    )

    init {
        unfinished?.table?.run {
            val dealt = Dealt(number, hosted(number, unfinished))
            seating.update { it.copy(dealt = dealt, deals = number, lineup = lineup) }
        }
    }

    private val said = MutableStateFlow(emptyList<Remark>())

    /** The chat, as the host's own player has it. */
    val chat = Chat(said) { say(host, it) }

    /** How the night stands, for the next table this host opens to go on from. */
    val night: Night get() = seating.value.night

    /** Where the host's own player stands. */
    val place: Flow<Place> = seating.map { now ->
        Place(now.game.name, now.names, Seat(0), now.dealt?.match?.links?.first(), now.away, now.guide, now.night.standings, now.dealt?.let { matchName(id, it.number) }, now.look, now.ballot, now.lineup)
    }.distinctUntilChanged()

    /** Each guest's name, and what opens their seat on any device while a game is on. */
    val passes: List<Pair<String, String>> get() = seating.value.members.filter { it.key != null }.map { it.name to it.pass }

    /** How many a game would be dealt to now. */
    val seated: Int get() = seating.value.withoutTheGone().members.size

    /** Deals a game to everyone still at the table, or answers false when the game does not take that many. */
    fun deal(): Boolean = canDeal(seating.getAndUpdate { if (canDeal(it)) dealt(it) else it })

    /** Nobody plays alone while the others may still be on their way back. */
    private fun canDeal(now: Seating) = now.open && now.withoutTheGone().members.size.let { it in now.game.players && (it > 1 || now.members.size == 1) }

    private fun dealt(now: Seating): Seating {
        // What is dealt counts, even where another was up next. A lineup that is over is shown until then
        val staying = now.withoutTheGone().withoutVotes().run { copy(lineup = lineup?.takeIf { it.next != null }?.playing(game.name)) }
        val number = now.deals + 1
        val deal = stock.deal(now.game, staying.members.size, now.rules, seeds())

        return staying.copy(dealt = Dealt(number, hosted(number, saved.keep(deal, staying.kept(number)))), deals = number)
    }

    private fun hosted(number: Int, game: KeptGame) =
        HostedMatch(game.match, clock, hearOut = { rivals, upTo -> hearOut(number, rivals, upTo) }, pace, isPutAway = { isPutAway(number) }, onOver = { over(number, it) }, game.log)

    private fun Seating.kept(number: Int) = KeptTable(id, number, members.map { KeptMember(it.name, it.key, it.pass) }, lineup)

    /** The host's own player needs no asking, with no line for a move to be on its way along. */
    private suspend fun hearOut(match: Int, rivals: Set<Seat>, upTo: Moment) =
        seating.value.members.filterIndexed { seat, _ -> Seat(seat) in rivals }.mapNotNull { it.line?.hearOut(match, upTo) }.joinAll()

    /** For nothing to happen by itself from then on. */
    private fun isPutAway(match: Int) = seating.value.run { deals >= match && dealt?.number != match }

    /** Counts a game that has ended, unless it was put away first. */
    private fun over(number: Int, outcome: Outcome) =
        seating.update { if (it.dealt?.number == number) it.copy(night = Night(it.night.standings.after(it.names, outcome), now()), lineup = it.lineup?.after(it.names, outcome)) else it }

    /** Has everyone see the table in [look] from then on, in the middle of a game too. */
    fun wear(look: Map<String, String>) = seating.update { it.copy(look = look) }

    /** Forgets how everyone has done tonight. */
    fun clearBoard() = seating.update { it.copy(night = Night()) }

    /** Puts the game away so that the table can change: guests may join again, and those whose lines dropped have gone. */
    fun gather() = seating.update { it.gathered() }

    private fun Seating.gathered() = withoutTheGone().copy(dealt = null)

    /** Those of [games] that everyone here has an app to play. */
    fun shownToAll(games: List<Game<*>>): List<Game<*>> = games.filter(seating.value::canAllShow)

    /** Has the table play [games] one after another for points from then on, or no longer does. Each is still to be [change]d to. */
    fun lineUp(games: List<String>?) = seating.update { it.copy(lineup = games?.let(::Lineup)) }

    /** Puts any game away and plays [game] from then on, in place of the one up next in any lineup, or answers false when it takes fewer than are at the table. */
    fun change(game: Game<*>, rules: Rules): Boolean {
        // Any other guest is turned away on its line
        fun Seating.staying() = gathered().run { copy(members = members.filter { it.line?.canShow(game) != false }) }
        fun Seating.fits() = staying().members.size <= game.players.last

        return seating.getAndUpdate { if (it.fits()) it.staying().withoutVotes().copy(game = game, rules = rules, lineup = it.lineup?.playing(game.name)) else it }.fits()
    }

    /** Puts any game away and has everyone vote on which of [games] to play next. */
    fun takeVote(games: List<Game<*>>) = seating.update { it.gathered().copy(voting = games) }

    /** Goes back to the lobby. The votes are kept, should the vote be taken again before the next deal. */
    fun callOffVote() = seating.update { it.copy(voting = null) }

    /** The host's own player votes for [game], or no longer does. */
    fun vote(game: String, isFor: Boolean) = seating.update { it.voted(seat = 0, game, isFor) }

    private fun Seating.voted(seat: Int, game: String, isFor: Boolean): Seating =
        if (seat < 0 || voting.orEmpty().none { it.name == game }) this else with(seat) { copy(votes = if (isFor) votes + game else votes - game) }

    private fun say(by: String, text: String) = said.update { it.saying(by, text) }

    /**
     * Sends everyone home, and lets nobody in from then on. Each line is told and closed by whatever is serving it, so
     * that one guest who has stopped listening holds nobody else up.
     */
    fun close() = seating.update { it.copy(members = it.members.take(1), dealt = null, open = false) }

    /** Looks after one device's line until it goes down, or until the device is turned away. It is told the invite to where the table has [moved]. */
    suspend fun serve(connection: Connection, moved: Flow<String?> = flowOf(null)) = coroutineScope {
        val line = Line(connection, serving = this)
        var seated = false
        launch { follow(line, moved) }
        launch { relay(line) }

        try {
            connection.incoming.takeWhile { text ->
                val message = readFromGuest(text)

                if (message is FromGuest.Join && !seated) {
                    val refusal = admit(message, line)
                    refusal?.let { connection.part(it) }
                    seated = refusal == null

                    return@takeWhile seated
                }
                when (message) {
                    is FromGuest.Play -> inMatch(line, message.match) { play(it, message.move, message.seen, message.after) }
                    is FromGuest.Draw -> inMatch(line, message.match) { draw(it, message.sketch, message.from, message.more) }
                    is FromGuest.Vote -> seating.update { it.voted(it.seatOf(line), message.game, message.isFor) }
                    is FromGuest.Say -> seating.value.run { members.getOrNull(seatOf(line)) }?.let { say(it.name, message.text) }
                    is FromGuest.Heard -> line.heard(message.call)
                    else -> Unit
                }

                true
            }.collect()
        } finally {
            coroutineContext.cancelChildren()
            gone(line)
        }
    }

    /** Seats a guest, or answers why it is turned away. One that comes back on a new line takes its seat from the old one. */
    private fun admit(join: FromGuest.Join, line: Line): Parting? {
        line.wire = join.wire
        val before = seating.getAndUpdate { if (refusal(join, it) == null) joined(join, line, it) else it }
        val refusal = refusal(join, before)

        if (refusal == null) {
            before.members.getOrNull(before.seatKeptFor(join))?.line?.hangUp()
            seating.value.run { if (dealt != null) saved.seat(kept(dealt.number)) }
        }

        return refusal
    }

    private fun refusal(join: FromGuest.Join, now: Seating): Parting? = when {
        join.protocol != PROTOCOL || join.wire < now.game.wire -> Parting.OTHER_VERSION
        !now.open -> Parting.ENDED
        now.seatKeptFor(join) >= 0 -> null
        now.dealt != null -> Parting.UNDER_WAY
        now.members.size >= now.game.players.last -> Parting.FULL
        else -> null
    }

    private fun joined(join: FromGuest.Join, line: Line, now: Seating): Seating {
        // Made apart from the shuffles, so that the key a guest is given tells it nothing about the cards
        val fresh = UUID.randomUUID().toString()
        val kept = now.seatKeptFor(join)
        if (kept >= 0) {
            // With one key between them, two devices would take the seat from each other for good
            return now.with(kept) { copy(key = if (key == join.key) key else fresh, line = line) }
        }

        val name = join.name.shown().toldFrom(now.names)

        return now.copy(members = now.members + Member(name, fresh, line))
    }

    /** Sends a line what the guest on it should hear. Once a guest is seated, nothing else but a call, the chat and what is drawn is sent on its line. */
    private suspend fun follow(line: Line, moved: Flow<String?>) {
        seating.combine(moved, ::Pair).collectLatest { (now, moved) ->
            val seat = now.seatOf(line)
            val key = now.members.getOrNull(seat)?.key

            if (!now.open) {
                line.connection.part(Parting.ENDED)
            } else if (!line.canShow(now.game)) {
                line.connection.part(Parting.OTHER_VERSION)
            } else if (key != null) {
                line.connection.send(FromHost.Seated(now.game.name, now.names, Seat(seat), key, now.dealt?.number, now.away, now.guide, now.night.standings, now.look, now.ballot, moved, now.lineup).written())
                now.dealt?.run {
                    coroutineScope {
                        launch { relayDrawings(line, match.links[seat]) }
                        match.links[seat].snapshots.collect {
                            if (line.canShow(it)) line.connection.send(it.showing(number).written()) else line.connection.part(Parting.OTHER_VERSION)
                        }
                    }
                }
            }
        }
    }

    /** Keeps a line up with the chat, once the guest on it is seated. */
    private suspend fun relay(line: Line) {
        seating.first { it.seatOf(line) >= 0 }
        said.collect {
            line.connection.send(FromHost.Said(it).written())
            // Or one guest who never stops talking would send more than another's line can carry, and so cut it off
            delay(BETWEEN_REMARKS)
        }
    }

    /** Keeps a line up with what is drawn, from the start of it on a line that is new. */
    private suspend fun relayDrawings(line: Line, link: SeatLink) {
        val sent = mutableMapOf<Int, Int>()

        link.drawings.conflate().collect { drawings ->
            for ((sketch, drawing) in drawings) {
                val from = sent.put(sketch, drawing.size) ?: 0
                if (from < drawing.size) line.connection.send(FromHost.Drawn(sketch, from, drawing.done.drop(from)).written())
            }
            // Or a pencil would send more messages than a slow line can carry, and so cut it off
            delay(BETWEEN_STROKES)
        }
    }

    // What is for another match or is not legal changes nothing: the snapshots say what is true
    private fun inMatch(line: Line, number: Int, act: HostedMatch.(Seat) -> Unit) {
        val now = seating.value
        val match = now.dealt?.takeIf { it.number == number }?.match
        val seat = now.seatOf(line)

        if (match != null && seat >= 0) {
            match.act(Seat(seat))
        }
    }

    /** A guest whose line drops gives up its seat, unless a game is dealt: then the seat is kept for it to come back to. */
    private fun gone(line: Line) = seating.update { now ->
        val seat = now.seatOf(line)

        when {
            seat < 0 -> now
            now.dealt == null -> now.copy(members = now.members - now.members[seat])
            else -> now.with(seat) { copy(line = null) }
        }
    }

    private suspend fun Connection.part(why: Parting) {
        send(FromHost.Parted(why).written())
        close()
    }
}
