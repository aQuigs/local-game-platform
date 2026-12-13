package com.sqftware.gamenight.table

/** The lowest [score] wins. Of seats that score alike the lowest [tied] is ahead, and those alike in both share a place. */
fun placedByLowest(players: Int, tied: (Seat) -> Int = { 0 }, score: (Seat) -> Int) =
    Outcome(seats(players).groupBy { score(it) to tied(it) }.toSortedMap(compareBy({ it.first }, { it.second })).values.map { it.toSet() })

/** The highest [score] wins. Of seats that score alike the highest [tied] is ahead, and those alike in both share a place. */
fun placedByHighest(players: Int, tied: (Seat) -> Int = { 0 }, score: (Seat) -> Int) = placedByLowest(players, { -tied(it) }) { -score(it) }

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

    return when {
        winners.size > side -> Notice("It's a tie for first place")
        side > 1 -> Notice("and partner win the game", winners.first())
        else -> Notice("wins the game", winners.single())
    }
}
