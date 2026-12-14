package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** How few and how many games can be lined up. */
val LINEUP_SIZES = 3..5

/** What a lineup is played for: how many points a game gives those in first place, in second and so on. Whoever comes in last gets none. */
@Serializable
enum class Prize(private val points: List<Int>) {
    PLACES(listOf(5, 3, 1)),
    WINS(listOf(1)),
    ;

    /** Those who tie each get the points of their place, and the places they fill after it go to nobody. Where everyone ties, all are in last place. */
    internal fun given(outcome: Outcome, seat: Seat): Int {
        val ahead = outcome.places.takeWhile { seat !in it }

        return if (seat in outcome.places.last()) 0 else points.getOrElse(ahead.sumOf { it.size }) { 0 }
    }
}

/** What the player called [player] has in [total], of which they [gained] some in the last game. */
@Serializable
data class Points(val player: String, val total: Int, val gained: Int = 0)

/**
 * The [games] that a table plays one after another for a [prize], of which so many are [played]. The [scores] are by name, as a player may
 * come late or leave early, with the most points first.
 */
@Serializable
data class Lineup(val games: List<String>, val played: Int = 0, val scores: List<Points> = emptyList(), val prize: Prize = Prize.PLACES) {
    /** The game being played or up next, or null once they all have been. */
    val next: String? get() = games.getOrNull(played)

    /** Who has the most points, several where they tie, once all the games are over. */
    val winners: List<String> get() = if (next == null) scores.filter { it.total == scores.first().total }.map { it.player } else emptyList()

    /** With [game] in place of the one up next. */
    internal fun playing(game: String) = if (next == null) this else copy(games = games.take(played) + game + games.drop(played + 1))

    /** After the next game ended in [outcome] for [players], who are named in seat order. */
    internal fun after(players: List<String>, outcome: Outcome): Lineup {
        val gained = players.mapIndexed { index, name -> name to prize.given(outcome, Seat(index)) }.toMap()
        val before = scores.associate { it.player to it.total }
        val now = (before.keys + players).map { name -> Points(name, (before[name] ?: 0) + (gained[name] ?: 0), gained[name] ?: 0) }

        return copy(played = played + 1, scores = now.sortedByDescending { it.total })
    }
}

/** A lineup sent by another device, made fit for a screen. */
internal fun Lineup.shown() = copy(
    games = games.take(LINEUP_SIZES.last).map { it.shown() },
    scores = scores.take(MOST_STANDINGS).map { it.copy(player = it.player.shown()) },
)
