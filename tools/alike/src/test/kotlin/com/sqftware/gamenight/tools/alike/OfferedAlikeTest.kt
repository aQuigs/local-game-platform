package com.sqftware.gamenight.tools.alike

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Pick
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.anyRules
import com.sqftware.gamenight.table.fewestAndMost
import com.sqftware.gamenight.table.movers
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.transport.lan.answers
import java.lang.reflect.Modifier
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 3L
private const val STEPS = 60
private const val TABLES = 5_000L
private const val TOUCHES = 4

/** By what the page calls them. */
private val KEYS = mapOf("A" to 'A', "7" to '7', "^" to '^', " " to ' ', "Backspace" to Offer.BACK)

/** How a question starts that shows a seat the table anew. */
private const val SHOWN = """{"told":"""

/** As long as a game is followed, since some take more sense than this to end. */
private const val WHOLE = 4_000

/** How seldom a move is asked about past the first [STEPS], as every move of a long game on a big board would be gigabytes of questions. */
private const val ASKED_EVERY = 10

/** What an offer tells that follows from the rest of it or is in its view, or that only makes a touch. */
private val FOLLOWS = setOf("bids", "bidKinds", "picks", "isEmpty", "isLive", "onlyTurns", "press", "picking", "lifting", "leaving", "touch", "lift", "type", "showsMoves")

/** What a seat can do is worked out by `Offer` for the app and by `offer.js` for the page, which must come to the same. */
class OfferedAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    // Written out as they are asked, being too many to keep
    private val questions by lazy { folder.newFile() }
    private val expected by lazy { folder.newFile() }
    private val asking by lazy { questions.bufferedWriter() }
    private val expecting by lazy { expected.bufferedWriter() }

    private var picked: Pick? = null

    @Test
    fun ofAllThatAnOfferTells() {
        val members = Offer::class.java.declaredMethods.filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }.map { it.name.removePrefix("get").replaceFirstChar(Char::lowercase) }

        assertEquals("neither compared nor known to follow from what is", emptySet<String>(), members.toSet() - Offer(TableView(emptyList()), emptyList()).told(emptyMap()).keys - FOLLOWS)
    }

    @Test
    fun inEveryGame() {
        for (game in Catalog) {
            for (players in game.fewestAndMost) {
                for (seed in 1..GAMES) play(game, players, seed, steps = if (seed == GAMES) WHOLE else STEPS)
            }
        }

        assertAlike()
    }

    @Test
    fun whateverAGameMayOfferYet() {
        val piles = listOf(PileId("hand", Seat(0)) to PileLayout.SPREAD, PileId("deck") to PileLayout.STACK, PileId("row") to PileLayout.ROW, PileId("rack") to PileLayout.SUPPLY)

        for (seed in 1..TABLES) {
            val random = Random(seed)
            val places = List(piles.size) { if (random.nextBoolean()) PilePlace.Cell(it, 0) else PilePlace.AtSeat }
            val view = TableView(piles.zip(places) { (id, layout), place -> PileView(id, id.name, layout, List(3) { null }, place, playsAtTouch = random.nextBoolean(), picked = List(random.nextInt(3)) { random.nextInt(3) }.toSortedSet()) }, hidesMoves = random.nextBoolean())

            // There are always more of a supply, so it never goes whole
            val moves = List(random.nextInt(1, 5)) { random.move(piles.map { it.first }) }.distinct().filterNot { it is Move.Take && it.from == PileId("rack") }
            // No game offers the same play twice
            ask("Made up, seed $seed", view, if (moves.any { it is Move.Arrange }) moves.filterNot { it is Move.Play } else moves, fresh = true, random)
        }

        assertAlike()
    }

    private fun Random.move(piles: List<PileId>): Move {
        val (from, to) = piles.shuffled(this)
        val (some, other) = (0..2).shuffled(this)

        return when (nextInt(25)) {
            // Or a worded one onto itself, which turns a piece of it once that is picked
            0 -> if (nextBoolean()) Move.Flip(from, to) else Move.Flip(from, from, "Turn")
            1 -> Move.Take(from, to)
            2 -> Move.Play(from, listOf(some, other).take(nextInt(1, 3)).sorted(), to)
            3 -> Move.Play(from, listOf(0, 1, 2), to, most = 2)
            4 -> Move.Point(Seat(0))
            5 -> Move.Swap(from, some, listOf(from, to).random(this), other)
            6 -> Move.Write("Lock in", 1, 2, signs = "A7", letters = false, at = listOf(from, to))
            7 -> Move.Flick(from)
            8 -> Move.Arrange(listOf(some, other).sorted().map { PiecePlace(from, it) } + PiecePlace(to, some), piles)
            9 -> Move.Use(Feature.entries.random(this))
            10 -> Move.Press(from, nextBoolean(), button = nextInt(2))
            11 -> Move.Shoot(from, from = 0.takeIf { nextBoolean() }, behind = 0.takeIf { nextBoolean() })
            12 -> Move.Tilt(from)
            13 -> Move.Strike(from, some)
            14 -> Move.Touch(from, some, nextBoolean())
            15 -> Move.Hold(from)
            16 -> Move.Pull(from)
            17 -> Move.Fill(from, lines = 3, most = 5)
            18, 19 -> Move.PointAt(from, some, listOf(null, "Use", "Give").random(this))
            20 -> EarlyEnd.RESIGNING.ask
            21 -> Move.Play(from, listOf(0, 1, 2), to, most = nextInt(2, 4), word = "Lay", isSpelled = true)
            22 -> Move.Play(from, listOf(some), to, word = "Lay it", turn = 90 * nextInt(4))
            23 -> Move.Play(from, listOf(0, 1, 2), to, most = nextInt(2, 4), word = listOf("Lay", "Drop").random(this), least = 2)
            else -> Move.Say("Pass", listOf(from).filter { nextBoolean() }, token = Token(0, "Key").takeIf { nextBoolean() })
        }
    }

    /** Any shape at all, or one that can be laid. */
    private fun Random.laid(lay: Move.Lay) = Laid(lay.set, (if (nextBoolean()) lay.shapes else Polyomino.entries).ifEmpty { Polyomino.entries }.random(this), nextInt(Laid.LIES), nextInt(-2, 22), nextInt(-2, 22))

    private fun <S> play(game: Game<S>, players: Int, seed: Long, steps: Int) {
        val random = Random(seed)
        // First by those that most tables have, which a few at random may all miss
        val rules = (if (seed == 1L) Rules.DEFAULT else game.anyRules(random)).fitted(game.options, players)
        var last: Seat? = null
        var played = 0

        val matches = generateSequence(Match.start(game, players, rules, seed)) { match ->
            match.onward ?: match.movers(random).randomOrNull(random)?.let { seat ->
                val shown = match.snapshot(seat)

                val asks = ++played <= STEPS || played % ASKED_EVERY == 0
                if (asks) ask("${game.name}, $players players, seed $seed, version ${match.version}", shown.view, shown.moves, fresh = seat != last, random)
                // Or nobody, so that whoever is asked next has picked nothing, as what they picked was of a table long gone
                last = seat.takeIf { asks }
                match.play(seat, checkNotNull(shown.sensibleMove(random)), match.version)
            } ?: match.takeIf { it.timer != null }?.timeUp()
        }
        matches.take(steps).last()
    }

    /** What a seat is offered that is shown [view] and [moves], and again after each of a few touches. Unless it is [fresh], it may still have picked something. */
    private fun ask(told: String, view: TableView, moves: List<Move>, fresh: Boolean, random: Random) {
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
                (if (now.typed == null) emptyMap() else KEYS).map { (named, key) -> mapOf("type" to named) to { chosen = now.type(key) } }
            val (question, touch) = touches.randomOrNull(random) ?: return

            touch()
            ask(question)
        }

        // For a moment it has nothing to do
        offered = emptyList()
        ask(mapOf("between" to true))
    }

    private fun Offer.told(pieces: Map<PileId, IntRange>): Map<String, Any?> {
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
            "spots" to spots,
            "hold" to hold,
            "pull" to pull,
            "lay" to lay.values,
            "withheld" to withheld,
            "fill" to fill,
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

    private fun assertAlike() {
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
