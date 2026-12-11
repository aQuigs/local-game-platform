package com.sqftware.gamenight.table

/** The lowest [score] wins, and seats that score alike share a place. */
fun placedByLowest(players: Int, score: (Seat) -> Int) = Outcome(seats(players).groupBy(score).toSortedMap().values.map { it.toSet() })

/** The highest [score] wins, and seats that score alike share a place. */
fun placedByHighest(players: Int, score: (Seat) -> Int) = placedByLowest(players) { -score(it) }

/** How a game ends that only has [winners], or all of its [players] in a draw, once there are any. */
fun wonBy(winners: Set<Seat>, players: Int = 2): Outcome? = if (winners.isEmpty()) null else Outcome(listOf(winners, seats(players).toSet() - winners).filter { it.isNotEmpty() })

/** Which of two seats has the highest [count], or both of them in a tie, and the last word on that. */
fun wonByCount(count: (Seat) -> Int): Pair<Set<Seat>, Notice> {
    val winners = placedByHighest(2, count).places.first()
    val score = seats(2).map(count).sortedDescending().joinToString(" to ")

    return winners to if (winners.size == 2) Notice("It's a tie, $score") else Notice("wins, $score", winners.single())
}

/** The last word of a game, in which the seats of a [side] win together. */
fun Outcome.lastWord(side: Int = 1): Notice {
    val winners = places.first()

    return when {
        winners.size > side -> Notice("It's a tie for first place")
        side > 1 -> Notice("and partner win the game", winners.first())
        else -> Notice("wins the game", winners.single())
    }
}
