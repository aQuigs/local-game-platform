package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.wordsAfter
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
 * dropped, and [standings] how everyone has done there tonight, which may be played for a [goal]. [match] tells the game dealt from any other, and is the
 * same each time the device comes back to it. [look] is how the host likes the table to look, in words only screens know.
 * [ballot] is what can be voted for, while the table votes on its next game.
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
    val goal: Goal? = null,
) {
    val host get() = players.first()

    val me get() = players[seat.index]
}

/**
 * A table of players gathered on the host's device, and the games they play, one after another. The host's own player has seat 0. A guest is
 * sent only where it stands and what its own seat may see, so nothing hidden from a player ever leaves this device. Each game is [saved].
 */
class Room(
    game: Game<*>,
    host: String,
    rules: Rules = Rules.DEFAULT,
    private val seeds: () -> Long = Random::nextLong,
    look: Map<String, String> = emptyMap(),
    private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val pace: Pace = Pace.UNHURRIED,
    private val stock: Stock = Stock(),
    private val saved: SavedGames = SavedGames(),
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
     * guest who comes back without the key, as in another browser. One who is [missed] has yet to come back since the game was resumed.
     */
    private data class Member(val name: String, val key: String?, val line: Line?, val votes: Set<String> = emptySet(), val pass: String = UUID.randomUUID().toString(), val missed: Boolean = false) {
        val here get() = key == null || line != null
    }

    /** A game on the table. It is dealt, kept and run only once it is looked at, since a table that changes meanwhile is dealt to again. */
    private inner class Dealt(live: () -> LiveGame) {
        val live by lazy(live)

        /** So that a move made in one game can never be taken for a move in another, at this table or the next it is resumed at. */
        val number get() = live.kept.id.hashCode()

        val match by lazy {
            HostedMatch(this.live.match, clock, hearOut = { rivals, upTo -> hearOut(number, rivals, upTo) }, pace, isPutAway = { seating.value.dealt !== this }, onOver = { outcome, takings -> over(this, outcome, takings) }, this.live.log)
        }
    }

    /** Nobody joins or moves seat while a game is [dealt]. [voting] is on these games, where there is a vote. */
    private data class Seating(
        val members: List<Member>,
        val game: Game<*>,
        val rules: Rules,
        val look: Map<String, String>,
        val dealt: Dealt? = null,
        val open: Boolean = true,
        val night: Night = Night(),
        val voting: List<Game<*>>? = null,
    ) {
        val names get() = members.map { it.name }

        val tonight get() = night.among(names)

        val away get() = members.indices.filterNot { members[it].here }.map(::Seat).toSet()

        val guide get() = game.guide(rules.fitted(game.options, members.size))

        /** Only games that those at the table could be dealt, or a vote could turn one of them away. */
        val ballot get() = voting?.filter { game -> members.size in game.players && members.all { it.line?.canShow(game) != false } }?.map { candidate ->
            Candidate(candidate.name, members.indices.filter { candidate.name in members[it].votes }.map(::Seat).toSet(), candidate.category.medium)
        }

        fun seatOf(line: Line) = members.indexOfFirst { it.line === line }

        /**
         * A pass is good only during a game: between games, the device whose seat it took would come back as someone else. A guest who is
         * missed is known by name too, since their key may be to a table they have been at since, but not where another missed one shares it.
         */
        fun seatKeptFor(join: FromGuest.Join): Int {
            val guests = members.drop(1)
            val theirs = guests.find { it.key == join.key }
                ?: guests.find { dealt != null && it.pass == join.pass }
                ?: guests.filter { it.missed && it.name.isOf(join.name.shown()) }.singleOrNull()

            return members.indexOf(theirs)
        }

        fun with(seat: Int, change: Member.() -> Member) = copy(members = members.toMutableList().also { it[seat] = it[seat].change() })

        /** A guest whose line dropped during a game kept its seat only for that game. */
        fun withoutTheGone() = copy(members = members.filter { it.here })

        /** The next night starts once someone has won this one. */
        fun withAnotherGame() = copy(night = tonight.unlessWon())

        fun withoutVotes() = copy(members = members.map { it.copy(votes = emptySet()) }, voting = null)
    }

    private val id = UUID.randomUUID().toString()
    private val seating = MutableStateFlow(Seating(listOf(Member(host.shown(), key = null, line = null)), game, rules, look))

    /** The last invite to this table, or until there is one, to where a game it resumed was played. */
    @Volatile
    var invite: String? = null
        private set

    private val said = MutableStateFlow(emptyList<Remark>())

    /** The chat, as the host's own player has it. */
    val chat = Chat(said) { say(host, it) }

    /** Where the host's own player stands. */
    val place: Flow<Place> = seating.map { now ->
        Place(now.game.name, now.names, Seat(0), now.dealt?.match?.links?.first(), now.away, now.guide, now.tonight.standings, now.dealt?.live?.kept?.id, now.look, now.ballot, now.night.goal)
    }.distinctUntilChanged()

    /** Each guest's name, and what opens their seat on any device while a game is on. */
    val passes: List<Pair<String, String>> get() = seating.value.members.filter { it.key != null }.map { it.name to it.pass }

    /** Takes note that [latest] lets friends elsewhere in from now on. */
    fun invited(latest: String) {
        invite = latest
        keepTable()
    }

    /** How many a game would be dealt to now. */
    val seated: Int get() = seating.value.withoutTheGone().members.size

    /** Deals a game to everyone still at the table, or answers false when the game does not take that many. */
    fun deal(): Boolean {
        val before = seating.getAndUpdate { if (canDeal(it)) dealt(it) else it }
        if (!canDeal(before)) return false

        begin()
        // Two taps on Deal would leave a game that nobody paused
        before.dealt?.end()

        return true
    }

    private fun begin() = seating.value.dealt?.match

    /** Nobody plays alone while the others may still be on their way back. */
    private fun canDeal(now: Seating) = now.open && now.withoutTheGone().members.size.let { it in now.game.players && (it > 1 || now.members.size == 1) }

    private fun dealt(now: Seating): Seating {
        val staying = now.withoutTheGone().withoutVotes().withAnotherGame()

        return staying.copy(dealt = Dealt { saved.keep(stock.deal(now.game, staying.members.size, now.rules, seeds()), staying.kept()) })
    }

    /**
     * Puts any game away and goes on with [live], which was played at a table of this device, or answers false when someone here has no seat
     * in it. Guests are known by name, and the seats of those not here are kept for them.
     */
    fun resume(live: LiveGame): Boolean {
        val resumed = seating.getAndUpdate { if (it.canResume(live)) it.resuming(live) else it }.canResume(live)

        if (resumed) {
            begin()
            invite = invite ?: live.kept.invite
            keepTable()
        }

        return resumed
    }

    private fun Seating.canResume(live: LiveGame) = open && live.kept.unseated(names).isEmpty()

    private fun Seating.resuming(live: LiveGame): Seating {
        val table = checkNotNull(live.kept.table)
        val here = members.drop(1).associateBy { it.name }
        val guests = table.members.drop(1).map { here[it.name] ?: Member(it.name, it.key, line = null, pass = it.pass, missed = true) }

        return withoutVotes().copy(
            members = members.take(1) + guests,
            game = live.kept.game,
            rules = live.kept.rules,
            dealt = Dealt { live },
            // A table that has had no night yet goes on with the one the game was part of
            night = if (night == Night() && table.id != id) table.night else night,
        ).withAnotherGame()
    }

    private fun Seating.kept() = KeptTable(id, members.map { KeptMember(it.name, it.key, it.pass) }, invite, night)

    private fun keepTable() = seating.value.run { dealt?.live?.seat?.invoke(kept()) }

    /** The host's own player needs no asking, with no line for a move to be on its way along. */
    private suspend fun hearOut(match: Int, rivals: Set<Seat>, upTo: Moment) =
        seating.value.members.filterIndexed { seat, _ -> Seat(seat) in rivals }.mapNotNull { it.line?.hearOut(match, upTo) }.joinAll()

    /** Counts a game that has ended, unless it was put away first. */
    private fun over(dealt: Dealt, outcome: Outcome, takings: Takings?) =
        seating.update { if (it.dealt === dealt) it.copy(night = it.night.with(Played(it.names, outcome, takings))) else it }

    /** Has everyone see the table in [look] from then on, in the middle of a game too. */
    fun wear(look: Map<String, String>) = seating.update { it.copy(look = look) }

    /** Plays the night for [goal] from then on, with the games already played counted too. */
    fun playFor(goal: Goal) = seating.update { it.copy(night = it.night.copy(goal = goal)) }

    /** Forgets how everyone has done tonight, and what it was played for. */
    fun clearBoard() = seating.update { it.copy(night = Night()) }

    /** Puts the game away, to be resumed, so that the table can change: guests may join again, and those whose lines dropped have gone. */
    fun pause() = seating.update { it.gathered() }

    /** Whether [kept] was last played at this table. */
    fun played(kept: KeptGame): Boolean = kept.table?.id == id

    /** As [pause], but the game ends. */
    fun gather() {
        seating.getAndUpdate { it.gathered() }.dealt?.end()
    }

    private fun Dealt.end() = saved.end(live.kept)

    private fun Seating.gathered() = withoutTheGone().copy(dealt = null)

    /** Puts any game away and plays [game] from then on, or answers false when it takes fewer than are at the table. */
    fun change(game: Game<*>, rules: Rules): Boolean {
        // Any other guest is turned away on its line
        fun Seating.staying() = gathered().run { copy(members = members.filter { it.line?.canShow(game) != false }) }
        fun Seating.fits() = staying().members.size <= game.players.last

        return seating.getAndUpdate { if (it.fits()) it.staying().withoutVotes().copy(game = game, rules = rules) else it }.fits()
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
            keepTable()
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
            return now.with(kept) { copy(key = if (key == join.key) key else fresh, line = line, missed = false) }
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
                line.connection.send(FromHost.Seated(now.game.name, now.names, Seat(seat), key, now.dealt?.number, now.away, now.guide, now.tonight.standings, now.look, now.ballot, moved, now.night.goal).written())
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
