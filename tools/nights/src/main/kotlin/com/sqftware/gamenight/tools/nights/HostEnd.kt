package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.held
import java.util.Base64
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.zip.InflaterInputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A move that reached the host on one line: the match and the snapshot it says it answers. */
internal class Asked(val match: Int, val seen: Int, val move: Move)

/** The host's end of a line, listened in on the way a stranger on the network could: as text. */
internal class HostEnd(private val line: Connection, private val world: World) : Connection {
    private val said = ConcurrentLinkedQueue<String>()
    private val heard = ConcurrentLinkedQueue<String>()
    private var isSeated = false

    // Null while it watches
    private var seat: Seat? = null

    /** The seat this line was told it has in each match, and none where it watches. */
    val seats = mutableMapOf<Int, Seat?>()

    /** Whether the host is still looking after the line. */
    @Volatile
    var served = true

    /** The line has been cut, whether or not the host knows it. */
    var going = false

    /** While set, nothing sent on the line gets through, as when the device at its other end has stopped reading. */
    val stalled = MutableStateFlow(false)

    override val incoming = line.incoming.onEach { heard += it }

    override suspend fun send(message: String) {
        stalled.first { !it }
        world.hiccup()
        said += message
        line.send(message)
        world.hiccup()
    }

    override suspend fun close() = line.close()

    /** Says something no host would. */
    suspend fun babble(nonsense: String) = line.send(nonsense)

    fun asked(): List<Asked> = heard.mapNotNull { text ->
        runCatching {
            val play = Json.parseToJsonElement(text).jsonObject
            Asked(play.int("match"), play.int("seen"), Json.decodeFromJsonElement(Move.serializer(), play.getValue("move")))
        }.getOrNull()
    }

    /** Anything said on this line, since this was last asked, that is untrue or that its seat should not know. */
    fun wrong(deals: Map<Int, Deal<*>>, keys: Set<String>): String? {
        while (true) {
            val text = said.poll() ?: return null
            val message = Json.parseToJsonElement(text).jsonObject

            when (message.getValue("type").jsonPrimitive.contentOrNull) {
                "seated" -> {
                    val now = Seat(message.int("seat")).takeIf { message["watching"]?.jsonPrimitive?.intOrNull == null }
                    seat = now
                    isSeated = true
                    message["match"]?.jsonPrimitive?.intOrNull?.let { seats[it] = now }
                    val key = message.getValue("key").jsonPrimitive.content
                    keys.firstOrNull { it != key && it in text }?.let { return "the key $it was sent to another: $text" }
                }

                "showing" -> if (isSeated) untrue(message, seat, deals)?.let { return "$it: $text" } else return "shown a game before a seat: $text"
                "missed" -> unpacked(message.getValue("packed").jsonPrimitive.content).firstNotNullOfOrNull { untrue(it.jsonObject, seat, deals) }?.let { return "$it, of what it missed" }
                "confided" -> if (message.getValue("confidences").jsonArray.any { "${seat?.index}" !in it.jsonObject.getValue("text").jsonPrimitive.content.split(' ') }) return "$seat hears what is not for it: $text"
                "parted", "call", "said", "drawn", "nudges" -> Unit
                else -> return "said something unheard of: $text"
            }
        }
    }

    private fun unpacked(packed: String) = Json.parseToJsonElement(InflaterInputStream(Base64.getDecoder().decode(packed).inputStream()).reader().readText()).jsonArray

    private fun untrue(showing: JsonObject, seated: Seat?, deals: Map<Int, Deal<*>>): String? {
        val version = showing.int("version")
        val told = "${seated ?: "a watcher"} in match ${showing.int("match")} at $version"
        val deal = deals[showing.int("match")] ?: return "$told: never was"
        // A seat played on the host is watched from its own player's phone
        val seat = seated.takeUnless { deal.isPlayedOnTheHost }
        val hold = Hold(emptySet()).takeIf { "hold" in showing }
        // Worked out once for everyone watching, as up to eight are told the same, but while it holds
        val expected = when {
            seat == null && hold == null -> deal.toWatchers(version) { expected(it, deal, seat = null) }
            else -> (if (seat == null) deal.watching(version) else deal.snapshot(version, seat))?.let { expected(it.held(hold), deal, seat) }
        } ?: return "$told: never was"

        expected.hidden?.let { return "$told is shown $it" }
        return expected.fields.firstOrNull { (key, value) -> (showing[key] ?: JsonNull) != value }?.let { "$told has the wrong ${it.first}, not ${it.second}" }
    }

    /** What a line is to be told of [real], and the first card in it that [seat], or a watcher with none, may not see. */
    private fun expected(real: Snapshot, deal: Deal<*>, seat: Seat?): Expected {
        val view = Json.encodeToJsonElement(TableView.serializer(), real.view)
        val fields = listOf(
            "view" to view,
            "moves" to Json.parseToJsonElement(real.moves.joinToString(",", "[", "]") { Json.encodeToString(Move.serializer(), it) }),
            "offeredSince" to Json.parseToJsonElement("${real.offeredSince}"),
            "promptedSince" to (real.promptedSince.ifEmpty { null }?.let { Json.parseToJsonElement("$it") } ?: JsonNull),
            "atOnce" to (real.atOnce.ifEmpty { null }?.let { Json.parseToJsonElement("$it") } ?: JsonNull),
            "premoves" to (real.premoves.ifEmpty { null }?.let { Json.encodeToJsonElement(ListSerializer(Premove.serializer()), it) } ?: JsonNull),
            "toAct" to Json.parseToJsonElement(real.toAct.map { it.index }.toString()),
            "places" to (real.outcome?.let { Json.parseToJsonElement(it.places.map { tied -> tied.map(Seat::index) }.toString()) } ?: JsonNull),
        )

        // A watcher owns no pile, but sees all that a player alone does
        return Expected(fields, hidden(view, seat ?: deal.seats.singleOrNull() ?: Seat(-1), isOpen = !deal.hasHands || real.outcome != null))
    }

    /** Whether who [seat] was is known, as it is once they have died: they may then know who everyone is. */
    private fun isKnown(view: JsonElement, seat: Seat) = view.jsonObject.getValue("piles").jsonArray.any { pile ->
        val id = pile.jsonObject.getValue("id").jsonObject

        id.getValue("name").jsonPrimitive.content == "role" && id["seat"]?.jsonPrimitive?.intOrNull == seat.index && pile.jsonObject.getValue("pieces").jsonArray.none { it is JsonNull }
    }

    /** Whether [seat] gives the clues, and so may know whose every word is, or is out of Golden Balls, and may look on as the rest bluff. */
    private fun seesAll(view: JsonElement, seat: Seat, name: String) = view.jsonObject["facts"]?.jsonArray.orEmpty().map { it.jsonObject }.any { fact ->
        fact.getValue("label").jsonPrimitive.content.let { it.startsWith("🕵") || it == "Out" && name == "ball" } && fact["seats"]?.jsonArray.orEmpty().any { it.jsonPrimitive.intOrNull == seat.index }
    }

    /** A card in a pile [seat] may not see, by what the games' players would say and not by what their rules do. */
    private fun hidden(view: JsonElement, seat: Seat, isOpen: Boolean): String? = view.jsonObject.getValue("piles").jsonArray.firstNotNullOfOrNull { pile ->
        val id = pile.jsonObject.getValue("id").jsonObject
        val name = id.getValue("name").jsonPrimitive.content.trimEnd(Char::isDigit)
        val turnedUp = pile.jsonObject.getValue("layout").jsonPrimitive.content == "ROW"
        val isOnBoard = (pile.jsonObject["place"] as? JsonObject)?.get("type")?.jsonPrimitive?.content in setOf("cell", "looming")
        val isOwn = id["seat"]?.jsonPrimitive?.intOrNull == seat.index
        val open = isOnBoard && !name.endsWith("deck") || name in OPEN || (name in OWN && (isOpen || turnedUp || isOwn)) || name in PRIVATE && isOwn
        val seen = pile.jsonObject.getValue("pieces").jsonArray.dropLast(if (name in TOPPED) 1 else 0).filterNot { open } + pile.jsonObject["secret"]?.jsonArray.orEmpty().filterNot { isOwn || isKnown(view, seat) || seesAll(view, seat, name) }

        seen.firstOrNull { it !is JsonNull && it !in BACKS }?.let { "$it in $id" }
    }

    private class Expected(val fields: List<Pair<String, JsonElement>>, val hidden: String?)

    private companion object {
        /** What the games call the piles only their owners see, if anyone, or everyone in a game with no hands, once they are laid out in a row or once it is over. */
        val OWN = setOf("hand", "passed", "character", "crib", "role", "tiles", "title", "buried", "held", "sheet", "word")

        /** What the games call the piles only their owners ever see, however they are laid out. */
        val PRIVATE = setOf("offer")

        /** The cards and tiles that show no more than their kind, as from behind, and Tsuro's dragon, which its holder has in sight of everyone. */
        val BACKS = (Print.entries.mapNotNull { it.back }.map(::PrintedCard) + Token(TokenSheet.TSUROTILES.picture(35), "Tile") + Token(TokenSheet.TSUROTILES.picture(36), "Dragon tile"))
            .map { Json.encodeToJsonElement(Piece.serializer(), it) }.toSet()

        /** What the games call the piles whose top card everyone sees, and no other. */
        val TOPPED = setOf("stockpile")

        /** What the games call the piles everyone sees, less any number they give one, and those that are turned over in play. */
        val OPEN = setOf("bowl", "target", "fingers", "faceUp", "paper", "tray", "pile", "winnings", "books", "pairs", "side", "corner", "upcards", "discard", "drawn", "start", "train", "engine", "left", "right", "up", "down", "played", "ahead", "turnedUp", "middle", "laid", "meld", "bid", "goals", "taken", "discs", "blocks", "marks", "die", "color", "board", "purse", "treasury", "reserve", "allegiance", "lost", "deeds", "stones", "marbles", "captured", "missions", "tokens", "vote", "set", "pad", "pond", "yard", "lenses", "tube", "pulled", "desk", "ring", "pool", "table", "papers", "spoons", "spoon", "shown", "build", "kept", "titles", "answers", "pen", "owned", "treasure deck", "improvements", "heldOut", "boot", "gains", "gold out", "trades", "tower", "cheese", "trap", "chip", "sign", "civilization", "list") + setOf("hole", "lower", "upper", "faceDown", "dice", "forehead")
    }
}

private fun JsonObject.int(key: String) = getValue(key).jsonPrimitive.int
