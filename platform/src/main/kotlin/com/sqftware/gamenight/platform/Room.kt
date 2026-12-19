package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.isFor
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
 * [ballot] is what can be voted for while the table votes on its next game: games for as many as the host says, if they say. [watchers] are those here without a seat, in the order they are to
 * be seated, and the game on the table takes [free] more. A device with no [seat] is [watching] from that place in their line. [out] are those
 * of them whom the host has sit out, who take no seat until the host says or the game changes. [links] are to the seats played on the device,
 * none between games: its own, or on the host's, every seat of a game that is [played there][com.sqftware.gamenight.table.Game.isPlayedOnTheHost].
 */
data class Place(
    val game: String,
    val players: List<String>,
    val seat: Seat?,
    val links: List<SeatLink>,
    val away: Set<Seat>,
    val guide: Guide,
    val standings: List<Standing> = emptyList(),
    val match: String? = null,
    val look: Map<String, String> = emptyMap(),
    val ballot: List<Candidate>? = null,
    val goal: Goal? = null,
    val watchers: List<String> = emptyList(),
    val free: Int = 0,
    val watching: Int? = null,
    val ballotFor: Int? = null,
    val out: Set<String> = emptySet(),
) {
    val host get() = players.first()

    /** To its own seat. */
    val link get() = links.firstOrNull { it.seat == seat }

    val me get() = seat?.let { players[it.index] } ?: watchers[checkNotNull(watching)]

    /** Those watching who do not sit out, in the order they are to be seated. */
    val waiting get() = watchers - out

    /** Whether a device that watches is to be dealt into the next game. */
    val isNext get() = watching != null && me in waiting.take(free)

    /** Whether a device watches because the host has it sit out. */
    val sitsOut get() = watching != null && me in out
}

/** The most at a table who may watch at once. */
const val MOST_WATCHERS = 8

/** How a paused game would go on at a table: those here [seated] in it, those who would be [watching], and those it would turn away, [inTheWay] of it. */
data class Resumption(val seated: List<String> = emptyList(), val watching: List<String> = emptyList(), val inTheWay: List<String> = emptyList())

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

        /** What answers [asked] with [answer], which is its still table alone in an app that cannot replay it, and nothing where the app cannot show it at all. */
        fun answering(asked: Int, answer: Answer?): String {
            if (answer != null && wire >= TABLE_WIRE) return exampleFor(asked, answer.written)

            val example = answer?.example?.let { if (wire < REPLAYING) Example(it.view, it.players) else it }
            return FromHost.ExampleFor(asked, example?.takeIf { shown -> shown.views.all { it.wordsAfter(wire).isEmpty() } }).written()
        }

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
     * guest who comes back without the key, as in another browser. One who is [missed] has yet to come back since the game was resumed. One in
     * line who [sitsOut] takes no seat until the host says, or the game changes.
     */
    private data class Member(
        val name: String,
        val key: String?,
        val line: Line?,
        val votes: Set<String> = emptySet(),
        val pass: String = UUID.randomUUID().toString(),
        val missed: Boolean = false,
        val sitsOut: Boolean = false,
    ) {
        val here get() = key == null || line != null

        val canWatch get() = (line?.wire ?: WATCHING) >= WATCHING

        fun canShow(game: Game<*>) = line?.canShow(game) != false

        fun backIn() = copy(sitsOut = false)
    }

    /** A game on the table. It is dealt, kept and run only once it is looked at, since a table that changes meanwhile is dealt to again. */
    private inner class Dealt(live: () -> LiveGame) {
        val live by lazy(live)

        /** So that a move made in one game can never be taken for a move in another, at this table or the next it is resumed at. */
        val number get() = live.kept.id.hashCode()

        val match by lazy {
            HostedMatch(this.live.match, clock, hearOut = { hearOut(number, it) }, pace, isPutAway = { seating.value.dealt !== this }, onOver = { outcome, takings -> over(this, outcome, takings) }, this.live.log, away = { seating.value.away })
        }
    }

    /** The number of players a host has said a vote is on games for, where null is every game. */
    private data class Chosen(val players: Int?)

    /**
     * Nobody joins or moves seat while a game is [dealt]: they watch it, and keep their place in line among the [watchers] until the next deal.
     * [voting] is on these games, where there is a vote.
     */
    private data class Seating(
        val members: List<Member>,
        val game: Game<*>,
        val rules: Rules,
        val look: Map<String, String>,
        val dealt: Dealt? = null,
        val open: Boolean = true,
        val night: Night = Night(),
        val voting: List<Game<*>>? = null,
        val watchers: List<Member> = emptyList(),
        val chosen: Chosen? = null,
    ) {
        val names get() = members.map { it.name }

        /** How many players the games voted on are for: as many as are seated, until the host has [chosen]. Null is every game. */
        val ballotFor get() = if (chosen == null) members.size else chosen.players

        /** Those who watch and are here, as everyone else knows of them. */
        val inLine get() = watchers.filter { it.here }

        val waiting get() = inLine.filterNot { it.sitsOut }

        val out get() = inLine.filter { it.sitsOut }.map { it.name }.toSet()

        val free get() = (game.players.last - members.size).coerceAtLeast(0)

        /** Those who sit out are still at the table, and so are those waiting for a seat. */
        val tonight get() = night.among(names + inLine.map { it.name })

        /** Never a seat played on the host, which no line holds up. */
        val away get() = if (game.isPlayedOnTheHost) emptySet() else members.indices.filterNot { members[it].here }.map(::Seat).toSet()

        /** Those here whose app cannot show the game, and those in line who cannot watch it or would be more watching than may. */
        val turnedAway get() = ((members + inLine).filterNot { it.canShow(game) } + inLine.filterNot { it.canWatch } + inLine.drop(MOST_WATCHERS)).distinct()

        /** Its [rules], as they are played by as many as are at the table. */
        val played get() = rules.fitted(game.options, members.size)

        val guide get() = game.guide(played)

        /** Only games for as many as [ballotFor] says, if it says, and that every app here can show, or a vote could turn someone away. */
        val ballot get() = voting?.filter { game -> game.isFor(ballotFor) && members.all { it.canShow(game) } }?.map { candidate ->
            Candidate(candidate.name, members.indices.filter { candidate.name in members[it].votes }.map(::Seat).toSet(), candidate.category.medium)
        }

        fun seatOf(line: Line) = members.indexOfFirst { it.line === line }

        /** The seat whose moves come in on [line]: none of a game played on the host, which its guests only watch. */
        fun playedBy(line: Line) = seatOf(line).takeIf { it >= 0 && !game.isPlayedOnTheHost }?.let(::Seat)

        /** Whoever is on [line], with a seat or without. */
        fun memberOn(line: Line) = (members + watchers).firstOrNull { it.line === line }

        fun inLineFor(join: FromGuest.Join) = watchers.firstOrNull { it.key == join.key }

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

        fun watching(watcher: Member, change: Member.() -> Member) = copy(watchers = watchers.map { if (it === watcher) it.change() else it })

        /** Between games, those who watch and are here take the free seats in turn, unless they sit out, and all of them while the table votes. */
        fun settled(): Seating {
            if (dealt != null) return this

            val seated = if (voting != null) inLine else waiting.take(free)

            return copy(members = members + seated.map { it.backIn() }, watchers = watchers - seated.toSet())
        }

        /** Those the game has no seat for wait at the front of the line. */
        fun fitted() = copy(members = members.take(game.players.last), watchers = members.drop(game.players.last) + watchers)

        /** A guest whose line dropped during a game kept its seat only for that game. */
        fun withoutTheGone() = copy(members = members.filter { it.here })

        /** Only so many who watch and are gone keep their place in line, the last of them to come. */
        fun withoutTheLongGone() = copy(watchers = watchers - watchers.filterNot { it.here }.dropLast(MOST_WATCHERS).toSet())

        /** The next night starts once someone has won this one. */
        fun withAnotherGame() = copy(night = tonight.unlessWon())

        fun withoutVotes() = copy(members = members.map { it.copy(votes = emptySet()) }, voting = null)
    }

    private val id = UUID.randomUUID().toString()
    // What the views of every match here are timed from
    private val opened = clock.markNow()
    private val seating = MutableStateFlow(Seating(listOf(Member(host.shown(), key = null, line = null)), game, rules, look))

    /** The last invite to this table, or until there is one, to where a game it resumed was played. */
    @Volatile
    var invite: String? = null
        private set

    private val said = MutableStateFlow(emptyList<Remark>())

    /** The chat, as the host's own player has it. */
    val chat = Chat(said) { say(host, it, seat = 0) }

    /** Where the host's own player stands. */
    val place: Flow<Place> = seating.map { now ->
        Place(
            now.game.name, now.names, Seat(0), now.dealt?.match?.links?.let { if (now.game.isPlayedOnTheHost) it else it.take(1) }.orEmpty(), now.away, now.guide, now.tonight.standings, now.dealt?.live?.kept?.id, now.look, now.ballot, now.night.goal,
            now.inLine.map { it.name }, now.free, ballotFor = now.ballotFor.takeIf { now.voting != null }, out = now.out,
        )
    }.distinctUntilChanged()

    /** An example of the table as it now is, for the guide to its game. */
    suspend fun example(): Example? = answer()?.example

    private suspend fun answer() = seating.value.run { Examples.answer(game, played, members.size) }

    /** Each guest's name, and what opens their seat on any device while a game is on. */
    val passes: List<Pair<String, String>> get() = seating.value.members.filter { it.key != null }.map { it.name to it.pass }

    /** Takes note that [latest] lets friends elsewhere in from now on. */
    fun invited(latest: String) {
        invite = latest
        keepTable()
    }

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
    private fun canDeal(now: Seating) = now.open && now.gathered().settled().members.size.let { it in now.game.players && (it > 1 || now.members.size == 1) }

    private fun dealt(now: Seating): Seating {
        val staying = now.gathered().settled().withoutVotes().withAnotherGame().run { copy(watchers = inLine) }

        return staying.copy(dealt = Dealt { saved.keep(stock.deal(now.game, staying.members.size, now.rules, seeds()), staying.kept()) })
    }

    /**
     * Puts any game away and goes on with [live], which was played at a table of this device, or answers false when anyone is in the way of
     * its [resumption]. Guests are known by name, and the seats of those not here are kept for them.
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

    /** How [kept], played at a table of this device, would go on here. */
    fun resumption(kept: KeptGame): Resumption = seating.value.seatedFor(kept).run {
        Resumption(withoutTheGone().names.drop(1), inLine.map { it.name }, turnedAway.map { it.name })
    }

    private fun Seating.canResume(live: LiveGame) = open && seatedFor(live.kept).turnedAway.isEmpty()

    /** As [kept] would seat this table: its guests here by name, seats kept for the rest, and everyone else in line to watch. */
    private fun Seating.seatedFor(kept: KeptGame): Seating {
        val here = (members.drop(1) + watchers).map { it.backIn() }
        // One who is gone is missed instead, since they may come back with another key
        val guests = checkNotNull(kept.table).members.drop(1).map { guest ->
            here.firstOrNull { it.here && it.name == guest.name } ?: Member(guest.name, guest.key, line = null, pass = guest.pass, missed = true)
        }

        return copy(members = members.take(1) + guests, watchers = here.filterNot { it.name in kept.guests }, game = kept.game, rules = kept.rules)
    }

    private fun Seating.resuming(live: LiveGame): Seating {
        val table = checkNotNull(live.kept.table)

        return seatedFor(live.kept).withoutVotes().copy(
            dealt = Dealt { live },
            // A table that has had no night yet goes on with the one the game was part of
            night = if (night == Night() && table.id != id) table.night else night,
        ).withAnotherGame()
    }

    private fun Seating.kept() = KeptTable(id, members.map { KeptMember(it.name, it.key, it.pass) }, invite, night)

    private fun keepTable() = seating.value.run { dealt?.live?.seat?.invoke(kept()) }

    /** The host's own player needs no asking, with no line for a move to be on its way along. */
    private suspend fun hearOut(match: Int, upTo: Map<Seat, Moment>) =
        seating.value.members.let { members -> upTo.mapNotNull { (seat, moment) -> members.getOrNull(seat.index)?.line?.hearOut(match, moment) } }.joinAll()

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
    fun pause() = seating.update { it.gathered().settled() }

    /** Has a game that holds for those whose lines have dropped go on without them. */
    fun goOnWithout(seats: Set<Seat>) = seating.value.dealt?.match?.goOnWithout(seats)

    /** Whether [kept] was last played at this table. */
    fun played(kept: KeptGame): Boolean = kept.table?.id == id

    /** As [pause], but the game ends. */
    fun gather() {
        seating.getAndUpdate { it.gathered().settled() }.dealt?.end()
    }

    private fun Dealt.end() = saved.end(live.kept)

    private fun Seating.gathered() = withoutTheGone().copy(dealt = null)

    /** Puts any game away and plays [game] from then on. */
    fun change(game: Game<*>, rules: Rules) = seating.update { it.changedTo(game).copy(rules = rules) }

    /** Plays [game] by [rules] from its next deal, and answers whether it does: not once another game is on the table or this one is dealt. */
    fun rule(game: Game<*>, rules: Rules): Boolean {
        fun Seating.isFor() = this.game == game && dealt == null

        return seating.getAndUpdate { if (it.isFor()) it.copy(rules = rules) else it }.isFor()
    }

    /** How many [game] would be dealt to, were the table changed to it now. */
    fun seatedIn(game: Game<*>): Int = seating.value.changedTo(game).members.size

    /** Whether anyone here would sit [game] out, were the table changed to it now. */
    fun leavesOut(game: Game<*>): Boolean = seating.value.changedTo(game).inLine.isNotEmpty()

    /**
     * With [game] on the table: anyone whose app cannot show it is turned away on their line, those it has no seat for wait, and those
     * who sat out another game are back in line. Those in line take any seats it has left.
     */
    private fun Seating.changedTo(game: Game<*>) = gathered().run {
        val showing = watchers.filter { it.canShow(game) }

        copy(members = members.filter { it.canShow(game) }, watchers = if (game == this.game) showing else showing.map { it.backIn() })
    }.withoutVotes().copy(game = game).fitted().settled()

    /**
     * Puts any game away and has everyone vote on which of [games] to play next, of those for as many as are seated until [filterBallot] says
     * otherwise. Those who sat out vote too, and are back in.
     */
    fun takeVote(games: List<Game<*>>) = seating.update { it.gathered().copy(voting = games, chosen = null).settled() }

    /** Has the vote be on games for so many [players], or on every game where that is null. */
    fun filterBallot(players: Int?) = seating.update { it.copy(chosen = Chosen(players)) }

    /** Goes back to the lobby, and those the game has no seat for to the front of the line. The votes are kept, should the vote be taken again before the next deal. */
    fun callOffVote() = seating.update { it.copy(voting = null).fitted() }

    /**
     * Between games, has the guest called [player] sit out the game on the table, whose seat goes to whoever is first in line, or [out] false,
     * play it again once there is a seat. The host's own player always plays.
     */
    fun sitOut(player: String, out: Boolean) = seating.update { now ->
        val guest = (now.members.drop(1) + now.inLine).firstOrNull { it.name == player }

        when {
            now.dealt != null || guest == null -> now
            out && guest in now.members -> now.copy(members = now.members - guest, watchers = now.watchers + guest.copy(sitsOut = true)).settled()
            !out && guest.sitsOut -> now.watching(guest) { backIn() }.settled()
            else -> now
        }
    }

    /** The host's own player votes for [game], or no longer does. */
    fun vote(game: String, isFor: Boolean) = seating.update { it.voted(seat = 0, game, isFor) }

    private fun Seating.voted(seat: Int, game: String, isFor: Boolean): Seating =
        if (seat < 0 || voting.orEmpty().none { it.name == game }) this else with(seat) { copy(votes = if (isFor) votes + game else votes - game) }

    /** What a [seat] says during a game may be a move in it too, as in Mao. One who watches has no seat, and makes no move. */
    private fun say(by: String, text: String, seat: Int) {
        said.update { it.saying(by, text) }
        if (text.isNotBlank() && seat >= 0) seating.value.dealt?.match?.use(Seat(seat), Feature.CHAT)
    }

    /**
     * Sends everyone home, and lets nobody in from then on. Each line is told and closed by whatever is serving it, so
     * that one guest who has stopped listening holds nobody else up.
     */
    fun close() = seating.update { it.copy(members = it.members.take(1), watchers = emptyList(), dealt = null, open = false) }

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
                    is FromGuest.Use -> inMatch(line, message.match) { use(it, message.feature, message.after) }
                    is FromGuest.Vote -> seating.update { it.voted(it.seatOf(line), message.game, message.isFor) }
                    is FromGuest.Say -> seating.value.run { memberOn(line)?.let { say(it.name, message.text, seatOf(line)) } }
                    is FromGuest.Heard -> line.heard(message.call)
                    // Not for a stranger, for whom the host would replay a game
                    is FromGuest.AskExample -> if (seating.value.memberOn(line) != null) launch { connection.send(line.answering(message.asked, answer())) }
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
        val before = seating.getAndUpdate { if (refusal(join, it) == null) joined(join, line, it).settled() else it }
        val refusal = refusal(join, before)

        if (refusal == null) {
            (before.members.getOrNull(before.seatKeptFor(join)) ?: before.inLineFor(join))?.line?.hangUp()
            keepTable()
            seating.value.run { playedBy(line)?.let { dealt?.match?.comesBack(it) } }
            heedAway()
        }

        return refusal
    }

    /**
     * Anyone let in while there is no seat for them watches, if their app can and there is room, as there must be for one coming back to
     * their place in line. Not someone who gives the name of a player at the table, who is most likely that player on another device.
     */
    private fun refusal(join: FromGuest.Join, now: Seating): Parting? = when {
        join.protocol != PROTOCOL || join.wire < now.game.wire -> Parting.OTHER_VERSION
        !now.open -> Parting.ENDED
        now.seatKeptFor(join) >= 0 || now.inLineFor(join)?.let { it.here || now.inLine.size < MOST_WATCHERS } == true -> null
        now.dealt == null && now.free > 0 -> null
        join.wire < WATCHING || now.inLine.size >= MOST_WATCHERS || now.names.any { it.isOf(join.name.shown()) } -> if (now.dealt != null) Parting.UNDER_WAY else Parting.FULL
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

        now.inLineFor(join)?.let { return now.watching(it) { copy(line = line) } }

        // In line, to be seated by whoever admits them while there is a seat for them
        return now.copy(watchers = now.watchers + Member(join.name.shown().toldFrom(now.names + now.watchers.map { it.name }), fresh, line))
    }

    /** Sends a line what the guest on it should hear. Once a guest is seated, nothing else but a call, the chat and what is drawn is sent on its line. */
    private suspend fun follow(line: Line, moved: Flow<String?>) {
        // The game and version last shown on this line, since one shown again, as whenever the table changes or a hold ends, is no news
        var shown: Pair<HostedMatch, Int>? = null

        seating.combine(moved, ::Pair).collectLatest { (now, moved) ->
            val seat = now.seatOf(line)
            val watching = now.inLine.indexOfFirst { it.line === line }.takeIf { it >= 0 }
            val member = now.members.getOrNull(seat) ?: now.inLine.getOrNull(watching ?: -1)
            val key = member?.key

            if (!now.open) {
                line.connection.part(Parting.ENDED)
            } else if (!line.canShow(now.game) || watching != null && member?.canWatch == false) {
                // An app from before watching would take a place in line for the host's seat
                line.connection.part(Parting.OTHER_VERSION)
            } else if (key != null) {
                val seated = FromHost.Seated(
                    now.game.name, now.names, Seat(maxOf(seat, 0)), key, now.dealt?.number, now.away, now.guide, now.tonight.standings, now.look, now.ballot, moved, now.night.goal, now.free,
                    now.inLine.map { it.name }, watching, now.out,
                )
                line.connection.send(seated.written())
                now.dealt?.run {
                    val link = now.playedBy(line)?.let { match.links[it.index] } ?: match.watching

                    coroutineScope {
                        launch { relayDrawings(line, link) }
                        link.snapshots.collect { seen ->
                            val last = shown?.takeIf { it.first === match }?.second
                            val made = match.madeAt(seen)?.takeIf { last != null && seen.version > last }?.minus(opened)
                            if (line.canShow(seen)) line.connection.send(seen.showing(number, made, isFirst = last == null).written()) else line.connection.part(Parting.OTHER_VERSION)
                            // Not until it is sent, which a change of the table may cut short
                            shown = match to seen.version
                        }
                    }
                }
            }
        }
    }

    /** Keeps a line up with the chat, once the guest on it is seated. */
    private suspend fun relay(line: Line) {
        seating.first { it.memberOn(line) != null }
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
        val seat = now.playedBy(line)

        if (match != null && seat != null) {
            match.act(seat)
        }
    }

    /** A guest whose line drops gives up its seat, unless a game is dealt: then the seat is kept for it to come back to. One who watches keeps their place in line. */
    private fun gone(line: Line) {
        seating.update { now ->
            val seat = now.seatOf(line)
            val watcher = now.watchers.firstOrNull { it.line === line }

            when {
                watcher != null -> now.watching(watcher) { copy(line = null) }.withoutTheLongGone()
                seat < 0 -> now
                now.dealt == null -> now.copy(members = now.members - now.members[seat]).settled()
                else -> now.with(seat) { copy(line = null) }
            }
        }
        heedAway()
    }

    private fun heedAway() = seating.value.dealt?.match?.awayChanged()

    private suspend fun Connection.part(why: Parting) {
        send(FromHost.Parted(why).written())
        close()
    }
}
