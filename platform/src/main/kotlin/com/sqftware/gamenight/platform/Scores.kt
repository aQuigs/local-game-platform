package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Takings
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

// More than come to a night, and few enough to scroll through
private const val MOST_STANDINGS = 20

private val NIGHT_OVER = Duration.ofHours(6)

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

/** What everyone has when a night for money starts, and what a game costs them to play that has no prizes of its own. */
private const val STAKE = 100_000
private const val ENTRY = 20_000

/** What a night is played for, of which everyone has so much at the [start]. */
@Serializable
enum class Prize(val start: Int = 0) {
    PLACES {
        override fun given(game: Played, seat: Seat) = game.outcome.pointsTo(seat, listOf(5, 3, 1))
    },
    WINS {
        override fun given(game: Played, seat: Seat) = game.outcome.pointsTo(seat, listOf(1))
    },

    /** The winners of a game split what everyone paid to play it. A game show is free, and pays what is won on it. Where chips are bet, the price buys those that everyone starts with. */
    MONEY(STAKE) {
        override fun given(game: Played, seat: Seat): Int {
            val winners = game.outcome.places.first()
            val (each, startedWith) = game.takings ?: return (if (seat in winners) ENTRY * game.players.size / winners.size else 0) - ENTRY

            return if (startedWith == null) each[seat.index] else (ENTRY.toLong() * each[seat.index] / startedWith).toInt() - ENTRY
        }
    },
    ;

    /** What [game] gave [seat], or cost it if less than nothing. */
    internal abstract fun given(game: Played, seat: Seat): Int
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

/** A game that ended in [outcome] for [players], who are named in seat order, and left them with its [takings], if it was for money. */
@Serializable
data class Played(val players: List<String>, val outcome: Outcome, val takings: Takings? = null)

/** A night of [games] so far at one table. It may be played for a [goal], which can change at any time, as everything is counted from the games. */
@Serializable
data class Night(val games: List<Played> = emptyList(), val goal: Goal? = null) {
    /** With whoever is ahead first: by their score where there is a goal, then by the most wins and the fewest losses. */
    val standings: List<Standing> by lazy {
        val players = games.flatMap { it.players }.distinct()

        players.map(::standing).sortedWith(compareByDescending<Standing> { it.score }.thenByDescending { it.tally.won }.thenBy { it.tally.lost })
    }

    private fun standing(player: String): Standing {
        val played = games.map { game -> game.players.indexOf(player).takeIf { it >= 0 }?.let { game to Seat(it) } }
        val tally = played.filterNotNull().fold(Tally()) { tally, (game, seat) -> tally.with(game.outcome, seat) }
        val gains = played.map { own -> own?.let { (game, seat) -> goal?.prize?.given(game, seat) } ?: 0 }

        return Standing(player, tally, score = (goal?.prize?.start ?: 0) + gains.sum(), gained = gains.last())
    }

    internal fun with(game: Played) = copy(games = games + game)

    /** This night, or one that starts again where no guest of those at the table, whose [players] have the host first, has played in it: friends have made way for others. */
    internal fun among(players: List<String>): Night {
        val guests = players.drop(1)
        val isTheirs = guests.isEmpty() || games.any { game -> guests.any { it in game.players } }

        return if (isTheirs) this else copy(games = emptyList())
    }

    /** This night, or the next once someone has won it. */
    internal fun unlessWon(): Night = if (goal?.winner(standings) == null) this else copy(games = emptyList())
}

/** Standings sent by another device, made fit for a screen. */
internal fun List<Standing>.shown() = take(MOST_STANDINGS).map { it.copy(player = it.player.shown()) }
