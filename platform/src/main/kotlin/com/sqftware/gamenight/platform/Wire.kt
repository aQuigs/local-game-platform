package com.sqftware.gamenight.platform

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * How one family of games writes its moves and views to cross a [Connection]. The platform writes everything else.
 * [version] is raised with any change to what they are written as that an app from before the change could not read,
 * such as a new kind of move: a host and a guest whose versions differ do not sit at one table.
 */
class Wire<M, V>(val version: Int, val move: KSerializer<M>, val view: KSerializer<V>)

/** Why a guest is not, or is no longer, at a table. */
@Serializable
enum class Parting {
    FULL,

    /** A game is being played, and only those dealt into it may come back to it. */
    UNDER_WAY,

    /** The host's app and the guest's speak different versions of these messages, so one of them needs updating. */
    OTHER_VERSION,

    /** The host closed the table. */
    ENDED,

    /** The line went down with nothing said, and the host may be keeping the guest's seat. Never sent: a guest works it out for itself. */
    LOST,

    /** The same for a guest that has had no seat there. */
    UNREACHABLE,
}

/**
 * Raised with any change to the messages below that an app from before the change could not follow. What a game's moves
 * and views are written as has a version of its own, [Wire.version].
 */
internal const val PROTOCOL = 1

@Serializable
internal sealed interface FromGuest {
    /**
     * Asks for a seat, or with the [key] a seat was given with, for that seat back after its line dropped. [protocol] and
     * [wire] are the versions the guest's app speaks.
     */
    @Serializable
    @SerialName("join")
    data class Join(val protocol: Int, val wire: Int, val name: String, val key: String? = null) : FromGuest

    /** A move in match number [match], answering the snapshot numbered [seen]. */
    @Serializable
    @SerialName("play")
    data class Play(val match: Int, val seen: Int, val move: JsonElement) : FromGuest
}

@Serializable
internal sealed interface FromHost {
    /**
     * Where a guest stands, sent when it is seated and again whenever the table changes: who is there in seat order,
     * which seat is the guest's, the number of the match being played, if one is, whose lines are down, and how the
     * game is played here.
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
    ) : FromHost

    /** One [Snapshot] of match number [match], for the seat it is sent to. */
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
    ) : FromHost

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
)

internal fun <M, V> Wire<M, V>.readSnapshot(showing: FromHost.Showing): Snapshot<M, V>? = runCatching {
    Snapshot(
        showing.version,
        format.decodeFromJsonElement(view, showing.view),
        showing.moves.map { format.decodeFromJsonElement(move, it) },
        showing.offeredSince,
        showing.toAct,
        showing.places?.let(::Outcome),
    )
}.getOrNull()

/** A seat is written as its number alone. */
internal object SeatAsNumber : KSerializer<Seat> {
    override val descriptor = PrimitiveSerialDescriptor("Seat", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Seat) = encoder.encodeInt(value.index)

    override fun deserialize(decoder: Decoder) = Seat(decoder.decodeInt())
}
