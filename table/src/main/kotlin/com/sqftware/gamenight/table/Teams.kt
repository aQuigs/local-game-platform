package com.sqftware.gamenight.table

import kotlin.random.Random
import kotlinx.serialization.Serializable

/**
 * The teams that players split into before a game, by [names], with at most so many on each, which leaves enough for the others. Where
 * they sit [across], the teams alternate around the table, as partners do.
 */
@Serializable
data class Teams(val names: List<String>, val most: Int, val across: Boolean = false) {
    /** The first team that more of [picks] are for than may be on it, if any. A pick is a team's place in [names], or null for whichever. */
    fun overfull(picks: List<Int?>): String? = names.filterIndexed { team, _ -> picks.count { it == team } > most }.firstOrNull()

    /** How many of so many [players] there is no place for on any team, and so have to sit out. */
    fun leftOver(players: Int): Int = (players - names.size * most).coerceAtLeast(0)

    /** The team of each player, as they pick or else at random, wherever the fewest are. */
    fun drawn(picks: List<Int?>, random: Random): List<Int> =
        picks.indices.filter { picks[it] == null }.shuffled(random).fold(picks) { drawn, player ->
            drawn.with(Seat(player), names.indices.shuffled(random).minBy { team -> drawn.count { it == team } })
        }.filterNotNull()

    /** The players in the order they sit in, each by their place in [drawn], which has the team of each. The first stays where they are. */
    fun seated(drawn: List<Int>): List<Int> {
        if (!across) return drawn.indices.toList()

        val lines = names.indices.map { team -> drawn.indices.filter { drawn[it] == (drawn.first() + team) % names.size } }

        return List(most) { row -> lines.mapNotNull { it.getOrNull(row) } }.flatten()
    }
}

/** Everyone on [team], where these are the teams of all the players, as [Teams.drawn] has them. */
fun List<Int>.members(team: Int): Set<Seat> = seats(size).filterTo(mutableSetOf()) { this[it.index] == team }

/** So many teams with nothing to tell them apart, [each] of so many players who sit across from each other. */
fun teamsAcross(count: Int, each: Int): Teams = Teams(List(count) { "Team ${it + 1}" }, each, across = true)
