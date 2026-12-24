package com.sqftware.gamenight.table

/** Points kept from hand to hand, by the seats they belong to: one seat, or partners. */
typealias Scores = Map<Set<Seat>, Int>

/** Four seats as two sides, with partners across the table from each other. */
val partners: List<Set<Seat>> = sides(4)

/** So many seats as two sides, every other seat on each, so that partners sit across from each other. */
fun sides(players: Int): List<Set<Seat>> = List(2) { side -> (side until players step 2).mapTo(mutableSetOf(), ::Seat) }

/** So many seats in pairs, each across from their partner. */
fun pairs(players: Int): List<Set<Seat>> = List(players / 2) { setOf(Seat(it), Seat(it + players / 2)) }

/** No points yet for each of the sides that [teams] gives the seats, as [Game.teamed] has them, in the order of their teams. */
fun unscored(teams: List<Int>): Scores = seats(teams.size).groupBy { teams[it.index] }.toSortedMap().values.associate { it.toSet() to 0 }

val nextHand = Move.Say("Next hand")
val nextRound = Move.Say("Next round")
val endTurn = Move.Say("End turn")

/** What a seat says that would sooner lose a hand than play it. */
val giveUpHand = Move.Say("Give up")

/** Says that a seat is done while others may not be, and takes that back. */
val imDone = Move.Say("I'm done")
val notDone = Move.Say("I'm not done")

/** Stops the clock that a game is played against. */
val callTimeOut = Move.Say("Time-out")

/** The seat's own, with its partners if it has any. */
fun Scores.sideOf(seat: Seat): Set<Seat> = keys.first { seat in it }

fun Scores.adding(points: (side: Set<Seat>) -> Int): Scores = mapValues { (side, score) -> score + points(side) }

fun Scores.facts(label: String = "Score"): List<Fact> = map { (side, score) -> Fact(label, "$score", side) }

/** How a game to [target] ends, which goes on for as long as sides tie for the most. */
fun Scores.outcomeAt(target: Int): Outcome? = if (values.max() >= target && !isTied) outcome() else null

/** What everyone is told of a tie at [target] or past it, which takes another [round] to break. */
fun Scores.tieAt(target: Int, round: String): Notice? = if (values.max() >= target && isTied) Notice("It's a tie at ${values.max()}, so play another $round") else null

private val Scores.isTied get() = values.count { it == values.max() } > 1

/** How the game ends on these scores, where a higher one is better unless [lowestWins]. Sides that score alike share a place, unless one of the [tiebreakers] sets them apart. */
fun Scores.outcome(vararg tiebreakers: Tiebreaker, lowestWins: Boolean = false): Outcome {
    val bySeat = flatMap { (side, score) -> side.map { it to score } }.toMap()

    return keys.placed(if (lowestWins) compareBy(bySeat::getValue) else compareByDescending(bySeat::getValue), tiebreakers)
}
