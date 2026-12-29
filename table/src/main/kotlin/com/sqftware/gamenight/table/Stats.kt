package com.sqftware.gamenight.table

import kotlin.time.Duration
import kotlinx.serialization.Serializable

/**
 * One step of a game, from the state [before] to the one [after]: [seat] made [move], or neither where it happened by itself. It came
 * after so [long], for which play stopped without [awaited], if it did without just one seat. A move that came to nothing, as a wrong try, is no part of it.
 */
class Change<S>(val before: S, val after: S, val seat: Seat?, val move: Move?, internal val awaited: Seat?, internal val long: Duration = Duration.ZERO) {
    /** Whether [what] holds from here on, and did not before. */
    fun starts(what: (S) -> Boolean): Boolean = what(after) && !what(before)

    /** What [seat] did by this, if it did anything. */
    fun moveOf(seat: Seat): Move? = move.takeIf { this.seat == seat }

    /** How much this added to [what]. */
    fun added(what: (S) -> Int): Int = what(after) - what(before)

    internal val isNothing: Boolean get() = move == null && before === after

    internal fun after(long: Duration) = Change(before, after, seat, move, awaited, long)
}

/** What a number is of, which is how a screen writes it. */
enum class Measure { COUNT, SECONDS, MILLIS, DOLLARS }

/** All that a game was: its [changes], and what was [drawn] on each of its sketches, by its number. */
internal data class Past<S>(val changes: List<Change<S>>, val drawn: Map<Int, Drawing>)

/** A number for each seat under a [label], worked out [of] all that a game was, or null where there is none for it. It may take long where it [readsDrawings]. */
class Stat<S> internal constructor(val label: String, internal val measure: Measure, internal val readsDrawings: Boolean, internal val of: (Past<S>) -> (Seat) -> Int?) {
    internal constructor(label: String, measure: Measure, of: (List<Change<S>>, Seat) -> Int?) : this(label, measure, readsDrawings = false, { (changes) -> { seat -> of(changes, seat) } })
}

/** How many changes [are] one for a seat, which null is not. */
fun <S> count(label: String, are: Change<S>.(Seat) -> Boolean?): Stat<S> = sum(label) { if (are(it) == true) 1 else 0 }

/** As [count], where whether a change is one may turn on those [earlier], as a card found where it was seen before. */
fun <S> countRemembering(label: String, are: Change<S>.(seat: Seat, earlier: List<Change<S>>) -> Boolean): Stat<S> =
    Stat(label, Measure.COUNT) { changes, seat -> changes.indices.count { changes[it].are(seat, changes.subList(0, it)) } }

fun <S> sum(label: String, measure: Measure = Measure.COUNT, of: Change<S>.(Seat) -> Int?): Stat<S> = Stat(label, measure) { changes, seat -> changes.sumOf { it.of(seat) ?: 0 } }

/** The most that any change comes to. A seat for which it is always null has none. */
fun <S> most(label: String, measure: Measure = Measure.COUNT, of: Change<S>.(Seat) -> Int?): Stat<S> = Stat(label, measure) { changes, seat -> changes.mapNotNull { it.of(seat) }.maxOrNull() }

fun <S> fewest(label: String, measure: Measure = Measure.COUNT, of: Change<S>.(Seat) -> Int?): Stat<S> = Stat(label, measure) { changes, seat -> changes.mapNotNull { it.of(seat) }.minOrNull() }

/** As [fewest], where what a change comes to may turn on those [earlier], as how long a seat had passed something on before it went. */
fun <S> fewestRemembering(label: String, measure: Measure = Measure.COUNT, of: Change<S>.(seat: Seat, earlier: List<Change<S>>) -> Int?): Stat<S> =
    Stat(label, measure) { changes, seat -> changes.indices.mapNotNull { changes[it].of(seat, changes.subList(0, it)) }.minOrNull() }

/** The most changes in a row that [are] one for a seat, until one that is not, where null is neither. */
fun <S> mostInARow(label: String, are: Change<S>.(Seat) -> Boolean?): Stat<S> = Stat(label, Measure.COUNT) { changes, seat ->
    changes.mapNotNull { it.are(seat) }.longestRun()
}

/** What a seat has of it as the game ends, if anything. */
fun <S> atTheEnd(label: String, measure: Measure = Measure.COUNT, of: S.(Seat) -> Int?): Stat<S> = Stat(label, measure) { changes, seat -> changes.last().after.of(seat) }

/** What each seat did [of] all that was drawn, on each sketch by its number, in a game that was over at the [last] state. */
fun <S> ofDrawings(label: String, of: (last: S, drawn: Map<Int, Drawing>) -> (Seat) -> Int?): Stat<S> =
    Stat(label, Measure.COUNT, readsDrawings = true) { (changes, drawn) -> of(changes.last().after, drawn) }

/** How often a seat chose the top card of [pile], in a game where that is a move of its own. A new deal takes cards from there too, which nobody drew. */
fun <S> drawsFrom(pile: PileId, label: String): Stat<S> = count(label) { seat -> (moveOf(seat) as? Move.Flip)?.from == pile }

/** The hands that a seat scored for, in a game where only whoever wins one does. */
fun <S> handsWon(scores: (S) -> Scores): Stat<S> = count("Hands won") { seat -> gained(seat, scores) > 0 }

/** The most that a seat, or its side, scored at once, which is its worst where a low score wins. */
fun <S> mostScored(label: String, scores: (S) -> Scores): Stat<S> = most(label) { seat -> gained(seat, scores).takeIf { it > 0 } }

/** What this added to the score of [seat], or of its side. */
fun <S> Change<S>.gained(seat: Seat, scores: (S) -> Scores): Int {
    val side = scores(after).sideOf(seat)

    return added { scores(it).getValue(side) }
}

/** How many there were of something in the whole game, [one] or [many] as they are called. */
class Total<S>(val one: String, val many: String = "${one}s", internal val of: Change<S>.() -> Int)

/** What a game is played in, such as hands, each of which ends with a change that [ends] it. Where [points] are kept, a chart shows them as each ended, under [label]. Where others answer within a turn, only a game can tell when that ends, so it is a round of its own. */
class Rounds<S>(val one: String, val many: String = "${one}s", val label: String = "Score after each $one", internal val measure: Measure = Measure.COUNT, internal val points: ((S) -> Scores)? = null, internal val ends: Change<S>.() -> Boolean)

/** A game in which everyone plays at once against the time, from when it [isOn]. A chart shows their [points] as that went by, under [label]. */
class Race<S>(val label: String, internal val points: (S) -> Scores, internal val isOn: (S) -> Boolean = { true })

/**
 * What players may like to know of a game once it is over, worked out from all that changed in it. Any of it may tell of what was hidden until then.
 * Every game has some of its own, or says that it has [none], so that no new one is without any unnoticed. The turns and the time that each seat took come with them.
 */
class Stats<S>(vararg val own: Stat<S>, val rounds: Rounds<S>? = null, val totals: List<Total<S>> = emptyList(), val race: Race<S>? = null) {

    internal val areAny: Boolean get() = own.isNotEmpty() || rounds != null || totals.isNotEmpty() || race != null

    /** Whether working it out may take long, as it does to go through whatever was drawn. */
    val readsDrawings: Boolean get() = own.any { it.readsDrawings }

    internal fun of(past: Past<S>, seats: List<Seat>, hasTurns: Boolean): Results {
        val changes = past.changes
        // A game of one round is played in turns, and there is only the score to chart, which the result says
        val ended = rounds?.let { rounds -> changes.filter(rounds.ends) }?.takeIf { it.size > 1 }
        val isInTurns = hasTurns && seats.size > 1
        val turns = if (isInTurns && ended == null) turns(changes, seats) else null
        val took = if (isInTurns) ResultLine("Time taken", seats.map { seat -> changes.filter { it.awaited == seat }.long.toInt() }, Measure.SECONDS) else null

        val played = if (ended != null) Count(ended.size, rounds.one, rounds.many) else turns?.let { Count(it.sum(), "turn", "turns") }
        val counted = listOfNotNull(played) + totals.map { total -> Count(changes.sumOf(total.of), total.one, total.many) }
        val lines = listOfNotNull(turns?.takeIf { it.distinct().size > 1 }?.let { ResultLine("Turns", it) }) + own.map { stat -> ResultLine(stat.label, seats.map(stat.of(past)), stat.measure) } + listOfNotNull(took)

        return Results(
            counted.filter { it.count > 0 },
            changes.long,
            lines.filter { line -> line.numbers.any { it != null && it != 0 } },
            race?.let { chart(it, changes) } ?: ended?.let { ends -> rounds.points?.let { chart(rounds, listOf(changes.first().before) + ends.map { it.after }, changes.last().after, it) } },
        )
    }

    /** In seconds. */
    private val List<Change<S>>.long: Long get() = fold(Duration.ZERO) { all, change -> all + change.long }.inWholeSeconds

    /** How many each seat had, as runs of its moves that nobody else was waited on for. */
    private fun turns(changes: List<Change<S>>, seats: List<Seat>): List<Int> {
        val moved = changes.filter { it.seat != null && it.seat == it.awaited }.map { it.seat }

        return seats.map { seat -> moved.indices.count { moved[it] == seat && (it == 0 || moved[it - 1] != seat) } }
    }

    /** As each round [ended], and then as the game was [over], which may be before the last round was. */
    private fun chart(rounds: Rounds<S>, ended: List<S>, over: S, points: (S) -> Scores): Chart? {
        val states = if (points(over) == points(ended.last())) ended else ended + over
        val last = states.lastIndex
        val steps = minOf(last, Chart.MOST)

        return Chart(rounds.label, last, courses((0..steps).map { points(states[it * last / steps]) }), rounds.measure).takeIf { it.courses.isNotEmpty() }
    }

    /** Null for one that was not timed, or was over within a second. */
    private fun chart(race: Race<S>, changes: List<Change<S>>): Chart? {
        val raced = changes.dropWhile { !race.isOn(it.before) }.ifEmpty { return null }
        val states = raced.runningFold(Duration.ZERO to raced.first().before) { (time), change -> time + change.long to change.after }
        val took = states.last().first
        val seconds = took.inWholeSeconds.toInt()
        val steps = minOf(seconds, Chart.MOST)
        if (steps == 0) return null

        // In plain nanoseconds, since Java's optimized code for a Duration times 0 has divided by the 0, and crashed
        val long = took.inWholeNanoseconds
        val shown = (0..steps).map { step -> states.last { (time) -> time.inWholeNanoseconds <= long * step / steps }.second }

        return Chart(race.label, seconds, courses(shown.map(race.points)), isTimed = true)
    }

    private fun courses(scores: List<Scores>) = scores.last().keys.map { side -> Course(side, scores.map { it[side] ?: 0 }) }

    companion object {
        /** For a game of which there is nothing to tell. */
        fun <S> none(): Stats<S> = Stats()
    }
}

/** A finished game in numbers, alike for every seat. It went on for so many [seconds]. */
@Serializable
data class Results(val totals: List<Count>, val seconds: Long, val lines: List<ResultLine>, val chart: Chart? = null) {
    companion object {
        /** In letters, past which what a label says is not shown. */
        const val LONGEST_LABEL = 40
    }
}

@Serializable
data class Count(val count: Int, val one: String, val many: String) {
    override fun toString() = "$count ${if (count == 1) one else many}"
}

/** One of the [numbers] for each seat in turn, or null for one that has none. */
@Serializable
data class ResultLine(val label: String, val numbers: List<Int?>, val measure: Measure = Measure.COUNT)

/** How each side's points went over so many [rounds], from the deal on, or over so many seconds where it [isTimed]. */
@Serializable
data class Chart(val label: String, val rounds: Int, val courses: List<Course>, val measure: Measure = Measure.COUNT, val isTimed: Boolean = false) {
    /** Whether it can be drawn, which what another device sent may not be. */
    val isWhole: Boolean get() = courses.map { it.points.size }.distinct().singleOrNull() in 2..MOST + 1 && courses.none { it.side.isEmpty() }

    /** How many rounds had been played at [step] of the points of a course. */
    fun roundAt(step: Int): Int = step * rounds / courses.first().points.lastIndex

    companion object {
        /** As many steps as a phone is wide enough to show. */
        const val MOST = 60
    }
}

@Serializable
data class Course(val side: Set<Seat>, val points: List<Int>)
