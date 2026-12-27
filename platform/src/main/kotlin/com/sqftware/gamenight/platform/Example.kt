package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.InPlay
import com.sqftware.gamenight.table.LONGEST_PARAGRAPH
import com.sqftware.gamenight.table.LONGEST_SAID
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.nearestTo
import com.sqftware.gamenight.table.played
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.replayed
import com.sqftware.gamenight.table.sizes
import com.sqftware.gamenight.table.wordsAfter
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// Several times what any game deals
internal const val MOST_EXAMPLE_PILES = 1_000
internal const val MOST_EXAMPLE_PIECES = 2_000

private val PLAYERS = listOf("Ann", "Bea", "Cy", "Dee", "Eve", "Finn", "Gus", "Hal", "Ivy", "Jo", "Kai", "Lou", "Max", "Nia", "Oz", "Pam")

// As many as sit at most tables
internal const val EXAMPLE_SEATS = 4

// Several times what a recording comes to
internal const val MOST_STEPS = 1_000
private const val LONGEST_STEP = 10_000

// Longer than balls take from one table to the next, in milliseconds
private const val RESTS = 250

// Long enough to read what is said of a move
private val MOVE_SHOWS = 2.seconds

/**
 * A table in the middle of a game, still, as the first of its [players] sees it there without a peek. Where the game has a [Recording], it is
 * that game's deal, of which is [said] what everyone is dealt and does first, and the [steps] of the game follow it, played by the house
 * [rules] there are by default. How to play then opens with its table after the first [still] steps. Under it come the [lessons], by the house
 * rules of the table that asks.
 */
@Serializable
data class Example(
    val view: TableView,
    val players: List<String>,
    val steps: List<ExampleStep> = emptyList(),
    val said: String? = null,
    val rules: List<HouseRule> = emptyList(),
    val still: Int = 0,
    val lessons: List<Lesson> = emptyList(),
) {
    /** Its tables, from the deal on, each whole. */
    val views: List<TableView> by lazy { steps.runningFold(view) { table, step -> table.then(step) } }

    /** What is drawn on each sketch by each of its [views]. */
    val drawn: List<Map<Int, Drawing>> by lazy { steps.runningFold(emptyMap()) { drawn, step -> if (step.drawings.isEmpty()) drawn else drawn + step.drawings } }
}

/**
 * The table of an [Example] a step on, shown [after] so many milliseconds of the one before, with what is [said] of the move that led there, which
 * goes on being said while what follows happens by itself. Its [view] has only the piles that changed, and those [gone] are named. What is new on
 * a sketch comes in [drawings], by its number, each as a whole.
 */
@Serializable
data class ExampleStep(val view: TableView, val after: Int, val said: String? = null, val gone: List<PileId> = emptyList(), val drawings: Map<Int, Drawing> = emptyMap())

/**
 * What the game shows of itself [in play][Game.inPlay], from seat 0 and with nothing ticking, as it is [shownBy] a table of these [rules] and so
 * many [players]. Each move of a [Recording] comes at the pace of [MOVE_SHOWS], and what happens by itself at the game's own. Null for one that
 * no longer plays, which a test finds.
 */
fun Game<*>.example(rules: Rules, players: Int = EXAMPLE_SEATS): Example? = when (val shown = inPlay) {
    is Recording -> replay(shown, MOVE_SHOWS)
    is MidGame -> shownBy(shown, rules, players).let { (by, seats) -> Example(played(shown, seats, by).seen, seated(seats)) }
}?.copy(
    // Each scene worked out here, rather than on the main thread once it is drawn
    lessons = howToPlay(rules).onEach { it.shows?.scenes?.size },
)

/**
 * The rules and seats that [shown] has at a table of these: a recording's own, and the usual ones for a [Stocked] game, for what is [drewForExample]
 * to be known. With as many seats as it asks for itself, or else as [players], or as near as the rules are for.
 */
internal fun Game<*>.shownBy(shown: InPlay, rules: Rules, players: Int): Pair<Rules, Int> = when (shown) {
    is Recording -> Rules.DEFAULT to shown.seats
    is MidGame -> if (this is Stocked<*>) Rules.DEFAULT to (shown.seats ?: EXAMPLE_SEATS).coerceIn(this.players) else rules to (shown.seats ?: players).let { seats ->
        sizes.filter { rules.playedBy(this, it) == rules }.nearestTo(seats) ?: seats.coerceIn(this.players)
    }
}

/** Who sits at the table of an [Example] with so many [seats], from the seat it is seen from. */
internal fun seated(seats: Int): List<String> = PLAYERS.take(seats)

/** What its [example] was dealt, by the names of [Stocked.drew], none of which is new to a player who has read How to play. */
internal fun <S> Stocked<S>.drewForExample(): List<String> = shownBy(inPlay, Rules.DEFAULT, EXAMPLE_SEATS).let { (rules, seats) -> drew(start(seats, rules, inPlay.seed)) }

/** The whole of a [recording], with the table before each of its moves shown for as long as [moveShows]. */
fun <S> Game<S>.replay(recording: Recording, moveShows: Duration = MOVE_SHOWS): Example? {
    val played = replayed(recording, moveShows) ?: return null
    val views = played.map { (came, _) -> came.match.seen }
    // What happens by itself goes on under what was said of the move that led to it
    val said = played.runningFold(recording.said) { last, (_, move) -> move?.said?.ifEmpty { null } ?: last }.drop(1)
    val steps = (1..played.lastIndex).map { at ->
        val (came, by) = played[at]

        step(views[at - 1], views[at], came.wait.inWholeMilliseconds.toInt(), said[at]).copy(drawings = by?.drawings.orEmpty())
    }
    // Once what its last move led to has happened by itself, which is just before the next
    val still = played.indices.filter { played[it].second != null }.getOrElse(recording.still) { played.size } - 1

    return Example(views.first(), seated(recording.seats), steps, recording.said, guide(Rules.DEFAULT).rules, still)
}

/** What its first seat sees, without a peek and with nothing ticking. */
val Match<*>.seen: TableView get() = snapshot(Seat(0)).view.unpeeked.copy(ticks = null, draws = null)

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

/** How many steps in the next table is that stays a while after [step], past those gone in no time as balls roll, as example.js has it on the page. */
fun Example.restAfter(step: Int): Int = (step + 1..steps.lastIndex).firstOrNull { steps[it].after >= RESTS } ?: steps.size

/** An example sent by another device, made fit for a screen, or null if one of its tables is too large for one. */
internal fun Example.shown(): Example? {
    val steps = steps.take(MOST_STEPS).map { it.copy(after = it.after.coerceIn(0, LONGEST_STEP), said = it.said?.shown(LONGEST_SAID), gone = it.gone.take(MOST_EXAMPLE_PILES), drawings = it.drawings.shown()) }
    val shown = copy(players = players.take(MOST_ENTRIES).map { it.shown() }, steps = steps, said = said?.shown(LONGEST_SAID), rules = rules.shown(), still = still.coerceIn(0, steps.size), lessons = lessons.take(MOST_ENTRIES).map { it.shown() })
    // One at a time, as all of them at once could take more memory than a phone has, where each is too large
    val tables = steps.asSequence().runningFold(view) { table, step -> table.then(step) }.map { it.piles }
    val scenes = shown.lessons.flatMap { it.shows?.scenes.orEmpty() }.flatMap { it.table.piles + it.next?.piles.orEmpty() }

    return shown.takeIf { (tables + sequenceOf(scenes)).all { it.fits } }
}

private val List<PileView>.fits get() = size <= MOST_EXAMPLE_PILES && sumOf { it.pieces.size } <= MOST_EXAMPLE_PIECES

private fun Lesson.shown() = Lesson(says.shown(LONGEST_PARAGRAPH), title.shownIfAny(LONGEST_LABEL), shows?.takeIf { it.scenes.isNotEmpty() }?.shown())

private fun Illustration.shown() = copy(scenes = scenes.take(MOST_ENTRIES).map { it.copy(caption = it.caption.shownIfAny(LONGEST_PARAGRAPH)) }, described = described.shown(LONGEST_PARAGRAPH))

/** Where nothing need be said. */
private fun String.shownIfAny(longest: Int) = if (isEmpty()) "" else shown(longest)

private fun Map<Int, Drawing>.shown() = entries.take(MOST_ENTRIES).associate { (sketch, drawing) -> sketch to Drawing() + drawing.done }

/** An example as every guest that asks for it is sent it, packed once. */
internal class Answer(val example: Example) {
    val packed: String by lazy { example.packed() }

    /** Whether a device that knows no words later than [wire] can show it. */
    fun isKnownAt(wire: Int) = wire >= TABLE_WIRE || (example.steps.map { it.view } + example.view).all { it.wordsAfter(wire).isEmpty() }

    /** Only the table that How to play opens with and what is told under it, for an app that cannot read the rest. */
    val still: Example by lazy { example.copy(view = example.views[example.still], steps = emptyList(), said = null, still = 0) }
}

/**
 * Examples of tables, each made once and off the main thread, however many ask for it.
 */
object Examples {
    private val made = ConcurrentHashMap<Triple<Game<*>, Rules, Pair<Rules, Int>>, Lazy<Answer?>>()
    private val glimpses = ConcurrentHashMap<Game<*>, Lazy<Example?>>()

    /** As [Game.example] for so many [players], or as many as sit at most tables where that is not known. */
    suspend fun of(game: Game<*>, rules: Rules, players: Int? = null): Example? = answer(game, rules, players ?: EXAMPLE_SEATS)?.example

    /** As [Game.glimpsed]. */
    suspend fun glimpseOf(game: Game<*>): Example? = withContext(Dispatchers.Default) { glimpses.computeIfAbsent(game) { lazy { game.glimpsed() } }.value }

    internal suspend fun answer(game: Game<*>, rules: Rules, players: Int): Answer? = withContext(Dispatchers.Default) {
        // What it is told by is the table's own rules, whatever it is shown by
        made.computeIfAbsent(Triple(game, rules, game.shownBy(game.inPlay, rules, players))) { lazy { game.example(rules, players)?.let(::Answer) } }.value
    }
}
