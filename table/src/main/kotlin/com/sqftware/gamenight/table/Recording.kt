package com.sqftware.gamenight.table

import kotlin.time.Duration
import kotlinx.serialization.json.Json

// Far more than any deal or move takes to settle
internal const val MOST_ONWARD = 100

// Longer than balls roll in any game, a tick at a time
private const val MOST_ROLLING = 600

/** The most that is said of a move of a [Recording], which fits under the table on the smallest phone. */
const val LONGEST_SAID = 90

/**
 * A game played once and kept, for a newcomer to watch: dealt to [seats] from [seed] by the default rules, with what is [said] of the deal,
 * then each of its [moves] made in turn. How to play opens with a picture of it once so many of them are made, its [still].
 */
class Recording(val seats: Int, override val seed: Long, val still: Int, val said: String, val moves: List<Recorded>) : InPlay

/**
 * A move of a [Recording], as [seat] made it, with what is [said] of it to whoever watches: what happens, and why where a rule decides it, or nothing where what was said last still holds.
 * With it comes what has been drawn by then on each [Sketch], by its number, which may be all there is to it. Or nobody moves, while the game's time runs out so many [times].
 */
data class Recorded(val seat: Seat, val move: Move?, val said: String, val drawings: Map<Int, Drawing> = emptyMap(), val times: Int = 0)

/** What has been [drawn] by then on each [Sketch], by its number, without a move. */
fun drew(seat: Int, said: String, drawings: Map<Int, Drawing>) = Recorded(Seat(seat), null, said, drawings)

/** A [Recorded] move, written as devices write it. */
fun moved(seat: Int, move: String, said: String, drawings: Map<Int, Drawing> = emptyMap()) = Recorded(Seat(seat), Json.decodeFromString(Move.serializer(), move), said, drawings)

/** Nobody moving while the game's time runs out so many [times], as a race goes by, or a deadline that nobody beats. */
fun waited(times: Int, said: String = "") = Recorded(Seat(0), null, said, times = times)

/** A match of this game dealt to so many [seats] from [seed], once what happens by itself after the deal has. */
fun <S> Game<S>.settledDeal(seats: Int, rules: Rules, seed: Long): Match<S> = Match.start(this, seats, rules, seed).settled(MOST_ONWARD)

/** What comes next with nobody moving, as where time is up at once since everyone is done before it is. */
private fun <S> Match<S>.byItself(): Came<S>? = settling() ?: if (timer == Duration.ZERO) Came(timeUp(), pause) else null

/** This and all that follows it by itself. */
private fun <S> Came<S>.goingOn(): List<Came<S>> = generateSequence(this) { it.match.byItself() }.take(MOST_ROLLING).toList()

/**
 * All that this comes to by what is [recorded], up to where it waits for the next, or null where that can't happen or its move is only tried. It is
 * seen for as long as [moveShows] before a move that something is said of, and at most so long before a deadline that nobody beats.
 */
fun <S> Match<S>.after(recorded: Recorded, moveShows: Duration = MOVE_TAKES): List<Came<S>>? = when {
    recorded.move != null -> play(recorded.seat, recorded.move, version)?.takeUnless { it.wasTried }?.let { Came(it, if (recorded.said.isEmpty()) seenBefore(recorded.move, moveShows) else moveShows).goingOn() }
    recorded.times == 0 -> Came(this, moveShows).goingOn()
    else -> (1..recorded.times).fold(emptyList()) { come, _ -> come + ((come.lastOrNull()?.match ?: this).ticked() ?: return null).run { Came(match, minOf(wait, moveShows)) }.goingOn() }
}

/**
 * All that [recording] comes to [after] its settled deal, that included, with what was recorded that led to it, or null for the deal and what happened by itself.
 * Null where one of its moves is not offered at its version, or is only tried, as once a rule or the shuffle has changed.
 */
fun <S> Game<S>.replayed(recording: Recording, moveShows: Duration = MOVE_TAKES): List<Pair<Came<S>, Recorded?>>? {
    if (recording.seats !in players) return null

    val dealt = Came(settledDeal(recording.seats, Rules.DEFAULT, recording.seed), Duration.ZERO)

    return recording.moves.fold(listOf<Pair<Came<S>, Recorded?>>(dealt to null)) { come, recorded ->
        come + (come.last().first.match.after(recorded, moveShows) ?: return null).mapIndexed { index, step -> step to recorded.takeIf { index == 0 } }
    }
}
