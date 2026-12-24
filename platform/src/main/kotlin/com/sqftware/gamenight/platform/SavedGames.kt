package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The table called [id], where a game that is kept was last played, with its [members] in seat order, the last [invite] to it, the [night] until then and
 * the name of its [host], who may have watched, or null where a version from before they could kept it.
 */
@Serializable
internal data class KeptTable(val id: String, val members: List<KeptMember>, val invite: String? = null, val night: Night = Night(), val host: String? = null)

// Other versions of the app may have written more
private val format = Json { ignoreUnknownKeys = true }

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
    val lastPlayed: Instant = Instant.now(),
) {
    /** What its host was called at the table, or null where it has none. */
    val host: String? get() = table?.run { host ?: members.first().name }

    /** Everyone else at its table. */
    val guests: List<String> get() = table?.members.orEmpty().filter { it.key != null }.map { it.name }

    /** The last invite to its table, if friends elsewhere were let in there. */
    val invite: String? get() = table?.invite
}

/** A [kept] game as it goes on: from its deal, or from where it was left. */
class LiveGame internal constructor(
    val kept: KeptGame,
    internal val match: Match<*>,
    internal val log: GameLog,
    internal val seat: (KeptTable) -> Unit,
) {
    /** Runs it on this device alone, and answers with a link to each of its seats. Nothing happens by itself once it [isPutAway]. */
    fun hosted(pace: Pace = Pace.UNHURRIED, clock: TimeSource.WithComparableMarks = TimeSource.Monotonic, isPutAway: () -> Boolean = { false }): List<SeatLink> =
        HostedMatch(match, clock, pace = pace, isPutAway = isPutAway, changes = log).links
}

/**
 * Keeps every game dealt on this device in one of its [journals], if it has any, until it is over or ended, so that it can go on after it was
 * paused, or the app was closed or killed. It is kept as its deal and each step since, and read by playing it again, since the states of
 * [games] are not made to be written.
 */
class SavedGames(private val journals: Journals? = null, private val games: List<Game<*>> = emptyList()) {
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

    /** [state] tells the state this led to from any other. It came so many milliseconds [after] the one before, in which they [drew] that on each sketch. */
    @Serializable
    @SerialName("came")
    private data class Came(val step: Step, val state: Int, val after: Long = 0, val drew: Map<Int, List<Int>> = emptyMap()) : Line

    /** What was [drew]n on each sketch without another state, since a line last told of any. */
    @Serializable
    @SerialName("drew")
    private data class Drew(val drew: Map<Int, List<Int>>) : Line

    private val writers = mutableMapOf<String, Writer>()

    /** Writes down the game called [id] until another does, since a game may run on for a moment after it was left. */
    private inner class Writer(private val id: String) {
        init {
            synchronized(writers) { writers[id] = this }
        }

        fun add(dealt: Dealt) = write { add(format.encodeToString(dealt)) }

        fun add(line: Line) = write { add(format.encodeToString(line)) }

        fun end() = write {
            clear()
            writers -= id
        }

        private fun write(change: Journal.() -> Unit) {
            synchronized(writers) { if (writers[id] === this) journals?.get(id)?.change() }
        }
    }

    /** Keeps the game of [deal], played on this device by those with these [names]. */
    fun keep(deal: Deal<*>, names: Map<Seat, String>): LiveGame = keep(deal, Seated(names, table = null))

    internal fun keep(deal: Deal<*>, table: KeptTable): LiveGame = keep(deal, Seated(emptyMap(), table))

    private fun keep(deal: Deal<*>, seated: Seated): LiveGame {
        val kept = deal.run { KeptGame(UUID.randomUUID().toString(), game, players, rules, seated.names, seated.table) }
        val writer = Writer(kept.id)
        writer.add(deal.run { Dealt(game.name, players, game.written(rules), seed, had, teams, purses) })
        writer.add(seated)

        return deal.live(kept, writer)
    }

    /** The games that are not over, the last one played first. */
    fun unfinished(): List<KeptGame> = synchronized(writers) { journals?.addedTo.orEmpty() }.mapNotNull { (id, lastPlayed) ->
        // Whatever is wrong with what another version of the app wrote, no game can go on from it
        runCatching { kept(id, lastPlayed) }.getOrNull()
    }.sortedByDescending { it.lastPlayed }

    /**
     * Goes on with [kept], and whatever still runs it here is kept no longer. One that does not come to the state it was in, as after an
     * update that changed its rules, ends instead.
     */
    fun resume(kept: KeptGame): LiveGame? {
        val writer = Writer(kept.id)

        return runCatching {
            val lines = read(kept.id)
            val dealt = format.decodeFromString<Dealt>(lines.first())

            Deal(kept.game, kept.players, kept.rules, dealt.seed, dealt.had, dealt.teams, dealt.purses).live(kept, writer, lines.drop(1).map { format.decodeFromString<Line>(it) })
        }.onFailure { writer.end() }.getOrNull()
    }

    fun end(kept: KeptGame) = Writer(kept.id).end()

    private fun read(id: String) = synchronized(writers) { journals?.get(id)?.read().orEmpty() }

    /** Makes out no step, of which a long game has thousands. */
    private fun kept(id: String, lastPlayed: Instant): KeptGame {
        val lines = read(id)
        val dealt = format.decodeFromString<Dealt>(lines.first())
        val game = games.first { dealt.game == it.name || dealt.game == it.formerName }
        val (names, table) = format.decodeFromString<Line>(lines.last { it.startsWith("""{"type":"seated"""") }) as Seated

        return KeptGame(id, game, dealt.players, game.rules(dealt.rules::get), names, table, lastPlayed)
    }

    /** Goes through the steps it has come already, by the [lines] that tell of it. */
    private fun Deal<*>.live(kept: KeptGame, writer: Writer, lines: List<Line> = emptyList()): LiveGame {
        val start: Match<*> = if (kept.table == null) match.onOnePhone() else match
        val steps = lines.filterIsInstance<Came>()
        val log = GameLog(start, keepDrawn = { writer.add(Drew(it)) }) { step, match, after, drew ->
            if (match.outcome != null) writer.end() else writer.add(Came(step, match.fingerprint, after.inWholeMilliseconds, drew))
        }
        // Watched all along, as whoever watches it now would have been shown what every seat was shown alike before
        val now = lines.fold(start.also { it.watching }) { match, line ->
            when (line) {
                is Came -> checkNotNull(line.step.from(match)).also { it.watching; log.note(line.step, it, line.after.milliseconds, line.drew) }
                is Drew -> match.also { log.note(line.drew) }
                is Seated -> match
            }
        }

        check(steps.isEmpty() || steps.last().state == now.fingerprint)
        // Kept as any other step, for the game to come to the same when it is resumed again
        val resumed = now.takeIf { steps.isNotEmpty() }?.resumed()?.also { log.add(Step.Resumed, it, Duration.ZERO, log.drawn) }

        return LiveGame(kept, resumed ?: now, log, seat = { writer.add(Seated(emptyMap(), it)) })
    }

    // A state's own hash code may be another each time the app runs, as an enum's is
    private val Match<*>.fingerprint get() = state.toString().hashCode()
}
