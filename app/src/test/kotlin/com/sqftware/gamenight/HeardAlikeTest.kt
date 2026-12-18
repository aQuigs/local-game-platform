package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Tune
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.transport.lan.answers
import com.sqftware.gamenight.ui.table.wins
import kotlin.random.Random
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

/** What is heard of the pieces is worked out by `moves` for the app and by `heard.js` for the page, which must come to the same, and to nothing late. So is who has won, by `wins`, and how a timer ticks, by `ticking`. */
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
        asking.close()

        val answers = folder.answers(questions, mapOf("heard.mjs" to "/browser/heard.js", "heard-alike.mjs" to "/heard-alike.mjs"), "heard-alike.mjs")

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

            for (seat in setOf(Seat(0), now.seats.last())) ask("${game.name}, $players players, seed $seed, version ${now.version}, $seat, $made", made, seat, before.first.snapshot(seat).view, now.snapshot(seat).view)
        }
    }

    private fun ask(asked: String, made: Move?, seat: Seat, was: TableView, shown: TableView) {
        val heard = moves(was, shown, seat).toSet()
        if (made?.goesElsewhere == true && heard.isNotEmpty() && LATE.containsAll(heard)) late += "$asked: is only heard late, as $heard"

        val beats = (shown.piles.flatMap { it.pieces }.filterIsInstance<Prop>().flatMap { it.beats } + later(was, shown)).map { (heard, after) -> "${(heard as? Tune)?.tune ?: heard} $after" }
        val won = wins(was, shown, own = seat).map { win -> "${win.seat.index} wins ${win.ahead} by ${win.bets.map { (bet, paid) -> "${bet.name}${bet.seat?.index ?: ""} $paid" }}" }
        val ticking = listOfNotNull(shown.ticking?.let { (cue, every) -> "$cue every $every" })
        val app = ((heard - UNHEARD).map { it.name }.sorted() + beats + won + ticking).joinToString(",")
        asking.appendLine("${buildJsonArray { add(asked); add(seat.index); add(app); listOf(was, shown).forEach { add(Json.encodeToJsonElement(TableView.serializer(), it)) } }}")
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
