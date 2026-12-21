package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.Tune
import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Maze
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.transport.lan.answers
import com.sqftware.gamenight.ui.table.wins
import java.util.Locale
import kotlin.random.Random
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val GAMES = 2L
private const val STEPS = 60

/** What the page has no sound for, or works out with the roll it shows. */
private val UNHEARD = setOf(Cue.CARD_MOVED, Cue.DIE_ROLLED, Cue.DICE_ROLLED, Cue.PIGS_ROLLED, Cue.TRAY_SHAKEN, Cue.WHEEL_SPUN)

/** One that is dropped is heard only as it lands. */
private val LATE = WAITS.keys - Cue.PIECE_DROPPED

/**
 * What is heard of the pieces is worked out by `moves` for the app and by `heard.js` for the page, which must come to the same, and to nothing late. So is
 * what a slot machine keeps going, by `kept`, who has won, by `wins`, how a timer ticks, by `ticking`, how fast pucks roll, by `rolling`, and whether a ball rolls in a chute, by `chuteRolling`.
 */
class HeardAlikeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val questions by lazy { folder.newFile() }
    private val asking by lazy { questions.bufferedWriter() }
    private val late = mutableListOf<String>()

    @Test
    fun inEveryGame() {
        for (game in Catalog) {
            for (players in setOf(game.players.first, game.players.last)) for (seed in 1..GAMES) play(game, players, seed)
        }

        assertAlike()
    }

    /** Which random play never gets to, as every seat may always tilt and so the timer that rolls the balls never runs out. */
    @Test
    fun ofAMazeAsItsBallRollsAndIsSetAtTheStartForTheNextRound() {
        fun view(maze: Maze) = TableView(listOf(PileView(PileId("board", Seat(0)), "", PileLayout.STACK, listOf(maze), kind = PieceKind.MAZE)))
        val rolling = Maze(1500, 2180, knocks = 1)
        val next = Maze(400, 300, round = 1)

        for ((was, shown) in listOf(rolling.copy(x = 1550), rolling.copy(knocks = 2), rolling.copy(hole = 3), next).map { rolling to it } + (rolling.copy(hole = 3) to next)) {
            ask("$was, then $shown", null, Seat(0), view(was), view(shown))
        }

        assertAlike()
    }

    /** Which random play never gets to, as the barrel is hardly poured out in so few steps. Whoever holds them hears none of it from the views. */
    @Test
    fun ofMonkeysAsAHookCatchesAndAsOneLandsOrIsPouredOutButNotOfThoseItsSeatHolds() {
        val pile = PileId("toy")
        fun view(toy: Monkeys) = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(toy), kind = PieceKind.MONKEYS)))
        val toy = Monkeys(listOf(Monkeys.Monkey(1000, 300)))

        for (shown in listOf(toy.copy(catches = 1), toy.copy(landings = 1), toy.copy(landings = 1, tip = 80_000), toy.copy(tip = Monkeys.TIPPED))) {
            for (offered in listOf(emptyList(), listOf(Move.Hold(pile)), listOf(Move.Hold(PileId("other"))))) ask("$toy, then $shown, offered $offered", null, Seat(0), view(toy), view(shown), offered)
        }

        assertAlike()
    }

    @Test
    fun ofATowerOfBlocksAsItsBlocksStickAndKnockButNotOfTheOneItsSeatHolds() {
        val pile = PileId("toy")
        fun view(tower: BlockTower) = TableView(listOf(PileView(pile, "", PileLayout.STACK, listOf(tower), kind = PieceKind.BLOCK_TOWER)))
        val tower = BlockTower(stuck = 30, turn = 1)

        for (shown in listOf(tower, tower.copy(rubs = 50), tower.copy(stuck = 40, knocked = 250), tower.copy(stage = BlockTower.Stage.FELL, knocked = 20), BlockTower(knocked = 10, turn = 2))) {
            for (offered in listOf(emptyList(), listOf(Move.Hold(pile)))) ask("$tower, then $shown, offered $offered", null, Seat(0), view(tower), view(shown), offered)
        }

        assertAlike()
    }

    private fun assertAlike() {
        asking.close()
        val answers = folder.answers(questions, mapOf("heard.mjs" to "/browser/heard.js", "swing.js" to "/browser/swing.js", "live.js" to "/browser/live.js", "heard-alike.mjs" to "/heard-alike.mjs"), "heard-alike.mjs")

        assertEquals(emptyList<String>(), late + answers.readLines().filter { it.isNotEmpty() })
    }

    private fun <S> play(game: Game<S>, players: Int, seed: Long) {
        val random = Random(seed)
        val start: Pair<Match<S>, Move?> = Match.start(game, players, movesShown.fitted(game.options, players), seed) to null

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

                ask("${game.name}, $players players, seed $seed, version ${now.version}, $seat, $made", made, seat, was.view, now.snapshot(seat).view, was.moves)
            }
        }
    }

    private fun ask(asked: String, made: Move?, seat: Seat, was: TableView, shown: TableView, offered: List<Move> = emptyList()) {
        val heard = moves(was, shown, seat).toSet()
        if (made?.goesElsewhere == true && heard.isNotEmpty() && LATE.containsAll(heard)) late += "$asked: is only heard late, as $heard"

        val beats = (shown.piles.flatMap { it.pieces }.filterIsInstance<Prop>().flatMap { it.beats } + later(was, shown, offered)).map { (heard, after) -> if (heard is Softly) "${heard.what} $after ${heard.percent}" else "${(heard as? Tune)?.tune ?: heard} $after" }
        val kept = shown.piles.flatMap { it.pieces }.filterIsInstance<SlotScreen>().flatMap { it.kept }.map { (heard, from, until) -> "$heard kept $from $until" }
        val won = wins(was, shown, own = seat).map { win -> "${win.seat.index} wins ${win.sum} by ${win.bets.map { (bet, paid) -> "${bet.name}${bet.seat?.index ?: ""} $paid" }}" }
        val ticking = listOfNotNull(shown.ticking?.let { (cue, every) -> "$cue every $every" })
        val rolls = listOfNotNull(rolling(was, shown).takeIf { it > 0 }?.let { "rolling %.3f".format(Locale.ROOT, it) }, "chute rolling".takeIf { chuteRolling(was, shown) })
        val app = ((heard - UNHEARD).map { it.name }.sorted() + beats + kept + won + ticking + rolls).joinToString(",")
        asking.appendLine("${buildJsonArray { add(asked); add(seat.index); add(app); listOf(was, shown).forEach { add(Json.encodeToJsonElement(TableView.serializer(), it)) }; add(Json.encodeToJsonElement(ListSerializer(Move.serializer()), offered)) }}")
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
