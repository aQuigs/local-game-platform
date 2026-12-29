package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** What sets seats apart that score alike: whoever has the most [of] it is ahead, and the result says so by its [name], such as "fewer moves". */
class Tiebreaker(val name: String, val of: (Seat) -> Int) {
    init {
        require(name.length <= Results.LONGEST_LABEL) { "too long to show: $name" }
    }
}

/** The lowest [score] wins. Seats that score alike share a place, unless one of the [tiebreakers] sets them apart, the first that does. */
fun placedByLowest(players: Int, vararg tiebreakers: Tiebreaker, score: (Seat) -> Int): Outcome = alone(players).placed(compareBy(score), tiebreakers)

/** As [placedByLowest], where the highest [score] wins. */
fun placedByHighest(players: Int, vararg tiebreakers: Tiebreaker, score: (Seat) -> Int): Outcome = alone(players).placed(compareByDescending(score), tiebreakers)

/** How a game ends that only has [winners], or all of its [players] in a draw, once there are any. */
fun wonBy(winners: Collection<Seat>, players: Int = 2): Outcome? = alone(players).wonBy(winners)

/** How the game ends once there are any [winners], with the others placed by their [score], the highest first. */
fun wonBy(winners: Collection<Seat>, players: Int, score: (Seat) -> Int): Outcome? = if (winners.isEmpty()) null else placedByHighest(players) { if (it in winners) Int.MAX_VALUE else score(it) }

/** As the other, of these sides, partners or seats alone. */
fun Collection<Collection<Seat>>.wonBy(winners: Collection<Seat>): Outcome? = if (winners.isEmpty()) null else placed(compareByDescending { it in winners })

/** How a game ends in which all of its [players] draw. */
fun drawn(players: Int): Outcome = alone(players).placed(compareBy { 0 })

/** How a game ends that is won by going out: the seats that went [out] first first, sharing a place where they went together, ahead of the rest of the [players]. */
fun wonByGoingOut(players: Int, out: List<Set<Seat>>): Outcome = placedByLowest(players) { seat -> out.indexOfFirst { seat in it }.takeIf { it >= 0 } ?: out.size }

internal fun alone(seats: Collection<Seat>): List<Set<Seat>> = seats.map(::setOf)

private fun alone(players: Int) = alone(seats(players))

/** These sides by [order], best first. Those that come alike share a place, as [Outcome.tied], unless one of the [tiebreakers] sets them apart, the first that does. */
internal fun Collection<Collection<Seat>>.placed(order: Comparator<Seat>, tiebreakers: Array<out Tiebreaker> = emptyArray()): Outcome {
    val ranked = tiebreakers.fold(order) { by, next -> by.thenByDescending(next.of) }
    val ordered = filter { it.isNotEmpty() }.sortedWith(compareBy(ranked) { it.first() })
    // By the first of those that come alike
    val places = ordered.groupBy { side -> ordered.first { ranked.compare(it.first(), side.first()) == 0 }.first() }

    val tiebreaks = buildMap {
        places.keys.zipWithNext().forEachIndexed { place, (ahead, behind) ->
            if (order.compare(ahead, behind) == 0) put(place, tiebreakers.first { it.of(ahead) != it.of(behind) }.name)
        }
    }

    val sides = places.values.toList()
    val seats = sides.map { side -> side.flatten().sortedBy { it.index }.toSet() }

    return Outcome(seats, tiebreaks, sides.indices.filterTo(mutableSetOf()) { sides[it].size > 1 })
}

/** How places are told, from the first on. */
val ORDINALS: List<String> = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth")

/** Which of two seats has the highest [count], or both of them in a tie, and the last word on that. */
fun wonByCount(count: (Seat) -> Int): Pair<Set<Seat>, Notice> {
    val winners = placedByHighest(2, score = count).places.first()
    val score = seats(2).map(count).sortedDescending().joinToString(" to ")

    return winners to if (winners.size == 2) Notice("It's a tie, $score") else Notice("wins, $score", winners.single())
}

/** How many [times] each position of a game has come up. */
@Serializable
data class Repeats<P>(private val times: Map<P, Int> = emptyMap()) {
    val isDraw: Boolean get() = times.values.any { it >= 3 }

    /** With [position] come up once more. One that [isFresh] follows a move that can't be undone, so none from before can come up again. */
    fun and(position: P, isFresh: Boolean = false): Repeats<P> {
        val before = if (isFresh) emptyMap() else times

        return Repeats(before + (position to (before[position] ?: 0) + 1))
    }

    companion object {
        const val DRAW = "It's a draw, after the same position three times"
    }
}

/** As the other, or where a player alone had nobody to beat, what they end [with]. */
fun Outcome.lastWord(with: String): Notice = if (places.sumOf { it.size } == 1) Notice("You end with $with") else lastWord()

/** The last word of a game. */
fun Outcome.lastWord(): Notice {
    val winners = places.first()
    val how = if (0 in tiebreaks) "on a tiebreaker" else "the game"

    return when {
        0 in tied -> Notice("It's a tie for first place")
        winners.size > 1 -> Notice("and partner win $how", winners.first())
        else -> Notice("wins $how", winners.single())
    }
}
