package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat

/** Points kept from hand to hand, by the seats they belong to: one seat, or partners. */
typealias Scores = Map<Set<Seat>, Int>

/** Four seats as two sides, with partners across the table from each other. */
val partners: List<Set<Seat>> = listOf(setOf(Seat(0), Seat(2)), setOf(Seat(1), Seat(3)))

val nextHand = CardMove.Say("Next hand")

fun Scores.adding(points: (side: Set<Seat>) -> Int): Scores = mapValues { (side, score) -> score + points(side) }

fun Scores.facts(label: String = "Score"): List<Fact> = map { (side, score) -> Fact(label, "$score", side) }

/** How the game ends on these scores, where a higher one is better unless [lowestWins]. */
fun Scores.outcome(lowestWins: Boolean = false): Outcome {
    val players = keys.sumOf { it.size }
    val bySeat = flatMap { (side, score) -> side.map { it to score } }.toMap()

    return if (lowestWins) placedByLowest(players, bySeat::getValue) else placedByHighest(players, bySeat::getValue)
}
