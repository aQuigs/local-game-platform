package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.asSent
import com.sqftware.gamenight.platform.sounds
import com.sqftware.gamenight.table.Desk
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.fewestAndMost
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.transport.lan.answers
import java.util.Locale
import kotlin.random.Random
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 2L
private const val STEPS = 60

/** What the page works out with the roll it shows. */
private val UNHEARD = setOf(Cue.DIE_ROLLED, Cue.DICE_ROLLED)

/** One that is dropped is heard only as it lands. */
private val LATE = WAITS.keys - Cue.PIECE_DROPPED

/**
 * What is heard of the pieces is worked out by `moves` for the app and by `heard.js` for the page, which must come to the same, and to nothing late. So is
 * how a timer ticks, by `ticking`, how fast what rolls or slides on a board goes, by `rolling`, whose turn it is, by `isTurnOf`, and when they are told so, by `isCalled`.
 */
class HeardAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val questions by lazy { folder.newFile() }
    private val asking by lazy { questions.bufferedWriter() }
    private val late = mutableListOf<String>()

    @Test
    fun inEveryGame() {
        ofEveryGame { game ->
            // Each asks a page of its own, as one would take minutes over them all
            HeardAlikeTest().run {
                folder.create()
                try {
                    for (players in game.fewestAndMost) for (seed in 1..GAMES) play(game, players, seed)
                    assertAlike()
                } finally {
                    folder.delete()
                }
            }
        }
    }

    /** As loud as each thing was hit, but never as the balls roll. */
    @Test
    fun ofAPoolTableAsItsBallsHitThings() {
        val ball = PoolTable.Ball(3, 0, 0)
        val table = PoolTable(listOf(PoolTable.Ball(0, 900, 900), ball), tick = 4)
        val hits = PoolTable.On.entries.mapIndexed { at, on -> PoolTable.Hit(on, at * 13, 100 - at * 20) }

        for (shown in listOf(table.copy(tick = 5, hits = hits), table.copy(hits = hits), table.copy(listOf(ball.copy(x = 700, y = -300)), tick = 5))) {
            ask("$table, then $shown", null, Seat(0), view(table), view(shown))
        }

        assertAlike()
    }

    @Test
    fun ofABoardWithPocketsAsItsRingsHitThings() {
        val board = PocketBoard(listOf(PocketBoard.Ring(3, 0, 0, 0)), sides = emptyList(), teams = emptyList(), tick = 4)
        val hits = PocketBoard.On.entries.mapIndexed { at, on -> PocketBoard.Hit(on, at * 13, 100 - at * 20) }

        for (shown in listOf(board.copy(tick = 5, hits = hits), board.copy(hits = hits))) ask("$board, then $shown", null, Seat(0), view(board), view(shown))

        assertAlike()
    }

    private fun view(piece: Piece): TableView {
        val kind = when (piece) {
            is Ring -> PieceKind.RING
            is Lane -> PieceKind.LANE
            is Desk -> PieceKind.DESK
            is PoolTable -> PieceKind.POOL_TABLE
            is PocketBoard -> PieceKind.POCKET_BOARD
            else -> error("$piece is no toy")
        }

        return TableView(listOf(PileView(PileId("toy"), "", PileLayout.STACK, listOf(piece), kind = kind)))
    }

    private fun assertAlike() {
        asking.close()
        val answers = folder.answers(questions, mapOf("heard.mjs" to "/browser/heard.js", "live.js" to "/browser/live.js", "heard-alike.mjs" to "/heard-alike.mjs"), "heard-alike.mjs")

        assertEquals(emptyList<String>(), late + answers.readLines().filter { it.isNotEmpty() })
    }

    private fun <S> play(game: Game<S>, players: Int, seed: Long, rules: Rules = movesShown) {
        val random = Random(seed)
        val start: Pair<Match<S>, Move?> = Match.start(game, players, rules.fitted(game.options, players), seed) to null

        val steps = generateSequence(start) { (match) ->
            match.onward?.let { it to null } ?: match.able.randomOrNull(random)?.let { seat ->
                val move = checkNotNull(match.snapshot(seat).sensibleMove(random))

                checkNotNull(match.play(seat, move, match.version)) to move
            } ?: match.takeIf { it.timer != null }?.let { it.timeUp() to null }
        }

        for ((before, after) in steps.take(STEPS).zipWithNext()) {
            val (now, made) = after

            for (seat in setOf(Seat(0), now.seats.last())) {
                val was = before.first.snapshot(seat)

                ask("${game.name}, $players players, seed $seed, version ${now.version}, $seat, $made", made, seat, was, now.snapshot(seat), was.moves)
            }
        }
    }

    private fun ask(asked: String, made: Move?, seat: Seat, was: TableView, shown: TableView, offered: List<Move> = emptyList()) =
        ask(asked, made, seat, still(was), still(shown), offered)

    private fun still(view: TableView) = Snapshot(version = 0, view, moves = emptyList(), offeredSince = 0, toAct = emptySet(), outcome = null)

    private fun ask(asked: String, made: Move?, seat: Seat, before: Snapshot, now: Snapshot, offered: List<Move>) {
        val (was, shown) = before.view to now.view
        val heard = moves(was, shown).toSet()
        if (made?.goesElsewhere == true && heard.isNotEmpty() && LATE.containsAll(heard)) late += "$asked: is only heard late, as $heard"

        val timed = later(was, shown, offered)
        val rolled = rolling(was, shown, offered)
        val all = heard + timed.map { it.first } + rolled.keys + listOfNotNull(shown.ticking?.first)
        val unready = all.map { if (it is Softly) it.what else it }.toSet() - (was.sounds + shown.sounds).toSet()
        if (unready.isNotEmpty()) late += "$asked: is heard with $unready, which its table does not have ready"

        val beats = timed.map { (heard, after) -> if (heard is Softly) "${heard.what} $after ${heard.percent}" else "$heard $after" }
        val ticking = listOfNotNull(shown.ticking?.let { (cue, every) -> "$cue every $every" })
        val rolls = rolled.map { (cue, sound) -> "$cue at %.3f, %.3f".format(Locale.ROOT, sound.first, sound.second) }
        val turn = listOfNotNull("turn".takeIf { now.isTurnOf(seat) }, "called".takeIf { Cue.YOUR_TURN in cues(before, now, seat) }, "called at first".takeIf { Cue.YOUR_TURN in cues(null, now, seat) })
        val app = ((heard - UNHEARD).map { it.name }.sorted() + beats + ticking + rolls + turn + "wants ${shown.sounds}").joinToString(",")
        asking.appendLine(listOf(JsonPrimitive(asked), seat.index, JsonPrimitive(app), before.asSent(), now.asSent(), Json.encodeToString(ListSerializer(Move.serializer()), offered)).joinToString(",", "[", "]"))
    }

    /** By the rules alone, whatever the screen makes of it. */
    private val Move.goesElsewhere get() = when (this) {
        is Move.Swap -> true
        is Move.Play -> from != to
        is Move.Take -> from != to
        is Move.Flip -> from != to
        else -> false
    }
}
