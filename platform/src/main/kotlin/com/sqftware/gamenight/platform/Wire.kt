package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.LATEST_WIRE
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Relayed
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.WIRE_WORDS
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** Why a guest is not, or is no longer, at a table. */
@Serializable
enum class Parting {
    FULL,

    /** Only those dealt into the game being played may come back to it. */
    UNDER_WAY,

    /** The host's app and the guest's do not speak the same messages. */
    OTHER_VERSION,

    ENDED,

    /** The line went down, and the host may be keeping the guest's seat. Never sent: a guest works it out for itself. */
    LOST,

    /** As [LOST], for a guest that has had no seat there. */
    UNREACHABLE,

    /** The host has opened another table since the one the guest was invited to. Never sent either. */
    OLD_INVITE,
}

/** Raised with any change to the messages below that an app from before it could not read, such as a new kind of message. */
const val PROTOCOL = 4

/**
 * The latest version of all that messages can have in them, as [WIRE_WORDS] declares it. Each only adds to
 * the one before, so that a device can sit with any other that knows all its game needs, [com.sqftware.gamenight.table.Game.wire]. A
 * change that an older device could not bear in any game raises [PROTOCOL] instead.
 */
val TABLE_WIRE get() = LATEST_WIRE

/** The first version whose app can watch a game it has no seat in. */
const val WATCHING = 106

/** The first version whose app can read a [packed][FromHost.ExampleFor.packed] [Example], and so has a game to watch, however long balls roll in it. */
const val REPLAYING = 288

/** The first version whose app is told who the host is, who may watch, rather than take whoever sits first for them. */
const val HOST_TOLD = 210

/** The first version whose app takes in what it [missed][FromHost.Missed]. */
const val FILLING_IN = 296

/** The first version whose app hears a nudge. */
const val NUDGING = 301

/** The most letters in one [FromHost.Missed] before they are packed, which leaves about a second's worth of a line that is barely up to a game. */
private const val MOST_MISSED = 10_000

@Serializable
internal sealed interface FromGuest {
    /** Asks for a seat, or with its [key] for the one held before. The host gives a player who is without it a [pass] to that seat. */
    @Serializable
    @SerialName("join")
    data class Join(val protocol: Int, val wire: Int, val name: String, val key: String? = null, val pass: String? = null) : FromGuest

    /** In a race, the move was made [after] so many milliseconds. */
    @Serializable
    @SerialName("play")
    data class Play(val match: Int, val seen: Int, val move: Move, val after: Long? = null) : FromGuest

    /** Has done [more] of the drawing on a [sketch], after the first [from] of what was done. */
    @Serializable
    @SerialName("draw")
    data class Draw(val match: Int, val sketch: Int, val from: Int, val more: List<Int>) : FromGuest

    /** Has moved the cards of its hand, which now lies like this. */
    @Serializable
    @SerialName("handle")
    data class Handle(val match: Int, val handling: Handling) : FromGuest

    /** Uses a [feature] of the table, which the host makes the move of at the version it shows, [after] milliseconds as [Play] has it. */
    @Serializable
    @SerialName("use")
    data class Use(val match: Int, val feature: Feature, val after: Long? = null) : FromGuest

    /** Votes for a game to play next, or no longer does. */
    @Serializable
    @SerialName("vote")
    data class Vote(val game: String, val isFor: Boolean) : FromGuest

    /** Asks to be what they [pick] in this [game], if it is still on the table. */
    @Serializable
    @SerialName("picks")
    data class Picks(val game: String, val pick: Pick) : FromGuest

    /** Says [text] to everyone at the table. */
    @Serializable
    @SerialName("say")
    data class Say(val text: String) : FromGuest

    /** Says [text] [to] those alone whom its seat confides in, as [SeatLink.confide]. Apart from [Say], which an older host would take it for and tell everyone. */
    @Serializable
    @SerialName("confide")
    data class Confide(val match: Int, val text: String, val to: Set<Seat>) : FromGuest

    /** Nudges those whom the match waits on, as [SeatLink.nudge]. */
    @Serializable
    @SerialName("nudge")
    data class Nudge(val match: Int) : FromGuest

    /** Answers a [FromHost.Call], once every move made up to its moment has been sent. */
    @Serializable
    @SerialName("heard")
    data class Heard(val call: Int) : FromGuest

    /** Asks for an [Example] of the table as it now is, which comes in a [FromHost.ExampleFor] that says it was [asked] under this number. */
    @Serializable
    @SerialName("askExample")
    data class AskExample(val asked: Int) : FromGuest

    /** Asks what a [game] on the ballot is, which comes in a [FromHost.OverviewOf]. Only the page does, since an app has each game itself. */
    @Serializable
    @SerialName("askOverview")
    data class AskOverview(val game: String) : FromGuest
}

/** As much as is [left] of the time that seats have, in milliseconds of so many in all. */
@Serializable
internal data class TimeLeft(val lasts: Long, val left: Long) {
    /** Within reason, whatever a host says. One that is not [running] stands still at that. */
    fun timer(clock: TimeSource.WithComparableMarks) = Timer(lasts.milliseconds.coerceIn(1.milliseconds, 1.hours), clock.markNow() + left.milliseconds.coerceIn(Duration.ZERO, 1.hours))
}

private val STOPPED = MatchTime().apply { stop() }

private fun Timer.left() = TimeLeft(lasts.inWholeMilliseconds, -end.elapsedNow().inWholeMilliseconds)

/** As [Hold], with the time left until it goes on. */
@Serializable
internal data class Holding(val awaiting: Set<Seat> = emptySet(), val goesOn: TimeLeft? = null)

@Serializable
internal sealed interface FromHost {
    /**
     * Where a guest stands, sent when it is seated and again whenever the table changes. The [game] is empty until the host has picked one. [moved] is the invite to where the table is from now on.
     * [watchers] are those at the table without a seat, in the order they are to be seated. A guest that is one of them is [watching] from
     * that place, counting only those who are here, and from that [seat], the first. The game on the table takes [free] more. [out] are those
     * of them who sit out. Those seated are to be on one of the [teams] each, by their [picks]. The [host] is whoever sits first where it is not said.
     * The game dealt has these house [rules], by their keys.
     */
    @Serializable
    @SerialName("seated")
    data class Seated(
        val game: String,
        val players: List<String>,
        val seat: Seat,
        val key: String,
        val match: Int?,
        val away: Set<Seat> = emptySet(),
        val guide: Guide = Guide(),
        val standings: List<Standing> = emptyList(),
        val look: Map<String, String> = emptyMap(),
        val ballot: List<Candidate>? = null,
        val moved: String? = null,
        val goal: Goal? = null,
        val free: Int = 0,
        val watchers: List<String> = emptyList(),
        val watching: Int? = null,
        val out: Set<String> = emptySet(),
        val teams: Teams? = null,
        val picks: List<Int?> = emptyList(),
        val host: String? = null,
        val rules: Map<String, String>? = null,
    ) : FromHost

    @Serializable
    @SerialName("showing")
    data class Showing(
        val match: Int,
        val version: Int,
        val offeredSince: Int,
        val toAct: Set<Seat>,
        val places: List<Set<Seat>>?,
        val view: TableView,
        val moves: List<Move>,
        val promptedSince: List<Int?> = emptyList(),
        val timer: TimeLeft? = null,
        val results: Results? = null,
        val tiebreaks: Map<Int, String> = emptyMap(),
        val atOnce: List<Int> = emptyList(),
        val premoves: List<Premove> = emptyList(),
        val tied: Set<Int> = emptySet(),
        val hold: Holding? = null,
        // Sent by a host at wire 132 alone, for a guest to show what came by itself no sooner after the version before it, and still here since
        // a word gone from the wire raises PROTOCOL
        val after: Long? = null,
        /** Where it came by itself, or nobody can act on it, when the host made it, in milliseconds by its own clock. */
        val made: Long? = null,
        /** Whether it is the first of its match on this line, for its seat to time whatever came up before from it too, as the host does. */
        val isFirst: Boolean = false,
        val handled: Map<Seat, Handling> = emptyMap(),
        /** As [Snapshot.replaysFrom], which an older host never says, and [Snapshot.replaysAt] in milliseconds. */
        val replaysFrom: Int? = null,
        val replaysAt: Long = 0,
        val isStudied: Boolean = false,
    ) : FromHost {
        /** Read as it is shown, which is when the time that is left is counted from, by the [clock] of whoever reads it. */
        @OptIn(Relayed::class)
        fun snapshot(clock: TimeSource.WithComparableMarks = TimeSource.Monotonic) = Snapshot(
            version, view, moves, offeredSince, toAct, places?.let { Outcome.relayed(it, tiebreaks.mapValues { (_, name) -> name.shown(Results.LONGEST_LABEL) }, tied) }, promptedSince,
            timer?.timer(if (hold == null) clock else STOPPED), results?.shown(), atOnce, premoves = premoves, hold = hold?.let { Hold(it.awaiting, it.goesOn?.timer(clock)) }, isStudied = isStudied,
            handled = handled.filter { (seat, lies) -> lies.isOf(view.handledBy(seat)) }, replaysFrom = replaysFrom, replaysAt = replaysAt.milliseconds,
        )
    }

    /** What a guest's line did not bring of the last move, as where it was slow or down, for that to be played again whole: each a [Showing], written and [packed] together. */
    @Serializable
    @SerialName("missed")
    data class Missed(val match: Int, val packed: String) : FromHost

    /** There is [more] of the drawing on a [sketch], after the first [from] of what was done. */
    @Serializable
    @SerialName("drawn")
    data class Drawn(val sketch: Int, val from: Int, val more: List<Int>) : FromHost

    /** Asks a guest to say [FromGuest.Heard] once it is past a moment of a race. */
    @Serializable
    @SerialName("call")
    data class Call(val match: Int, val call: Int, val upTo: Moment) : FromHost

    /** What has been said at the table, sent when a guest is seated and again whenever there is more. */
    @Serializable
    @SerialName("said")
    data class Said(val remarks: List<Remark>) : FromHost

    /** As [Said], of what the guest's seat and those it confides in have said in this match. */
    @Serializable
    @SerialName("confided")
    data class Confided(val confidences: List<Confidence>) : FromHost

    /** As [SeatLink.nudges] in this match, sent when a guest is shown it and again whenever they change. */
    @Serializable
    @SerialName("nudges")
    data class Nudges(val by: Map<Seat, Seat?>) : FromHost

    @Serializable
    @SerialName("parted")
    data class Parted(val why: Parting) : FromHost

    /** Answers a [FromGuest.AskExample], with the [example] as it is for an older app, or written and [packed] for any other, and with neither where the guest could not read it. */
    @Serializable
    @SerialName("exampleFor")
    data class ExampleFor(val asked: Int, val example: Example?, val packed: String? = null) : FromHost

    /** Answers a [FromGuest.AskOverview] with the [overview][com.sqftware.gamenight.table.Game.overview] of the [game] and a [glimpse] of it. */
    @Serializable
    @SerialName("overviewOf")
    data class OverviewOf(val game: String, val overview: String, val glimpse: Example?) : FromHost
}

// Unknown keys are let through, and unknown cases read as the default where there is one, so that a later version can add to a message without leaving this one behind
private val format = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

internal fun FromGuest.written(): String = format.encodeToString(FromGuest.serializer(), this)

internal fun FromHost.written(): String = format.encodeToString(FromHost.serializer(), this)

internal fun Example.packed(): String = packed(format.encodeToString(Example.serializer(), this))

internal fun unpackedExample(packed: String): Example? = unpackedAs(packed)

internal fun List<FromHost.Showing>.packed(): String = packed(format.encodeToString(this))

/** In as many parts as it takes for none to be too much for a line at once. */
internal fun List<FromHost.Showing>.inParts(): List<List<FromHost.Showing>> {
    val parts = mutableListOf<MutableList<FromHost.Showing>>()
    var size = 0

    for (one in this) {
        val more = format.encodeToString(one).length
        size += more
        if (parts.isEmpty() || size > MOST_MISSED) {
            parts += mutableListOf<FromHost.Showing>()
            size = more
        }
        parts.last() += one
    }
    return parts
}

internal fun unpackedShowings(packed: String): List<FromHost.Showing> = unpackedAs<List<FromHost.Showing>>(packed).orEmpty()

private inline fun <reified T> unpackedAs(packed: String): T? = unpacked(packed)?.let { runCatching { format.decodeFromString<T>(it) }.getOrNull() }

/** Null for anything that is not one of the messages, which the other end may be sending by mistake or in bad faith. */
internal fun readFromGuest(text: String): FromGuest? = runCatching { format.decodeFromString(FromGuest.serializer(), text) }.getOrNull()

internal fun readFromHost(text: String): FromHost? = runCatching { format.decodeFromString(FromHost.serializer(), text) }.getOrNull()

/** Whether [text] shows a game, even to an app that cannot read it. */
internal fun isShowing(text: String): Boolean = runCatching { format.parseToJsonElement(text).jsonObject["type"] == JsonPrimitive("showing") }.getOrDefault(false)

/** As shown by the host, [made] so long into its own time where it came by itself or nobody can act on it. */
internal fun Snapshot.showing(match: Int, made: Duration? = null, isFirst: Boolean = false) = FromHost.Showing(
    match, version, offeredSince, toAct, outcome?.places, view, moves, promptedSince, timer?.left(), results, outcome?.tiebreaks.orEmpty(), atOnce, premoves, outcome?.tied.orEmpty(),
    hold?.let { Holding(it.awaiting, it.goesOn?.left()) }, made = made?.inWholeMilliseconds, isFirst = isFirst, handled = handled, replaysFrom = replaysFrom, replaysAt = replaysAt.inWholeMilliseconds, isStudied = isStudied,
)
