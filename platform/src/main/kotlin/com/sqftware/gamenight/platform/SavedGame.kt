package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The table called [id], where a game that is kept was game [number], with its [members] in seat order. Friends elsewhere were invited
 * to it if it has an [inviteKey], as [Internet.open] takes it.
 */
@Serializable
internal data class KeptTable(val id: String, val number: Int, val members: List<KeptMember>, val inviteKey: String? = null)

/** Only the host has no [key]. */
@Serializable
internal data class KeptMember(val name: String, val key: String?, val pass: String)

/**
 * A game dealt on this device that is kept as it goes on: from its deal, or from where it was cut short. It is played at a [table],
 * each at a device of their own, or on this device alone, with the [names] of those who gave one.
 */
class KeptGame internal constructor(
    val game: Game<*>,
    val rules: Rules,
    val names: Map<Seat, String>,
    internal val table: KeptTable?,
    internal val match: Match<*>,
    internal val log: GameLog,
) {
    val players: Int get() = match.seats.size

    /** What its host was called at the table, or null where it has none. */
    val host: String? get() = table?.members?.first()?.name

    /** Whether friends who are not nearby had been invited to its table. */
    val isInvitedTo: Boolean get() = table?.inviteKey != null

    /** Runs it on this device alone, and answers with a link to each of its seats. Nothing happens by itself once it [isPutAway]. */
    fun hosted(pace: Pace = Pace.UNHURRIED, clock: TimeSource.WithComparableMarks = TimeSource.Monotonic, isPutAway: () -> Boolean = { false }): List<SeatLink> =
        HostedMatch(match, clock, pace = pace, isPutAway = isPutAway, changes = log).links
}

/**
 * Keeps the last game dealt on this device in [journal], if there is one, until it is over, so that it can go on after the app was
 * closed or killed. It is kept as its deal and each step since, and read by playing it again, since the states of games are not made to
 * be written. One of [games] that no longer comes to the state it was in, as after an update that changed its rules, is given up.
 */
class SavedGame(private val journal: Journal? = null, private val games: List<Game<*>> = emptyList()) {
    /** The first line. */
    @Serializable
    private data class Dealt(val game: String, val players: Int, val rules: Map<String, String>, val seed: Long, val had: List<String>)

    /** Any line after it. */
    @Serializable
    private sealed interface Line

    /** Who plays, as in [KeptGame]. The last one holds, since a guest may be given a new key when it comes back. */
    @Serializable
    @SerialName("seated")
    private data class Seated(val names: Map<Seat, String>, val table: KeptTable?) : Line

    /** [state] tells the state this led to from any other. It came so many milliseconds [after] the one before. */
    @Serializable
    @SerialName("came")
    private data class Came(val step: Step, val state: Int, val after: Long = 0) : Line

    // Whose steps are kept, since a game may run on for a moment after another was dealt, or after it was read
    private var latest: Any? = null

    /** Keeps the game of [deal] in place of any before it, played on this device by those with these [names]. */
    fun keep(deal: Deal<*>, names: Map<Seat, String>): KeptGame = keep(deal, Seated(names, table = null))

    internal fun keep(deal: Deal<*>, table: KeptTable): KeptGame = keep(deal, Seated(emptyMap(), table))

    private fun keep(deal: Deal<*>, seated: Seated): KeptGame = synchronized(this) {
        journal?.clear()
        journal?.add(Json.encodeToString(deal.run { Dealt(game.name, players, game.written(rules), seed, had) }))
        add(seated)

        deal.kept(seated, keeping())
    }

    /** Takes note of who is now at the [table] of the game last dealt. */
    internal fun seat(table: KeptTable) = synchronized(this) { add(Seated(emptyMap(), table)) }

    /** The last game dealt, unless it is over. Whatever still runs it here is kept no longer. */
    fun unfinished(): KeptGame? {
        val (keep, lines) = synchronized(this) { keeping() to journal?.read().orEmpty() }

        // Whatever is wrong with what another version of the app wrote, no game can go on from it
        return runCatching { playAgain(Json.decodeFromString(lines.first()), lines.drop(1).map { Json.decodeFromString(it) }, keep) }.getOrNull()
    }

    private fun playAgain(dealt: Dealt, lines: List<Line>, keep: (Step, Match<*>, Duration) -> Unit): KeptGame {
        val game = games.first { it.name == dealt.game }
        val start = Deal(game, dealt.players, game.rules(dealt.rules::get), dealt.seed, dealt.had).kept(lines.filterIsInstance<Seated>().last(), keep)
        val steps = lines.filterIsInstance<Came>()
        val match = steps.fold(start.match) { match, (step, _, after) -> checkNotNull(step.from(match)).also { start.log.note(step, it, after.milliseconds) } }

        check(steps.isEmpty() || steps.last().state == match.fingerprint)

        return start.run { KeptGame(this.game, rules, names, table, match, log) }
    }

    private fun Deal<*>.kept(seated: Seated, keep: (Step, Match<*>, Duration) -> Unit): KeptGame {
        val start = if (seated.table == null) match.onOnePhone() else match

        return KeptGame(game, rules, seated.names, seated.table, start, GameLog(start, keep))
    }

    private fun keeping(): (Step, Match<*>, Duration) -> Unit {
        val mine = Any().also { latest = it }

        return { step, match, after ->
            synchronized(this) {
                when {
                    latest !== mine -> Unit
                    match.outcome != null -> journal?.clear()
                    else -> add(Came(step, match.fingerprint, after.inWholeMilliseconds))
                }
            }
        }
    }

    private fun add(line: Line) = journal?.add(Json.encodeToString(line))

    // A state's own hash code may be another each time the app runs, as an enum's is
    private val Match<*>.fingerprint get() = state.toString().hashCode()
}
