package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stand
import com.sqftware.gamenight.table.read
import com.sqftware.gamenight.table.withThoseSince
import com.sqftware.gamenight.table.written
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlin.uuid.Uuid
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

/**
 * The table called [id], where a game that is kept was last played, with its [members] in seat order, the last [invite] to it, the [night] until then and
 * the name of its [host], who may have watched, or null where a version from before they could kept it.
 */
@Serializable
internal data class KeptTable(val id: String, val members: List<KeptMember>, val invite: String? = null, val night: Night = Night(), val host: String? = null)

// Other versions of the app may have written more, and a state may have any number in it
private val format = Json {
    ignoreUnknownKeys = true
    allowSpecialFloatingPointValues = true
}

/** Only the host has no [key]. */
@Serializable
internal data class KeptMember(val name: String, val key: String?, val pass: String)

/**
 * A game dealt on this device that is not over. It is played at a [table], each at a device of their own, or on this device alone, with the
 * [names] of those who gave one.
 */
class KeptGame internal constructor(
    val id: String,
    val game: Game<*>,
    val players: Int,
    val rules: Rules,
    val names: Map<Seat, String>,
    internal val table: KeptTable?,
    val lastPlayed: Instant = Clock.System.now(),
    private val dealt: Map<String, String> = game.options.written(rules),
) {
    /**
     * What it was [dealt] by of each house rule, by its key, where a choice that is not for so many [players] has given way. An update may have added a rule since, or
     * taken out a choice, for which it goes on by the default, but was not played by that all along.
     */
    val played: Map<String, String> get() {
        val now = game.options.written(rules)
        val fitted = game.options.written(rules.fitted(game.options, players))

        return dealt.mapValues { (key, choice) -> if (now[key] == choice) fitted.getValue(key) else choice }
    }

    /** What its host was called at the table, or null where it has none. */
    val host: String? get() = table?.run { host ?: members.first().name }

    /** Everyone else at its table. */
    val guests: List<String> get() = table?.members.orEmpty().filter { it.key != null }.map { it.name }

    /** The last invite to its table, if friends elsewhere were let in there. */
    val invite: String? get() = table?.invite
}

/** A [kept] game as it goes on: from its deal, or from where it was left. An update may have put it [back] to a state of its own so many times. */
class LiveGame internal constructor(
    val kept: KeptGame,
    internal val match: Match<*>,
    internal val log: GameLog,
    private val back: Int,
    internal val seat: (KeptTable) -> Unit,
) {
    /** So that a move made in one game can never be taken for a move in another, nor for one in this before its versions were counted afresh. */
    internal val number: Int get() = kept.id.hashCode() + back

    /** Runs it on this device alone, and answers with a link to each of its seats. Nothing happens by itself once it [isPutAway]. */
    fun hosted(pace: Pace = Pace.UNHURRIED, clock: TimeSource.WithComparableMarks = TimeSource.Monotonic, isPutAway: () -> Boolean = { false }): List<SeatLink> =
        HostedMatch(match, clock, pace = pace, isPutAway = isPutAway, changes = log).links
}

/**
 * Keeps every game dealt on this device in one of its [journals], if it has any, until it is over or ended, so that it can go on after it was
 * paused, or the app was closed or killed. It is kept as its deal and each step since, and read by playing it again.
 *
 * Its last state is kept in one of the [stands] too, written in [scope] no oftener than so far [apart], as an update may play those steps another
 * way. Then the game goes on from that state by the rules of the update, and only what was known of it before is lost: the log, the last move to see
 * again and the numbers at its end. None is ended because this version cannot go on with it, for a later one may.
 */
class SavedGames(
    private val journals: Journals? = null,
    private val games: List<Game<*>> = emptyList(),
    private val stands: Journals? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val apart: Duration = 3.seconds,
) {
    /** The first line. */
    @Serializable
    private data class Dealt(val game: String, val players: Int, val rules: Map<String, String>, val seed: Long, val had: List<String>, val teams: List<Int>? = null, val purses: List<Int>? = null)

    /** Any line after it. */
    @Serializable
    private sealed interface Line

    /** Who plays, as in [KeptGame]. The last one holds, since a guest may be given a new key when it comes back. */
    @Serializable
    @SerialName("seated")
    private data class Seated(val names: Map<Seat, String>, val table: KeptTable?) : Line

    /** What the steps after it go on from in place of the deal, for the so many-th [time]. */
    @Serializable
    @SerialName("stood")
    private data class Stood(val stand: Stand, val time: Int) : Line

    /** The [step] is left as it was written, for one that this version no longer knows. Its [state] tells what it led to from any other. It came so many milliseconds [after] the one before, in which they [drew] that on each sketch. */
    @Serializable
    @SerialName("came")
    private data class Came(val step: JsonElement, val state: Int, val after: Long = 0, val drew: Map<Int, List<Int>> = emptyMap()) : Line

    /** What was [drew]n on each sketch without another state, since a line last told of any. */
    @Serializable
    @SerialName("drew")
    private data class Drew(val drew: Map<Int, List<Int>>) : Line

    /** The [stand] that so many [steps] of the journal led to, since an update put it back for the so many-th [time]. */
    @Serializable
    private data class Last(val time: Int, val steps: Int, val stand: Stand)

    private val writing = SynchronizedObject()
    private val writers = mutableMapOf<String, Writer>()

    // Apart from that of the journals, since a game waits for those as it is played, and a stand takes longer to write
    private val standing = SynchronizedObject()

    /** Writes down the game called [id] until another does, since a game may run on for a moment after it was left. */
    private inner class Writer(private val id: String) {
        private val last = Channel<() -> Last>(Channel.CONFLATED)
        private val isWriting get() = synchronized(writing) { writers[id] === this }

        init {
            synchronized(writing) { writers.put(id, this) }?.last?.close()

            scope.launch {
                for (state in last) {
                    // Whatever is wrong with it, the game goes on, and its steps are kept
                    runCatching { format.encodeToString(state()) }.getOrNull()?.let { line -> synchronized(standing) { if (isWriting) stands?.get(id)?.replace(listOf(line)) } }
                    delay(apart)
                }
            }
        }

        fun add(dealt: Dealt) = write { add(format.encodeToString(dealt)) }

        /** Answers whether it is in the journal now. */
        fun add(line: Line): Boolean = write { add(format.encodeToString(line)) } == true

        /** Keeps [match], which so many [steps] led to, apart from whoever plays it, since one that rolls on may come to many states a second. */
        fun keep(match: Match<*>, time: Int, steps: Int) {
            if (stands != null) last.trySend { Last(time, steps, match.stand()) }
        }

        fun end() {
            val wasWriting = write {
                clear()
                writers -= id
            } != null
            last.close()
            // One may be being written
            if (wasWriting) scope.launch { synchronized(standing) { stands?.get(id)?.clear() } }
        }

        private fun <T> write(change: Journal.() -> T): T? = synchronized(writing) { if (isWriting) journals?.get(id)?.change() else null }
    }

    /** Keeps the game of [deal], played on this device by those with these [names]. */
    fun keep(deal: Deal<*>, names: Map<Seat, String>): LiveGame = keep(deal, Seated(names, table = null))

    internal fun keep(deal: Deal<*>, table: KeptTable): LiveGame = keep(deal, Seated(emptyMap(), table))

    private fun keep(deal: Deal<*>, seated: Seated): LiveGame {
        val kept = deal.run { KeptGame(Uuid.random().toString(), game, players, rules, seated.names, seated.table) }
        val writer = Writer(kept.id)
        writer.add(deal.run { Dealt(game.name, players, game.options.written(rules), seed, had, teams, purses) })
        writer.add(seated)

        return Track(kept, writer, deal.match.atHome(kept)).live()
    }

    /** The games that are not over, the last one played first. */
    fun unfinished(): List<KeptGame> = synchronized(writing) { journals?.addedTo.orEmpty() }.mapNotNull { (id, lastPlayed) ->
        // Whatever is wrong with what another version of the app wrote, no game can go on from it
        runCatching { kept(id, lastPlayed) }.getOrNull()
    }.sortedByDescending { it.lastPlayed }

    /**
     * Goes on with [kept], and whatever still runs it here is kept no longer: from where its steps lead, or, where an update has them lead
     * elsewhere, from its last state. Null where this version can do neither, with all that is kept of it left as it was.
     */
    fun resume(kept: KeptGame): LiveGame? {
        val writer = Writer(kept.id)
        val saved = runCatching { Saved(kept, read(kept.id)) }.getOrNull() ?: return null

        return runCatching { saved.playedAgain(writer)?.live() }.getOrNull() ?: runCatching { saved.putBack(writer)?.live() }.getOrNull()
    }

    fun end(kept: KeptGame) = Writer(kept.id).end()

    private fun read(id: String) = synchronized(writing) { journals?.get(id)?.read().orEmpty() }

    /** Makes out no step, of which a long game has thousands. */
    private fun kept(id: String, lastPlayed: Instant): KeptGame {
        val lines = read(id)
        val dealt = format.decodeFromString<Dealt>(lines.first())
        val game = checkNotNull(games.called(dealt.game))
        val (names, table) = lines.asReversed().firstNotNullOf { line -> line.takeIf { it.startsWith("""{"type":"seated"""") }?.asLine() as Seated? }

        val rules = game.options.withThoseSince(dealt.rules)

        return KeptGame(id, game, dealt.players, game.options.read(rules::get), names, table, lastPlayed, rules)
    }

    /** Null for one that this version cannot read, or that was not written whole. */
    private fun String.asLine(): Line? = runCatching { format.decodeFromString<Line>(this) }.getOrNull()

    /** What the [lines] of [kept] say, and the last state beside them. */
    private inner class Saved(private val kept: KeptGame, private val lines: List<String>) {
        private val told = lines.drop(1).map { it.asLine() }

        /** By what it came, or null for what that was when it cannot be read. */
        private val came = told.filter { it == null || it is Came }

        /** What an update has put it back to, if any did. */
        private val stood = told.filterIsInstance<Stood>().firstOrNull()
        private val time = stood?.time ?: 0

        /** Null for one from before it was put back to [stood]. */
        private val last: Last? = synchronized(standing) { stands?.get(kept.id)?.read()?.singleOrNull() }
            ?.let { runCatching { format.decodeFromString<Last>(it) }.getOrNull() }
            ?.takeIf { it.time == time }

        /** By each step it came by, or null where those do not lead to the state they did. */
        fun playedAgain(writer: Writer): Track? {
            // Some of its steps cannot be read, or were never written, or were lost as the phone went off
            if (null in told || last != null && last.steps > came.size) return null

            val start = stood?.let { from(it.stand) } ?: format.decodeFromString<Dealt>(lines.first()).run { Deal(kept.game, players, kept.rules, seed, had, teams, purses).match.atHome(kept) }
            val track = Track(kept, writer, start, time)
            var atLast = start

            for (line in told.filterNotNull()) {
                track.follow(line)
                if (track.steps == last?.steps) atLast = track.match
            }

            // An update may have the same state read another way, but no steps tell of one that could not be written among them
            val isAsKept = last?.let { runCatching { from(it.stand) }.getOrNull() }?.let { it.state == atLast.state } ?: (came.isEmpty() || (came.last() as Came).state == track.match.fingerprint)

            return track.takeIf { isAsKept }
        }

        /** To its last state, and on by the steps since that was written for as long as this version has them. From then on it is kept as from there. */
        fun putBack(writer: Writer): Track? {
            // Never to an older one where the last cannot be read, since a later version may
            var match = from((last?.stand ?: stood?.stand) ?: return null)
            for (line in came.drop(last?.steps ?: 0)) {
                match = runCatching { (line as Came).made().onto(match) }.getOrNull()?.takeIf { it.outcome == null } ?: break
            }

            val now = Stood(match.stand(), time + 1)
            val drew = told.mapNotNull { if (it is Came) it.drew else (it as? Drew)?.drew }.filter { it.isNotEmpty() }.map(::Drew)
            val track = Track(kept, writer, from(now.stand), now.time).apply { drew.forEach(::follow) }
            // Nothing is given up for one that cannot go on
            track.match.resumed()

            val anew = listOf(told.filterIsInstance<Seated>().last(), now) + drew
            val isKept = synchronized(writing) { journals?.get(kept.id)?.replace(listOf(lines.first()) + anew.map { format.encodeToString<Line>(it) }) }

            return track.takeIf { isKept == true }
        }

        private fun from(stand: Stand): Match<*> = Match.from(stand, kept.game, kept.players, kept.rules, isApart = kept.table != null)
    }

    /** A game as it goes on from [start], step by step, and is written down as it does. */
    private inner class Track(private val kept: KeptGame, private val writer: Writer, start: Match<*>, private val time: Int = 0) {
        private val log = GameLog(start, keepDrawn = { writer.add(Drew(it)) }) { step, match, after, drew ->
            if (match.outcome != null) {
                writer.end()
            } else {
                // Where one could not be written, the rest go on from the state after it
                if (writer.add(Came(format.encodeToJsonElement(step), match.fingerprint, after.inWholeMilliseconds, drew))) steps++
                writer.keep(match, time, steps)
            }
        }

        // Watched all along, as whoever watches it now would have been shown what every seat was shown alike before
        var match: Match<*> = start.also { it.watching }
            private set

        /** How many it has come by from the start. */
        var steps = 0
            private set

        /** Goes through what is kept already. */
        fun follow(line: Line) {
            when (line) {
                is Came -> {
                    val step = line.made()
                    match = checkNotNull(step.from(match)).also { it.watching }
                    steps++
                    log.note(step, match, line.after.milliseconds, line.drew)
                }
                is Drew -> log.note(line.drew)
                is Seated, is Stood -> Unit
            }
        }

        fun live(): LiveGame {
            // Kept as any other step, for the game to come to the same when it is resumed again
            val resumed = match.takeIf { steps > 0 || time > 0 }?.resumed()?.also { log.add(Step.Resumed, it, Duration.ZERO, log.drawn) }
            if (resumed == null) writer.keep(match, time, steps)

            return LiveGame(kept, resumed ?: match, log, time, seat = { writer.add(Seated(emptyMap(), it)) })
        }
    }

    private fun Came.made(): Step = format.decodeFromJsonElement(step)

    private fun Match<*>.atHome(kept: KeptGame) = if (kept.table == null) onOnePhone() else this

    // A state's own hash code may be another each time the app runs, as an enum's is
    private val Match<*>.fingerprint get() = state.toString().hashCode()
}
