package com.sqftware.gamenight.table

import kotlin.time.Duration
import kotlinx.serialization.json.Json

// Far more than any deal or move takes to settle
internal const val MOST_ONWARD = 100

/** The most that is said of a move of a [Recording], which fits under the table on the smallest phone. */
const val LONGEST_SAID = 90

/**
 * A game played once and kept, for a newcomer to watch: dealt to [seats] from [seed] by the default rules, with what is [said] of the deal,
 * then each of its [moves] made in turn. How to play opens with a picture of it once so many of them are made, its [still].
 */
class Recording(val seats: Int, override val seed: Long, val still: Int, val said: String, val moves: List<Recorded>) : InPlay

/**
 * A move of a [Recording], as [seat] made it, with what is [said] of it to whoever watches: what happens, and why where a rule decides it, or nothing where what was said last still holds.
 * With it comes what has been drawn by then on each [Sketch], by its number, which may be all there is to it.
 */
data class Recorded(val seat: Seat, val move: Move?, val said: String, val drawings: Map<Int, Drawing> = emptyMap())

/** What has been [drawn] by then on each [Sketch], by its number, without a move. */
fun drew(seat: Int, said: String, drawings: Map<Int, Drawing>) = Recorded(Seat(seat), null, said, drawings)

/** A [Recorded] move, written as devices write it. */
fun moved(seat: Int, move: String, said: String, drawings: Map<Int, Drawing> = emptyMap()) = Recorded(Seat(seat), Json.decodeFromString(Move.serializer(), move), said, drawings)

/** A match of this game dealt to so many [seats] from [seed], once what happens by itself after the deal has. */
fun <S> Game<S>.settledDeal(seats: Int, rules: Rules, seed: Long): Match<S> = Match.start(this, seats, rules, seed).settled(MOST_ONWARD)

/** What comes next with nobody moving, as where time is up at once since everyone is done before it is. */
private fun <S> Match<S>.byItself(): Match<S>? = onward ?: if (timer == Duration.ZERO) timeUp() else null

/**
 * Each match that [recording] comes to, from its settled deal, with the move that led to it, or null for the deal and what happened by itself.
 * Null where one of its moves is not offered at its version, or is only tried, as once a rule or the shuffle has changed.
 */
fun <S> Game<S>.replayed(recording: Recording): List<Pair<Match<S>, Recorded?>>? {
    if (recording.seats !in players) return null

    var match = settledDeal(recording.seats, Rules.DEFAULT, recording.seed)

    return listOf(match to null) + recording.moves.flatMap { recorded ->
        val made = if (recorded.move == null) match else match.play(recorded.seat, recorded.move, match.version)?.takeUnless { it.wasTried } ?: return null
        val onwards = generateSequence(made) { it.byItself() }.take(MOST_ONWARD).toList()
        match = onwards.last()

        onwards.mapIndexed { index, step -> step to recorded.takeIf { index == 0 } }
    }
}
