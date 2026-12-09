package com.sqftware.gamenight.platform

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * How one family of games writes its moves and views to cross a [Connection]. [version] is raised with any change that
 * an app from before it could not read, such as a new kind of move.
 */
class Wire<M, V>(val version: Int, val move: KSerializer<M>, val view: KSerializer<V>)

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
}

/** As [Wire.version], for the messages below. */
const val PROTOCOL = 2

@Serializable
internal sealed interface FromGuest {
    /** Asks for a seat, or with its [key] for the one held before. */
    @Serializable
    @SerialName("join")
    data class Join(val protocol: Int, val wire: Int, val name: String, val key: String? = null) : FromGuest

    /** In a race, the move was made [after] so many milliseconds. */
    @Serializable
    @SerialName("play")
    data class Play(val match: Int, val seen: Int, val move: JsonElement, val after: Long? = null) : FromGuest

    /** Votes for a game to play next, or no longer does. */
    @Serializable
    @SerialName("vote")
    data class Vote(val game: String, val isFor: Boolean) : FromGuest

    /** Answers a [FromHost.Call], once every move made up to its moment has been sent. */
    @Serializable
    @SerialName("heard")
    data class Heard(val call: Int) : FromGuest
}

@Serializable
internal sealed interface FromHost {
    /** Where a guest stands, sent when it is seated and again whenever the table changes. */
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
    ) : FromHost

    @Serializable
    @SerialName("showing")
    data class Showing(
        val match: Int,
        val version: Int,
        val offeredSince: Int,
        val toAct: Set<Seat>,
        val places: List<Set<Seat>>?,
        val view: JsonElement,
        val moves: List<JsonElement>,
        val promptedSince: List<Int?> = emptyList(),
    ) : FromHost

    /** Asks a guest to say [FromGuest.Heard] once it is past a moment of a race. */
    @Serializable
    @SerialName("call")
    data class Call(val match: Int, val call: Int, val upTo: Moment) : FromHost

    @Serializable
    @SerialName("parted")
    data class Parted(val why: Parting) : FromHost
}

// Unknown keys are let through so that a later version can add to a message without leaving this one behind
private val format = Json { ignoreUnknownKeys = true }

internal fun FromGuest.written(): String = format.encodeToString(FromGuest.serializer(), this)

internal fun FromHost.written(): String = format.encodeToString(FromHost.serializer(), this)

/** Null for anything that is not one of the messages, which the other end may be sending by mistake or in bad faith. */
internal fun readFromGuest(text: String): FromGuest? = runCatching { format.decodeFromString(FromGuest.serializer(), text) }.getOrNull()

internal fun readFromHost(text: String): FromHost? = runCatching { format.decodeFromString(FromHost.serializer(), text) }.getOrNull()

internal fun <M> Wire<M, *>.written(move: M): JsonElement = format.encodeToJsonElement(this.move, move)

internal fun <M> Wire<M, *>.readMove(written: JsonElement): M? = runCatching { format.decodeFromJsonElement(move, written) }.getOrNull()

internal fun <M, V> Wire<M, V>.showing(match: Int, snapshot: Snapshot<M, V>) = FromHost.Showing(
    match,
    snapshot.version,
    snapshot.offeredSince,
    snapshot.toAct,
    snapshot.outcome?.places,
    format.encodeToJsonElement(view, snapshot.view),
    snapshot.moves.map { written(it) },
    snapshot.promptedSince,
)

internal fun <M, V> Wire<M, V>.readSnapshot(showing: FromHost.Showing): Snapshot<M, V>? = runCatching {
    Snapshot(
        showing.version,
        format.decodeFromJsonElement(view, showing.view),
        showing.moves.map { format.decodeFromJsonElement(move, it) },
        showing.offeredSince,
        showing.toAct,
        showing.places?.let(::Outcome),
        showing.promptedSince,
    )
}.getOrNull()
