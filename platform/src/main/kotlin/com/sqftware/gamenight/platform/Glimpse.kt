package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.MOVE_TAKES
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.goesOn
import com.sqftware.gamenight.table.isTicking
import com.sqftware.gamenight.table.played
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** How long a glimpse goes on, though its last step may take longer. */
private val LASTS = 7.seconds

/** The longest wait that it shows to its end, as for a mouse trap that goes off, but not for a horse race. */
private val LONGEST = 12.seconds

/** How many moves of a recording come before the one its picture is of. */
private const val LEADING_UP = 3

/**
 * A few moves of the game from its [glimpse][Game.glimpse] on, or of a [Recording] around its picture, as the first seat sees them, to be shown
 * over and over from the [still][Example.still]. Null for one that no longer plays, which a test finds.
 */
fun Game<*>.glimpsed(): Example? = when (val shown = glimpse) {
    is Recording -> replay(shown, MOVE_TAKES)?.around()
    is MidGame -> goesOn(shown)
}

/** The part of it that leads up to its picture and goes on from there, from earlier on where little is left after it. */
private fun Example.around(): Example {
    // When each table comes
    val comes = steps.runningFold(0) { at, step -> at + step.after }.map { it.milliseconds }
    val from = minOf(still - LEADING_UP, comes.indexOfLast { comes.last() - it >= LASTS }).coerceAtLeast(0)

    // Nothing before it is ever shown but what is drawn by then
    val start = step(views[from], views[from], after = 0, said = "").copy(drawings = drawn[from])

    return copy(view = views[from], steps = listOf(start) + steps.subList(from, comes.count { it < comes[from] + LASTS }), still = 1)
}

private fun <S> Game<S>.goesOn(shown: MidGame): Example {
    val (rules, seats) = shownBy(shown, Rules.DEFAULT, EXAMPLE_SEATS)
    val random = Random(shown.seed)
    var last = played(shown, seats, rules, random)
    var clock = Duration.ZERO
    // Each table, and when it comes
    val tables = mutableListOf(last.seen to clock)

    for (came in last.goesOn(random).takeWhile { tables.last().second < LASTS }.flatten()) {
        val (before) = tables.last()
        val now = came.match.seen
        val isNew = now != before && came.wait > Duration.ZERO

        // The rest of what takes longer is left out, or its end would come out of nowhere
        if (isNew && came.wait > LONGEST) {
            tables += before to clock + LONGEST
            break
        }

        // Time with nothing to see counts only as it ticks, as while reels spin on one view
        if (isNew || last.isTicking) clock += came.wait
        if (isNew) tables += now to clock
        last = came.match
    }

    val steps = tables.zipWithNext { (before, from), (now, at) -> step(before, now, (at - from).inWholeMilliseconds.toInt(), said = "") }

    return Example(tables.first().first, seated(seats), steps)
}
