package com.sqftware.gamenight.table

/** What sets seats apart that score alike: whoever has the most [of] it is ahead, and the result says so by its [name], such as "fewer moves". */
class Tiebreaker(val name: String, val of: (Seat) -> Int) {
    init {
        require(name.length <= Results.LONGEST_LABEL) { "too long to show: $name" }
    }
}

/** The lowest [score] wins. Seats that score alike share a place, unless one of the [tiebreakers] sets them apart, the first that does. */
fun placedByLowest(players: Int, vararg tiebreakers: Tiebreaker, score: (Seat) -> Int): Outcome = seats(players).placed(tiebreakers) { -score(it) }

/** As [placedByLowest], where the highest [score] wins. */
fun placedByHighest(players: Int, vararg tiebreakers: Tiebreaker, score: (Seat) -> Int): Outcome = seats(players).placed(tiebreakers, score)

internal fun Collection<Seat>.placed(tiebreakers: Array<out Tiebreaker>, score: (Seat) -> Int): Outcome {
    val order = tiebreakers.fold(compareByDescending(score)) { order, next -> order.thenByDescending(next.of) }
    val places = groupByTo(sortedMapOf(order)) { it }

    val tiebreaks = buildMap {
        places.keys.zipWithNext().forEachIndexed { place, (ahead, behind) ->
            if (score(ahead) == score(behind)) put(place, tiebreakers.first { it.of(ahead) != it.of(behind) }.name)
        }
    }

    return Outcome(places.values.map { it.toSet() }, tiebreaks)
}

/** How places are told, from the first on. */
val ORDINALS: List<String> = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh")

/** How a game ends that only has [winners], or all of its [players] in a draw, once there are any. */
fun wonBy(winners: Set<Seat>, players: Int = 2): Outcome? = if (winners.isEmpty()) null else Outcome(listOf(winners, seats(players).toSet() - winners).filter { it.isNotEmpty() })

/** Which of two seats has the highest [count], or both of them in a tie, and the last word on that. */
fun wonByCount(count: (Seat) -> Int): Pair<Set<Seat>, Notice> {
    val winners = placedByHighest(2, score = count).places.first()
    val score = seats(2).map(count).sortedDescending().joinToString(" to ")

    return winners to if (winners.size == 2) Notice("It's a tie, $score") else Notice("wins, $score", winners.single())
}

/** How many [times] each position of a game has come up. */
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

/** The last word of a game, in which the seats of a [side] win together. */
fun Outcome.lastWord(side: Int = 1): Notice {
    val winners = places.first()
    val how = if (0 in tiebreaks) "on a tiebreaker" else "the game"

    return when {
        winners.size > side -> Notice("It's a tie for first place")
        side > 1 -> Notice("and partner win $how", winners.first())
        else -> Notice("wins $how", winners.single())
    }
}
