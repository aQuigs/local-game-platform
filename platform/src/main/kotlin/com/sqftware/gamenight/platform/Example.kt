package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.LONGEST_SAID
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.table.settledDeal
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// Several times what any game deals
internal const val MOST_EXAMPLE_PILES = 1_000
internal const val MOST_EXAMPLE_PIECES = 2_000

/** Who sits at the table of an [Example], from the seat it is seen from. */
private val EXAMPLE_PLAYERS = listOf("Ann", "Bea", "Cy", "Dee", "Eve", "Finn", "Gus", "Hal", "Ivy", "Jo", "Kai", "Lou", "Max", "Nia", "Oz", "Pam")

// As many as sit at most tables
private const val EXAMPLE_SEATS = 4

// No tool or test deals a real game from it, which would show a guest the host's own hand
private const val EXAMPLE_SEED = 0x5EED_0F_E8A3L

// Several times what a recording comes to
private const val MOST_STEPS = 300
private const val LONGEST_STEP = 10_000

// Long enough to read what is said of a move
private const val MOVE_SHOWS = 2_000

/**
 * A table just after the deal, still, as the first of its [players] sees it there without a peek. Where the game has a [Recording], it is
 * that game's deal, of which is [said] what everyone is dealt and does first, and the [steps] of the game follow it, played by the house
 * [rules] there are by default.
 */
@Serializable
data class Example(val view: TableView, val players: List<String>, val steps: List<ExampleStep> = emptyList(), val said: String? = null, val rules: List<HouseRule> = emptyList())

/**
 * The table of an [Example] a step on, shown [after] so many milliseconds of the one before, with what is [said] of the move that led there, which
 * goes on being said while what follows happens by itself. Its [view] has only the piles that changed, and those [gone] are named.
 */
@Serializable
data class ExampleStep(val view: TableView, val after: Int, val said: String? = null, val gone: List<PileId> = emptyList())

/**
 * Seat 0's table once a deal to so many [players], or the nearest the game takes, has settled, with nothing ticking, or the game's [Recording] played
 * from there by the default rules, each move at the pace of [MOVE_SHOWS] and what happens by itself at the game's own. Null where nothing
 * lies on it yet, as in a game of words, and for a [Stocked] game, whose deal would give away what comes with it.
 */
fun Game<*>.example(rules: Rules, players: Int = EXAMPLE_SEATS): Example? {
    if (this is Stocked<*>) return null

    // One that no longer plays is found by a test, and its deal is shown here until then
    recording?.let { replay(it) }?.let { return it }

    val seats = players.coerceIn(this.players)
    val view = settledDeal(seats, rules, EXAMPLE_SEED).seen

    return if (view.piles.all { it.pieces.isEmpty() }) null else Example(view, EXAMPLE_PLAYERS.take(seats))
}

private fun <S> Game<S>.replay(recording: Recording): Example? {
    val played = replayed(recording) ?: return null
    val views = played.map { (match, _) -> match.seen }
    // What happens by itself goes on under what was said of the move that led to it
    val said = played.runningFold(recording.said) { last, (_, move) -> move?.said ?: last }.drop(1)
    val steps = (1..played.lastIndex).map { at ->
        val after = if (played[at].second == null) played[at - 1].first.pause.inWholeMilliseconds.toInt() else MOVE_SHOWS

        step(views[at - 1], views[at], after, said[at])
    }

    return Example(views.first(), EXAMPLE_PLAYERS.take(recording.seats), steps, recording.said, guide(Rules.DEFAULT).rules)
}

private val Match<*>.seen get() = snapshot(Seat(0)).view.unpeeked.copy(ticks = null, draws = null)

/** The step from [before] to [view], with only the piles that changed, unless they would not then lie in the same order, where it has them all. */
internal fun step(before: TableView, view: TableView, after: Int, said: String): ExampleStep {
    val changed = ExampleStep(view.copy(piles = view.piles - before.piles.toSet()), after, said, gone = before.piles.map { it.id } - view.piles.mapTo(HashSet()) { it.id })

    return if (before.then(changed) == view) changed else ExampleStep(view, after, said, gone = before.piles.map { it.id })
}

/** The table after [step], from this one before it. */
private fun TableView.then(step: ExampleStep): TableView {
    val changed = step.view.piles.associateBy { it.id }
    val gone = step.gone.toSet()
    val kept = piles.filter { it.id !in gone }.map { changed[it.id] ?: it }
    val there = kept.mapTo(HashSet()) { it.id }

    return step.view.copy(piles = kept + step.view.piles.filter { it.id !in there })
}

/** Its tables, from the deal on, each whole. */
val Example.views: List<TableView> get() = steps.runningFold(view) { table, step -> table.then(step) }

/** An example sent by another device, made fit for a screen, or null if one of its tables is too large for one. */
internal fun Example.shown(): Example? {
    val steps = steps.take(MOST_STEPS).map { it.copy(after = it.after.coerceIn(0, LONGEST_STEP), said = it.said?.shown(LONGEST_SAID), gone = it.gone.take(MOST_EXAMPLE_PILES)) }
    val shown = copy(players = players.take(MOST_ENTRIES).map { it.shown() }, steps = steps, said = said?.shown(LONGEST_SAID), rules = rules.shown())

    return shown.takeIf { shown.views.none { it.piles.size > MOST_EXAMPLE_PILES || it.piles.sumOf { pile -> pile.pieces.size } > MOST_EXAMPLE_PIECES } }
}

/** An example as every guest that asks for it is sent it, written once. */
internal class Answer(val example: Example) {
    val written: String by lazy { example.written() }
}

/**
 * Examples of tables, each made once and off the main thread, however many ask for it. A game's recording is the same at every table,
 * played by the default rules, while its deal is shown as each table would be dealt.
 */
object Examples {
    private val made = ConcurrentHashMap<Any, Lazy<Answer?>>()

    /** As [Game.example] for so many [players], or as many as sit at most tables where that is not known. */
    suspend fun of(game: Game<*>, rules: Rules, players: Int? = null): Example? = answer(game, rules, players ?: EXAMPLE_SEATS)?.example

    internal suspend fun answer(game: Game<*>, rules: Rules, players: Int): Answer? = withContext(Dispatchers.Default) {
        val key: Any = if (game.recording == null) Triple(game, rules, players) else game

        made.computeIfAbsent(key) { lazy { game.example(rules, players)?.let(::Answer) } }.value
    }
}
