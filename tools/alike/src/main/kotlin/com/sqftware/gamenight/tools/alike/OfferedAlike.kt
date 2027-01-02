package com.sqftware.gamenight.tools.alike

import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Pick
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.transport.lan.answers
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.rules.TemporaryFolder

private const val TOUCHES = 4

/** By what the page calls them. */
private val KEYS = mapOf("A" to 'A', "7" to '7', "^" to '^', " " to ' ', "Backspace" to Offer.BACK)

/** All that a device's own keyboard may have in its field. */
private val LINES = listOf(" don't  Panic", "Caf\u00e9 & co-op", "1,234x5", "a".repeat(Move.Write.LONGEST + 1), "")

/** How a question starts that shows a seat the table anew. */
private const val SHOWN = """{"told":"""

/** What a seat can do is worked out by `Offer` for the app and by `offer.js` for the page, which must come to the same: each question [ask] puts to both, and [assertAlike] compares their answers. */
abstract class OfferedAlike {
    @get:Rule
    val folder = TemporaryFolder()

    // Written out as they are asked, being too many to keep
    private val questions by lazy { folder.newFile() }
    private val expected by lazy { folder.newFile() }
    private val asking by lazy { questions.bufferedWriter() }
    private val expecting by lazy { expected.bufferedWriter() }

    private var picked: Pick? = null

    /** Any shape at all, or one that can be laid. */
    private fun Random.laid(lay: Move.Lay) = Laid(lay.set, (if (nextBoolean()) lay.shapes else Polyomino.entries).ifEmpty { Polyomino.entries }.random(this), nextInt(Laid.LIES), nextInt(-2, 22), nextInt(-2, 22))

    /** What a seat is offered that is shown [view] and [moves], and again after each of a few touches. Unless it is [fresh], it may still have picked something. */
    protected fun ask(told: String, view: TableView, moves: List<Move>, fresh: Boolean, random: Random) {
        val pieces = view.piles.associate { it.id to it.pieces.indices }
        var chosen: Move? = null
        var offered = moves
        if (fresh) picked = null

        fun offer() = Offer(view, offered, picked, live = moves, chosen, isWaitedOn = true).also { picked = it.pick }

        fun ask(question: Map<String, Any>) {
            asking.appendLine("${json(question)}")
            expecting.appendLine("${json(offer().told(pieces))}")
        }

        ask(mapOf("told" to told, "moves" to moves, "fresh" to fresh, "view" to Json.encodeToJsonElement(TableView.serializer(), view)))

        repeat(TOUCHES) {
            val now = offer()
            val playable = now.picking.flatMap { pile -> pieces.getValue(pile).filter { now.canTouch(pile, it) && now.swap(pile, it) == null && now.playing(pile, it) == null }.map { pile to it } }
            val touches = playable.map { (pile, at) -> mapOf("touch" to listOf(pile, at)) to { picked = now.touch(pile, at) } } +
                now.lifting.map { pile -> mapOf("lift" to pile) to { picked = now.lift(pile) } } +
                (now.bids.values + now.scores.values + now.typed?.touched.orEmpty().values + now.lay.values.map { it.with(random.laid(it)) }).map { move -> mapOf("choose" to move) to { chosen = move } } +
                (if (now.typed == null) emptyMap() else KEYS).map { (named, key) -> mapOf("type" to named) to { chosen = now.type(key) } } +
                now.typed?.let { typed -> LINES.map { line -> mapOf("retype" to line) to { chosen = typed.retyped(line) } } }.orEmpty()
            val (question, touch) = touches.randomOrNull(random) ?: return

            touch()
            ask(question)
        }

        // For a moment it has nothing to do
        offered = emptyList()
        ask(mapOf("between" to true))
    }

    internal fun Offer.told(pieces: Map<PileId, IntRange>): Map<String, Any?> {
        fun <T> ofEach(of: (PileId, Int) -> T) = pieces.filterKeys { it in sources }.mapValues { (pile, positions) -> positions.map { of(pile, it) } }

        return mapOf(
            "sources" to sources.map { it.key }.sorted(),
            "lifts" to lifts.map { it.key }.sorted(),
            "says" to says,
            "resign" to resign,
            "inPlace" to inPlace,
            "keys" to keys.values,
            "write" to write,
            "typed" to typed,
            "written" to written,
            "flick" to flick,
            "presses" to presses,
            "shoot" to shoot,
            "tilt" to tilt,
            "strikes" to strikes,
            "likes" to likes,
            "spots" to spots,
            "hold" to hold,
            "pull" to pull,
            "lay" to lay.values,
            "withheld" to withheld,
            "fill" to fill,
            "isPlain" to typed?.isPlain,
            "held" to held,
            "canLay" to (held?.let { it.set in lay && isLive(it) } == true),
            "holding" to listOf(Laid::turned, Laid::flipped).map { holding(it) },
            "pressed" to pressed,
            "bid" to bids[bid],
            "nearest" to bid?.let { (count) -> bidKinds.map { kind -> bids[nearest(count, kind)] } },
            "nextBid" to bid?.let { listOf(false, true).map { higher -> bids[nextBid(higher)] } },
            "scores" to scores.values,
            "score" to score,
            "keeps" to keeps,
            "staysPicked" to staysPicked,
            "points" to points.values,
            "touchesPiles" to touchesPiles,
            "rolling" to rolling,
            "onlyTurn" to onlyTurn,
            "turns" to turns,
            "turn" to turn,
            "wanted" to wanted,
            "dims" to ofEach { pile, _ -> dims(pile) },
            "canPlay" to ofEach(this::canPlay),
            "showsPiece" to ofEach { pile, position -> shows(pile, position) },
            "canTouch" to ofEach(this::canTouch),
            "canMove" to ofEach(this::canMove),
            "isPending" to isPending,
            "isPicked" to ofEach(this::isPicked),
            "swap" to ofEach(this::swap),
            "turning" to ofEach(this::turning),
            "playing" to ofEach(this::playing),
            // The page picks a pile that goes whole without its positions
            "pick" to pick?.run { mapOf("from" to from, "positions" to if (from in lifts) emptyList() else positions, "turn" to turn) },
            "ready" to ready,
            "played" to played,
            "counted" to counted.values,
            "alone" to alone,
            "tried" to tried?.run { mapOf("play" to play, "piece" to piece) },
            "touches" to touches,
            "shows" to touches.mapValues { (_, move) -> shows(move) },
        )
    }

    protected fun assertAlike() {
        asking.close()
        expecting.close()
        val (asked, app, page) = listOf(questions, expected, folder.answers(questions, mapOf("offer.mjs" to "/browser/offer.js", "offers.mjs" to "/offers.mjs"), "offers.mjs")).map { it.bufferedReader().lineSequence() }
        val since = mutableListOf<String>()

        for ((question, answers) in asked zip (app zip page)) {
            val (ours, theirs) = answers.toList().map { Json.parseToJsonElement(it).jsonObject }
            if (question.startsWith(SHOWN)) since.clear()
            since += question

            ours.keys.firstOrNull { ours[it] != theirs[it] }?.let { assertEquals("$since: $it", ours[it], theirs[it]) }
        }
    }
}
