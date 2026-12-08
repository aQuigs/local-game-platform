package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats

/** The lowest [score] wins, and seats that score alike share a place. */
fun placedByLowest(players: Int, score: (Seat) -> Int) = Outcome(seats(players).groupBy(score).toSortedMap().values.map { it.toSet() })

/** The highest [score] wins, and seats that score alike share a place. */
fun placedByHighest(players: Int, score: (Seat) -> Int) = placedByLowest(players) { -score(it) }

/** The last word of a game, in which the seats of a [side] win together. */
fun Outcome.lastWord(side: Int = 1): Notice {
    val winners = places.first()

    return when {
        winners.size > side -> Notice("It's a tie for first place")
        side > 1 -> Notice("and partner win the game", winners.first())
        else -> Notice("wins the game", winners.single())
    }
}
