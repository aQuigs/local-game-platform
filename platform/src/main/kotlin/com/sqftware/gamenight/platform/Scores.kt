package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.serialization.Serializable

// More than come to a night, and few enough to scroll through
private const val MOST_STANDINGS = 2 * MOST_SEATED

private val NIGHT_OVER = 6.hours

/** Whether the night this was a moment of is long over by [now]. */
internal fun Instant.isAnotherNight(now: Instant) = now > this + NIGHT_OVER

/** How a player has done in the games counted: how many they [played], came first in and came last in. */
@Serializable
data class Tally(val played: Int = 0, val won: Int = 0, val lost: Int = 0) {
    /** With one more game counted. A place that is shared counts for each who shares it, and where everyone shares one, nobody won or lost. */
    fun with(outcome: Outcome, seat: Seat): Tally {
        val decided = outcome.places.size > 1
        val won = decided && seat in outcome.places.first()
        val lost = decided && seat in outcome.places.last()

        return Tally(played + 1, this.won + if (won) 1 else 0, this.lost + if (lost) 1 else 0)
    }
}

/** What a night is played for. */
@Serializable
enum class Prize {
    PLACES,
    WINS,
    ;

    /** What [game] gave each of its seats. */
    internal fun given(game: Played): List<Int> {
        val points = if (this == PLACES) listOf(5, 3, 1) else listOf(1)

        return List(game.players.size) { game.outcome.pointsTo(Seat(it), points) }
    }
}

/**
 * What [seat] gets of [points], which go to those in first place, in second and so on, but never to whoever comes in last. Those who tie each get
 * the points of their place, and the places they fill after it go to nobody, where partners fill one. Where everyone ties, all are in last place.
 */
private fun Outcome.pointsTo(seat: Seat, points: List<Int>): Int {
    val filled = places.takeWhile { seat !in it }.withIndex().sumOf { (place, seats) -> if (place in tied) seats.size else 1 }

    return if (seat in places.last()) 0 else points.getOrElse(filled) { 0 }
}

/** What a night is played for, and how much of it wins. Without a [target] it goes on for as long as its players like. */
@Serializable
data class Goal(val prize: Prize = Prize.PLACES, val target: Int? = null) {
    /** Who has won the night by these [standings], if anyone has. Two who reach the target together play on. */
    fun winner(standings: List<Standing>): String? = target?.let { enough -> standings.filter { it.score >= enough } }?.run { singleOrNull { it.score == first().score } }?.player
}

/** How the player called [player] has done at one table tonight. Where that is played for something, they have a [score], of which they [gained] some in the last game. */
@Serializable
data class Standing(val player: String, val tally: Tally, val score: Int = 0, val gained: Int = 0)

/** A game that ended in [outcome] for [players], who are named in seat order. */
@Serializable
data class Played(val players: List<String>, val outcome: Outcome)

/** A night of [games] so far at one table. It may be played for a [goal], which can change at any time, as everything is counted from the games. */
@Serializable
data class Night(val games: List<Played> = emptyList(), val goal: Goal? = null) {
    /** With whoever is ahead first: by their score where there is a goal, then by the most wins and the fewest losses. */
    val standings: List<Standing> by lazy {
        val players = games.flatMap { it.players }.distinct()

        players.map(::standing).sortedWith(compareByDescending<Standing> { it.score }.thenByDescending { it.tally.won }.thenBy { it.tally.lost })
    }

    /** What each game gave its players, in turn. */
    private val gains: List<Map<String, Int>> by lazy { games.map { game -> goal?.run { game.players.zip(prize.given(game)).toMap() }.orEmpty() } }

    private fun standing(player: String): Standing {
        val tally = games.filter { player in it.players }.fold(Tally()) { tally, game -> tally.with(game.outcome, Seat(game.players.indexOf(player))) }

        return Standing(player, tally, score = gains.sumOf { it[player] ?: 0 }, gained = gains.last()[player] ?: 0)
    }

    internal fun with(game: Played) = copy(games = games + game)

    /** Played for [goal] from then on, with the games already played counted too. */
    internal fun playedFor(goal: Goal) = copy(goal = goal)

    /** This night, or one that starts again where none of the [guests] at the table has played in it: friends have made way for others. */
    internal fun among(guests: List<String>): Night {
        val isTheirs = guests.isEmpty() || games.any { game -> guests.any { it in game.players } }

        return if (isTheirs || games.isEmpty()) this else Night(goal = goal)
    }

    /** This night, or the next once someone has won it. */
    internal fun unlessWon(): Night = if (goal?.winner(standings) == null) this else Night(goal = goal)
}

/** Standings sent by another device, made fit for a screen. */
internal fun List<Standing>.shown() = take(MOST_STANDINGS).map { it.copy(player = it.player.shown()) }
