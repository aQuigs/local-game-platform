package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.GamblingGame
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.seated
import com.sqftware.gamenight.table.wordsAfter
import kotlin.concurrent.Volatile
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.uuid.Uuid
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

private val BETWEEN_REMARKS = 250.milliseconds
internal val BETWEEN_STROKES = 60.milliseconds

/** How soon a guest that keeps up says that it has a view: half of that is for a line across the world, and half for what the guest holds it to show it at its pace. */
private val SOON = 1.seconds

/** How many more views a guest is sent before it has said so, until more is known of its line: as many as what moves by itself makes while one from some way off answers. */
private const val A_FEW = 8

/** The longest one that is behind is waited for, as one that never answers has to be shown how things are too. */
private val MOST_BEHIND = 10.seconds

/** How long nothing new has to come for a guest to be sent what it missed, which is longer than from step to step of what moves by itself. */
private val CALM = 300.milliseconds

/** The most of a drawing in one message, which a line takes even where everyone has drawn for long. */
private const val MOST_TOLD = 20_000

/** What a player is to be in the next game: on the [team] of that number, or on any where it has none, or one who [sitsOut]. */
@Serializable
data class Pick(val team: Int? = null, val sitsOut: Boolean = false)

/**
 * Where one device stands at a table of [players], in seat order, with no [game] until its host has picked one. [away] are the seats kept for guests whose lines have
 * dropped, and [standings] how everyone has done there tonight, which may be played for a [goal]. [match] tells the game dealt from any other, and is the
 * same each time the device comes back to it. Its house rules are [rules], by their keys, or null where the host's app does not say. [look] is how the host likes the table to look, in words only screens know.
 * [ballot] is what can be voted for while the table votes on its next game: every game that every app there can show. [watchers] are those here without a seat, in the order they are to
 * be seated, and the game on the table takes [free] more. A device with no [seat] is [watching] from that place in their line. [out] are those
 * of them who sit out, and take no seat until they or the host say or the game changes. [links] are to the seats played on the device,
 * none between games: its own, or on the host's, every seat of a game that is [played there][com.sqftware.gamenight.table.Game.isPlayedOnTheHost].
 * [teams] are those of the game on the table, if it has any, and [picks] the one that each of the [players] is then to be on, or null for any. The [host]
 * may be one of the [watchers], and is told who is too [broke] to bet at the game.
 */
data class Place(
    val game: String?,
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
    val out: Set<String> = emptySet(),
    val teams: Teams? = null,
    val picks: List<Int?> = emptyList(),
    val host: String = players.first(),
    val broke: List<String> = emptyList(),
    val rules: Map<String, String>? = null,
) {
    /** The team that too many picked, which no game is dealt with. */
    val overfull get() = teams?.overfull(picks)

    /** How many have to sit out before a game can be dealt, since the teams have no place for them. */
    val leftOver: Int get() = teams?.leftOver(players.size) ?: 0

    /** To its own seat. */
    val link get() = links.firstOrNull { it.seat == seat }

    val me get() = seat?.let { players[it.index] } ?: watchers[checkNotNull(watching)]

    /** Those watching who do not sit out, in the order they are to be seated. */
    val waiting get() = watchers - out

    /** Whether a device that watches is to be dealt into the next game. */
    val isNext get() = watching != null && me in waiting.take(free)

    /** Whether a device watches because its player sits out. */
    val sitsOut get() = watching != null && me in out
}

/** The most guests at a table who may watch at once: as many as a game may seat, so that the next, for fewer, turns none of them away. */
const val MOST_WATCHERS = MOST_SEATED

/** How a paused game would go on at a table: those here [seated] in it, those who would be [watching], and those it would turn away, [inTheWay] of it. */
data class Resumption(val seated: List<String> = emptyList(), val watching: List<String> = emptyList(), val inTheWay: List<String> = emptyList())

/**
 * A table of players gathered on the host's device, and the games they play, one after another, the first of which may be yet to be picked. The host's own player has seat 0, unless they sit out. A guest is
 * sent only where it stands and what its own seat may see, so nothing hidden from a player ever leaves this device. Each game is [saved].
 */
class Room(
    game: Game<*>?,
    host: String,
    rules: Rules = Rules.DEFAULT,
    private val seeds: () -> Long = Random::nextLong,
    look: Map<String, String> = emptyMap(),
    private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val pace: Pace = Pace.UNHURRIED,
    private val stock: Stock = Stock(),
    private val saved: SavedGames = SavedGames(),
) {
    private class Line(val connection: Connection, private val serving: CoroutineScope, private val clock: TimeSource) {
        private val calls = MutableStateFlow(0)
        private val unanswered = MutableStateFlow(emptyMap<Int, CompletableJob>())

        // The last view that the device was asked about, as a job that is over once it has said that it has it, and when that was
        private var asked: Job = Job().apply { complete() }
        private var askedAt = clock.markNow()
        // How many views it was sent since, and the most it may be
        private var since = 0
        private var mostSince = A_FEW

        /** The latest version of moves and views that the device on it knows, once that has said. */
        @Volatile
        var wire = TABLE_WIRE

        fun canShow(game: Game<*>?) = game == null || wire >= game.wire

        /** A game may come to show what is newer than it says, where no test has played it that far. */
        fun canShow(snapshot: Snapshot) = wire >= TABLE_WIRE || snapshot.wordsAfter(wire).isEmpty()

        /** What answers [asked] with [answer], which has no game to watch in an app that cannot read it packed, and is nothing where the app cannot show it at all. */
        fun answering(asked: Int, answer: Answer?): String {
            val known = answer?.takeIf { it.isKnownAt(wire) }

            return if (wire < REPLAYING) FromHost.ExampleFor(asked, known?.still).written() else FromHost.ExampleFor(asked, example = null, known?.packed).written()
        }

        /** Hears the guest out on what it did up to a moment, as a job that is over when it has answered or is waited for no longer. */
        fun hearOut(match: Int, upTo: Moment, atMost: Duration): Job = serving.launch {
            val call = calls.updateAndGet { it + 1 }
            val answer = Job().also { unanswered.update { all -> all + (call to it) } }

            withTimeoutOrNull(atMost) {
                connection.send(FromHost.Call(match, call, upTo).written())
                answer.join()
            }
            unanswered.update { it - call }
        }

        fun heard(call: Int) = unanswered.value[call]?.complete()

        /**
         * Once [version] of a match was sent, waits while the device is behind, so that the next it is sent is how things are by then, and
         * all in between never piles up on a line too slow for it. Where only its distance holds it up, it is sent twice as many ahead, and
         * where it is late, half as many, until a view finds it with all before.
         */
        suspend fun letCatchUp(match: Int, version: Int) {
            if (asked.isActive) {
                if (++since < mostSince && askedAt.elapsedNow() < SOON) return

                asked.join()
                mostSince = if (askedAt.elapsedNow() < SOON) mostSince * 2 else maxOf(mostSince / 2, 1)
            } else {
                mostSince = maxOf(mostSince, A_FEW)
            }

            asked = hearOut(match, Moment(version, after = 0), MOST_BEHIND)
            askedAt = clock.markNow()
            since = 0
        }

        /** Waits until the device has the last view that it was asked about. */
        suspend fun hasCaughtUp() = asked.join()

        /** Closes the line without waiting for it, however long that takes and whatever becomes of who asked. */
        fun hangUp() = serving.launch { connection.close() }
    }

    /**
     * The host has no [key], and no [line]. [votes] are the names of the games it would like next. The [pass] is for the host to give a
     * guest who comes back without the key, as in another browser. One who is [missed] has yet to come back since the game was resumed. The
     * [pick] is for the game on the table: one in line who [sitsOut] takes no seat until they or the host say, or the game changes.
     */
    private data class Member(
        val name: String,
        val key: String?,
        val line: Line?,
        val votes: Set<String> = emptySet(),
        val pass: String = Uuid.random().toString(),
        val missed: Boolean = false,
        val pick: Pick = Pick(),
    ) {
        val isHost get() = key == null

        val sitsOut get() = pick.sitsOut

        val here get() = isHost || line != null

        val canWatch get() = (line?.wire ?: WATCHING) >= WATCHING

        val isNudgeable get() = isHost || line != null && line.wire >= NUDGING

        fun canShow(game: Game<*>?) = line?.canShow(game) != false

        fun backIn() = copy(pick = pick.copy(sitsOut = false))
    }

    /** A game on the table. It is dealt, kept and run only once it is looked at, since a table that changes meanwhile is dealt to again. */
    private inner class Dealt(live: () -> LiveGame) {
        val live by lazy(live)

        /** Of its own at this table and the next it is resumed at. */
        val number get() = live.number

        val match by lazy {
            HostedMatch(this.live.match, clock, hearOut = { upTo, atMost -> hearOut(number, upTo, atMost) }, pace, isPutAway = { seating.value.dealt !== this }, onOver = { outcome, takings -> over(this, outcome, takings) }, this.live.log, away = { seating.value.away }, nudgeable = { seating.value.nudgeable })
        }
    }

    /**
     * Nobody joins or moves seat while a game is [dealt]: they watch it, and keep their place in line among the [watchers] until the next deal.
     * [voting] is on these games, where there is a vote. Once the host [seatsMore] than a game is meant for, the table does at every game from then on.
     */
    private data class Seating(
        val members: List<Member>,
        val game: Game<*>?,
        val rules: Rules,
        val look: Map<String, String>,
        val dealt: Dealt? = null,
        val open: Boolean = true,
        val night: Night = Night(),
        val voting: List<Game<*>>? = null,
        val watchers: List<Member> = emptyList(),
        val seatsMore: Boolean = false,
    ) {
        val names get() = members.map { it.name }

        val host get() = (members + watchers).first { it.isHost }

        /** The seat of the host's own player, or -1 while they watch. */
        val hostSeat get() = members.indexOfFirst { it.isHost }

        /** Those who watch and are here, as everyone else knows of them. */
        val inLine get() = watchers.filter { it.here }

        /** Those of them whom the host has a line to, of whom there may only be so many. */
        val watchingGuests get() = inLine.filterNot { it.isHost }

        val waiting get() = inLine.filterNot { it.sitsOut }

        val out get() = inLine.filter { it.sitsOut }.map { it.name }.toSet()

        val seats get() = game?.seated(seatsMore)?.last ?: MOST_SEATED

        val free get() = (seats - members.size).coerceAtLeast(0)

        /** Those who sit out are still at the table, and so are those waiting for a seat. */
        val tonight get() = night.among((members + inLine).filterNot { it.isHost }.map { it.name })

        /** Never a seat played on the host, which no line holds up. */
        val away get() = seatsWhere { !it.here }

        /** Those with a device of their own that hears a nudge. */
        val nudgeable get() = seatsWhere { it.isNudgeable }

        private fun seatsWhere(isSo: (Member) -> Boolean): Set<Seat> = if (isPlayedOnTheHost) emptySet() else members.indices.filter { isSo(members[it]) }.map(::Seat).toSet()

        /** Those here whose app cannot show the game, and those in line who cannot watch it or would be more watching than may. */
        val turnedAway get() = ((members + inLine).filterNot { it.canShow(game) } + inLine.filterNot { it.canWatch } + watchingGuests.drop(MOST_WATCHERS)).distinct()

        /** Its [rules], as they are played by as many as are at the table. */
        val played get() = game?.let { rules.playedBy(it, members.size) } ?: rules

        val isPlayedOnTheHost by lazy { game?.isPlayedOnTheHost(played) == true }

        val guide by lazy { game?.guide(played) ?: Guide() }

        /** As they will be with as many as the game takes, while fewer are at the table. */
        val teams get() = game?.run { teams(members.size.coerceIn(players), played) }

        /** The team of each member, or null for any, as where they picked one that there no longer is by other house rules. */
        val picks get() = teams?.run { members.map { member -> member.pick.team?.takeIf { it in names.indices } } }.orEmpty()

        /** Only games that every app here can show, or a vote could turn someone away. */
        val ballot get() = voting?.filter { game -> members.all { it.canShow(game) } }?.map { candidate ->
            Candidate(
                candidate.name, members.indices.filter { candidate.name in members[it].votes }.map(::Seat).toSet(), candidate.category.medium, candidate.players.first, candidate.players.last,
                candidate.isNiche, candidate.traits.length, candidate.traits.difficulty,
            )
        }

        /** What each member has to buy in with, on a night for money, which starts again once someone has won it. */
        val purses get() = tonight.unlessWon().purses(names)

        /** Those who have too little to bet with at the game. */
        val broke: List<String> get() {
            val least = (game as? GamblingGame<*>)?.leastToPlay(played) ?: return emptyList()
            val purses = purses ?: return emptyList()

            return names.filterIndexed { seat, _ -> purses[seat] < least }
        }

        fun seatOf(line: Line) = members.indexOfFirst { it.line === line }

        /** The seat whose moves come in on [line]: none of a game played on the host, which its guests only watch. */
        fun playedBy(line: Line) = seatOf(line).takeIf { it >= 0 && !isPlayedOnTheHost }?.let(::Seat)

        /** Whoever is on [line], with a seat or without. */
        fun memberOn(line: Line) = (members + watchers).firstOrNull { it.line === line }

        fun inLineFor(join: FromGuest.Join) = watchers.firstOrNull { !it.isHost && it.key == join.key }

        /**
         * A pass is good only during a game: between games, the device whose seat it took would come back as someone else. A guest who is
         * missed is known by name too, since their key may be to a table they have been at since, but not where another missed one shares it.
         */
        fun seatKeptFor(join: FromGuest.Join): Int {
            val guests = members.filterNot { it.isHost }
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

            // A vote may be called off, which is to cost nobody their seat
            return copy(members = members + seated.map { it.backIn() }, watchers = watchers - seated.toSet()).run { if (voting != null) this else withHostFirst() }
        }

        fun withHostFirst() = copy(members = members.sortedByDescending { it.isHost })

        /** Whoever picked what to be in another game than [next] has yet to in it. */
        fun List<Member>.readyFor(next: Game<*>) = if (next == game) this else map { it.copy(pick = Pick()) }

        /** Those the game has no seat for wait at the front of the line. */
        fun fitted() = copy(members = members.take(seats), watchers = members.drop(seats) + watchers)

        /** A guest whose line dropped during a game kept its seat only for that game. */
        fun withoutTheGone() = copy(members = members.filter { it.here })

        /** Only so many who watch and are gone keep their place in line, the last of them to come. */
        fun withoutTheLongGone() = copy(watchers = watchers - watchers.filterNot { it.here }.dropLast(MOST_WATCHERS).toSet())

        /** The next night starts once someone has won this one. */
        fun withAnotherGame() = copy(night = tonight.unlessWon())

        fun withoutVotes() = copy(members = members.map { it.copy(votes = emptySet()) }, voting = null)
    }

    private val id = Uuid.random().toString()
    // What the views of every match here are timed from
    private val opened = clock.markNow()
    private val seating = MutableStateFlow(Seating(listOf(Member(host.shown(), key = null, line = null)), game, rules, look))

    /** The last invite to this table, or until there is one, to where a game it resumed was played. */
    @Volatile
    var invite: String? = null
        private set

    private val said = MutableStateFlow(emptyList<Remark>())

    /** The chat, as the host's own player has it. */
    val chat = Chat(said) { say(host, it, seating.value.hostSeat) }

    /** Where the host's own player stands. */
    val place: Flow<Place> = seating.map { now ->
        val seat = now.hostSeat.takeIf { it >= 0 }?.let(::Seat)
        val links = now.dealt?.match?.run { if (now.isPlayedOnTheHost) links else listOf(seat?.let { links[it.index] } ?: watching) }

        Place(
            now.game?.name, now.names, seat, links.orEmpty(), now.away, now.guide, now.tonight.standings, now.dealt?.live?.kept?.id, now.look, now.ballot, now.tonight.goal,
            now.inLine.map { it.name }, now.free, now.inLine.indexOfFirst { it.isHost }.takeIf { it >= 0 }, now.out, now.teams, now.picks, now.host.name, now.broke,
            now.dealt?.live?.kept?.chosen,
        )
    }.distinctUntilChanged()

    /** An example of the table as it now is, for the guide to its game. */
    suspend fun example(): Example? = answer()?.example

    private suspend fun answer() = seating.value.run { game?.let { Examples.answer(it, played, members.size) } }

    /** Each guest's name, and what opens their seat on any device while a game is on. */
    val passes: List<Pair<String, String>> get() = seating.value.members.filter { it.key != null }.map { it.name to it.pass }

    /** Takes note that [latest] lets friends elsewhere in from now on. */
    fun invited(latest: String) {
        invite = latest
        keepTable()
    }

    /** Deals a game to everyone still at the table, or answers false when no game is picked, it does not take that many, more picked a team than may be on it, or someone is too broke to bet. */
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
    private fun canDeal(now: Seating) = now.open && now.gathered().settled().run {
        val isTeamedUp = teams?.overfull(picks) == null && (teams?.leftOver(members.size) ?: 0) == 0

        game != null && members.size in game.players && (members.size > 1 || now.members.size == 1) && isTeamedUp && broke.isEmpty()
    }

    private fun dealt(now: Seating): Seating {
        val (staying, teams) = now.gathered().settled().withoutVotes().withAnotherGame().run { copy(watchers = inLine) }.teamed()

        return staying.copy(dealt = Dealt { saved.keep(stock.deal(checkNotNull(now.game), staying.members.size, now.rules, seeds(), teams, staying.purses), staying.kept()) })
    }

    /** With everyone in a seat of their team's, and the team of each seat, in a game that has them. */
    private fun Seating.teamed(): Pair<Seating, List<Int>?> {
        val teams = teams ?: return this to null
        // Apart from the shuffles, for who is with whom to tell nothing about the cards
        val drawn = teams.drawn(picks, Random(seeds()))
        val order = teams.seated(drawn)

        return copy(members = order.map(members::get)) to order.map(drawn::get)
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
        Resumption(withoutTheGone().members.filterNot { it.isHost }.map { it.name }, inLine.map { it.name }, turnedAway.map { it.name })
    }

    private fun Seating.canResume(live: LiveGame) = open && seatedFor(live.kept).turnedAway.isEmpty()

    /** As [kept] would seat this table: its host if they played in it, its guests here by name, seats kept for the rest, and everyone else in line to watch. */
    private fun Seating.seatedFor(kept: KeptGame): Seating {
        val table = checkNotNull(kept.table)
        val (hosts, here) = (members + watchers).readyFor(kept.game).map { it.backIn() }.partition { it.isHost }
        // One who is gone is missed instead, since they may come back with another key
        val seated = table.members.map { member ->
            if (member.key == null) hosts.single() else here.firstOrNull { it.here && it.name == member.name } ?: Member(member.name, member.key, line = null, pass = member.pass, missed = true)
        }

        return copy(members = seated, watchers = hosts - seated.toSet() + here.filterNot { it.name in kept.guests }, game = kept.game, rules = kept.rules)
    }

    private fun Seating.resuming(live: LiveGame): Seating {
        val table = checkNotNull(live.kept.table)

        return seatedFor(live.kept).withoutVotes().copy(
            dealt = Dealt { live },
            // A table that has had no night yet goes on with the one the game was part of
            night = if (night == Night() && table.id != id) table.night else night,
            seatsMore = seatsMore || table.members.size > live.kept.game.usualMost,
        ).withAnotherGame()
    }

    private fun Seating.kept() = KeptTable(id, members.map { KeptMember(it.name, it.key, it.pass) }, invite, night, host.name)

    private fun keepTable() = seating.value.run { dealt?.live?.seat?.invoke(kept()) }

    /** The host's own player needs no asking, with no line for a move to be on its way along. */
    private suspend fun hearOut(match: Int, upTo: Map<Seat, Moment>, atMost: Duration) =
        seating.value.members.let { members -> upTo.mapNotNull { (seat, moment) -> members.getOrNull(seat.index)?.line?.hearOut(match, moment, atMost) } }.joinAll()

    /** Counts a game that has ended, unless it was put away first. */
    private fun over(dealt: Dealt, outcome: Outcome, takings: Takings?) =
        seating.update { if (it.dealt === dealt) it.copy(night = it.night.with(Played(it.names, outcome, takings))) else it }

    /** Has everyone see the table in [look] from then on, in the middle of a game too. */
    fun wear(look: Map<String, String>) = seating.update { it.copy(look = look) }

    /** Plays the night for [goal] from then on, with the games already played counted too. */
    fun playFor(goal: Goal) = seating.update { it.copy(night = it.tonight.playedFor(goal)) }

    /** Gives everyone so many dollars more, on a night for money, or for the next once someone has won it. */
    fun topUp(by: Int) = seating.update { it.copy(night = it.tonight.unlessWon().toppedUp(by)) }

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

    /** Has the table seat more than a game is meant for, or no longer, when those there is no seat for wait at the front of the line. */
    fun seatMore(isOn: Boolean) = seating.update { if (it.dealt == null) it.copy(seatsMore = isOn).fitted().settled() else it }

    /** How many [game] would be dealt to, were the table changed to it now. */
    fun seatedIn(game: Game<*>): Int = seating.value.changedTo(game).members.size

    /** Whether anyone here would sit [game] out, were the table changed to it now. */
    fun leavesOut(game: Game<*>): Boolean = seating.value.changedTo(game).inLine.isNotEmpty()

    /**
     * With [game] on the table: anyone whose app cannot show it is turned away on their line, those it has no seat for wait, and those
     * who sat out another game are back in line. Those in line take any seats it has left.
     */
    private fun Seating.changedTo(game: Game<*>) = gathered().run {
        copy(members = members.filter { it.canShow(game) }.readyFor(game), watchers = watchers.filter { it.canShow(game) }.readyFor(game))
    }.withoutVotes().copy(game = game).withHostFirst().fitted().settled()

    /** Puts any game away and has everyone vote on which of [games] to play next. Those who sat out vote too, and are back in. */
    fun takeVote(games: List<Game<*>>) = seating.update { it.gathered().copy(voting = games).settled() }

    /** Goes back to the lobby, and those the game has no seat for to the front of the line. The votes are kept, should the vote be taken again before the next deal. */
    fun callOffVote() = seating.update { it.copy(voting = null).fitted().settled() }

    /**
     * Between games, has [player] be what they [pick] in the game on the table. The seat of one who sits out goes to whoever is first in line, and
     * one who no longer does plays once there is a seat.
     */
    fun pick(player: String, pick: Pick) = seating.update { it.picked(player, pick) }

    /** Where there are no teams, who sits out is up to the host, but anyone who does may come back. */
    private fun Seating.asked(line: Line, picks: FromGuest.Picks): Seating {
        val guest = memberOn(line)

        return if (guest == null || picks.game != game?.name || teams == null && picks.pick.sitsOut) this else picked(guest.name, picks.pick)
    }

    private fun Seating.picked(player: String, pick: Pick): Seating {
        val seat = names.indexOf(player)
        val waiting = inLine.firstOrNull { it.name == player }

        return when {
            dealt != null -> this
            seat >= 0 && !pick.sitsOut -> with(seat) { copy(pick = pick) }
            seat >= 0 -> copy(members = members - members[seat], watchers = watchers + members[seat].copy(pick = pick)).settled()
            waiting != null -> watching(waiting) { copy(pick = pick) }.settled()
            else -> this
        }
    }

    /** The host's own player votes for [game], or no longer does. */
    fun vote(game: String, isFor: Boolean) = seating.update { it.voted(it.hostSeat, game, isFor) }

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
    fun close() = seating.update { it.copy(members = it.members.filter { member -> member.isHost }, watchers = it.watchers.filter { member -> member.isHost }, dealt = null, open = false) }

    /** Looks after one device's line until it goes down, or until the device is turned away. It is told the invite to where the table has [moved]. */
    suspend fun serve(connection: Connection, moved: Flow<String?> = flowOf(null)) = coroutineScope {
        val line = Line(connection, serving = this, clock)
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
                    is FromGuest.Confide -> inMatch(line, message.match) { confide(it, message.text, message.to) }
                    is FromGuest.Handle -> inMatch(line, message.match) { handle(it, message.handling) }
                    is FromGuest.Nudge -> inMatch(line, message.match) { nudge(it) }
                    is FromGuest.Use -> inMatch(line, message.match) { use(it, message.feature, message.after) }
                    is FromGuest.Vote -> seating.update { it.voted(it.seatOf(line), message.game, message.isFor) }
                    is FromGuest.Picks -> seating.update { it.asked(line, message) }
                    is FromGuest.Say -> seating.value.run { memberOn(line)?.let { say(it.name, message.text, seatOf(line)) } }
                    is FromGuest.Heard -> line.heard(message.call)
                    // Not for a stranger, for whom the host would replay a game
                    is FromGuest.AskExample -> if (seating.value.memberOn(line) != null) launch { connection.send(line.answering(message.asked, answer())) }
                    is FromGuest.AskOverview -> seating.value.run { memberOn(line)?.let { voting?.find { it.name == message.game } } }?.let { game ->
                        launch { connection.send(FromHost.OverviewOf(game.name, game.overview, Examples.glimpseOf(game)).written()) }
                    }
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
            seating.value.run { playedBy(line)?.let { dealt?.match?.comesBack(it) } }
            keepTable()
            heedAway()
        }

        return refusal
    }

    /**
     * Anyone let in while there is no seat for them watches, if their app can and there is room, as there must be for one coming back to
     * their place in line. Not someone who gives the name of a player at the table, who is most likely that player on another device.
     */
    private fun refusal(join: FromGuest.Join, now: Seating): Parting? = when {
        join.protocol != PROTOCOL || now.game?.let { join.wire < it.wire } == true -> Parting.OTHER_VERSION
        !now.open -> Parting.ENDED
        now.seatKeptFor(join) >= 0 || now.inLineFor(join)?.let { it.here || now.watchingGuests.size < MOST_WATCHERS } == true -> null
        now.dealt == null && now.free > 0 -> null
        join.wire < WATCHING || now.watchingGuests.size >= MOST_WATCHERS || now.names.any { it.isOf(join.name.shown()) } -> if (now.dealt != null) Parting.UNDER_WAY else Parting.FULL
        else -> null
    }

    private fun joined(join: FromGuest.Join, line: Line, now: Seating): Seating {
        // Made apart from the shuffles, so that the key a guest is given tells it nothing about the cards
        val fresh = Uuid.random().toString()
        val kept = now.seatKeptFor(join)
        if (kept >= 0) {
            // With one key between them, two devices would take the seat from each other for good
            return now.with(kept) { copy(key = if (key == join.key) key else fresh, line = line, missed = false) }
        }

        now.inLineFor(join)?.let { return now.watching(it) { copy(line = line) } }

        // In line, to be seated by whoever admits them while there is a seat for them
        return now.copy(watchers = now.watchers + Member(join.name.shown().toldFrom(now.names + now.watchers.map { it.name }), fresh, line))
    }

    /** Sends a line what the guest on it should hear. Once a guest is seated, nothing else but a call, the chat, what is said in private, what is drawn and who is nudged is sent on its line. */
    private suspend fun follow(line: Line, moved: Flow<String?>) {
        // The game last shown on this line, and which versions of it were, as far back as its last move is played again. One shown again, as whenever
        // the table changes or a hold ends, is no news
        var shown: Pair<HostedMatch, MutableStateFlow<Set<Int>>>? = null
        // As much of each drawing as was sent on this line, which a guest keeps for as long as it has the same place in the same game
        var told: Pair<SeatLink, MutableMap<Int, Int>>? = null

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
                // An older app would leave a table where nobody plays
                val names = if (line.wire < HOST_TOLD) now.names.ifEmpty { listOf(now.host.name) } else now.names
                val seated = FromHost.Seated(
                    now.game?.name.orEmpty(), names, Seat(maxOf(seat, 0)), key, now.dealt?.number, now.away, now.guide, now.tonight.standings, now.look, now.ballot, moved, now.tonight.goal, now.free,
                    now.inLine.map { it.name }, watching, now.out, now.teams, now.picks, now.host.name, now.dealt?.live?.kept?.chosen,
                )
                line.connection.send(seated.written())
                now.dealt?.run {
                    val link = now.playedBy(line)?.let { match.links[it.index] } ?: match.watching

                    coroutineScope {
                        var drawings: Job? = null
                        var missed: Job? = null
                        launch { relayConfidences(line, link) }
                        if (line.wire >= NUDGING) launch { link.nudges.collect { line.connection.send(FromHost.Nudges(it).written()) } }
                        link.snapshots.collect { seen ->
                            // What is new comes before what was missed
                            missed?.cancel()

                            val versions = shown?.takeIf { it.first === match }?.second ?: MutableStateFlow(emptySet())
                            val last = versions.value.maxOrNull()
                            val made = match.madeAt(seen)?.takeIf { last != null && seen.version > last }?.minus(opened)
                            if (line.canShow(seen)) line.connection.send(seen.showing(number, made, isFirst = last == null).written()) else line.connection.part(Parting.OTHER_VERSION)
                            // Not until it is sent, which a change of the table may cut short
                            shown = match to versions
                            val from = match.lately(link.seat).firstOrNull()?.version ?: seen.version
                            versions.update { all -> all.filterTo(mutableSetOf(seen.version)) { it >= from } }

                            // Only now, as a guest that was yet to be shown the game would drop what was drawn in it once the table changes
                            if (drawings == null) {
                                val sent = told?.takeIf { it.first === link } ?: (link to mutableMapOf<Int, Int>()).also { told = it }
                                drawings = launch { relayDrawings(line, link, sent.second) }
                            }

                            line.letCatchUp(number, seen.version)
                            missed = launch { relayMissed(line, number, versions) { match.lately(link.seat) } }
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

    /**
     * Sends a line what it was shown [lately] of a match before the last of the [versions] that it was sent, but for those, as [FromHost.Missed].
     * Only once the device has the rest and nothing new comes, and then a little at a time, each once it has the one before, or a slow line
     * would be slower for it.
     */
    private suspend fun relayMissed(line: Line, match: Int, versions: MutableStateFlow<Set<Int>>, lately: () -> List<Snapshot>) {
        if (line.wire < FILLING_IN) return

        line.hasCaughtUp()
        delay(CALM)

        val sent = versions.value
        for (part in lately().filter { it.version < sent.max() && it.version !in sent }.map { it.showing(match) }.inParts()) {
            line.connection.send(FromHost.Missed(match, part.packed()).written())
            versions.update { all -> all + part.map { it.version } }
            line.hearOut(match, Moment(part.last().version, after = 0), MOST_BEHIND).join()
        }
    }

    /** Keeps a line up with what is drawn, after as much of each drawing as was [sent] on it. */
    private suspend fun relayDrawings(line: Line, link: SeatLink, sent: MutableMap<Int, Int>) {
        link.drawings.conflate().collect { drawings ->
            for ((sketch, drawing) in drawings) {
                for (from in (sent[sketch] ?: 0) until drawing.size step MOST_TOLD) {
                    val more = drawing.done.subList(from, minOf(from + MOST_TOLD, drawing.size))
                    line.connection.send(FromHost.Drawn(sketch, from, more).written())
                    sent[sketch] = from + more.size
                    // Or a pencil would send more messages than a slow line can carry, and so cut it off
                    delay(BETWEEN_STROKES)
                }
            }
        }
    }

    /** Keeps a line up with what its seat hears in private. */
    private suspend fun relayConfidences(line: Line, link: SeatLink) = link.confidences.filterNotNull().conflate().collect {
        line.connection.send(FromHost.Confided(it).written())
        delay(BETWEEN_REMARKS)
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
