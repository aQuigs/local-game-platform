package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Takings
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

/** What everyone has when a night for money starts, and what a game costs them to play unless its host says otherwise. */
private const val STAKE = 100_000
private const val USUAL_BUY_IN = 20_000

/** What a night is played for. */
@Serializable
enum class Prize {
    PLACES {
        override fun given(game: Played, has: List<Int>) = game.outcome.points(listOf(5, 3, 1), game.players.size)
    },
    WINS {
        override fun given(game: Played, has: List<Int>) = game.outcome.points(listOf(1), game.players.size)
    },

    /** The winners of a game split what everyone paid to play it, which is no more than they have. A game show is free, and pays what is won on it, and a gambling game what is left of the chips that each bought in for. */
    MONEY {
        override fun given(game: Played, has: List<Int>): List<Int> {
            game.takings?.let { takings -> return has.mapIndexed { index, most -> takings.gained(Seat(index)).coerceAtLeast(-most) } }

            val paid = has.map { minOf(it, game.buyIn ?: USUAL_BUY_IN) }
            // Where nobody is behind them, nobody won
            val winners = game.outcome.places.takeIf { it.size > 1 }?.first() ?: return paid.map { 0 }

            return paid.mapIndexed { index, own -> (if (Seat(index) in winners) paid.sum() / winners.size else 0) - own }
        }
    },
    ;

    /** What [game] gave each of its seats, or cost it if less than nothing, by the dollars that each [has] then. */
    internal abstract fun given(game: Played, has: List<Int>): List<Int>
}

private fun Outcome.points(points: List<Int>, players: Int) = List(players) { pointsTo(Seat(it), points) }

/**
 * What [seat] gets of [points], which go to those in first place, in second and so on, but never to whoever comes in last. Those who tie each get
 * the points of their place, and the places they fill after it go to nobody, where partners fill one. Where everyone ties, all are in last place.
 */
private fun Outcome.pointsTo(seat: Seat, points: List<Int>): Int {
    val filled = places.takeWhile { seat !in it }.withIndex().sumOf { (place, seats) -> if (place in tied) seats.size else 1 }

    return if (seat in places.last()) 0 else points.getOrElse(filled) { 0 }
}

/**
 * What a night is played for, and how much of it wins. Without a [target] it goes on for as long as its players like. For money, a game that has no
 * prizes or chips of its own costs the [buyIn], and everyone has so much at the [start], whenever they come.
 */
@Serializable
data class Goal(val prize: Prize = Prize.PLACES, val target: Int? = null, val buyIn: Int = USUAL_BUY_IN, val start: Int = STAKE) {
    /** How much more than usual everyone was given at the start, or since. */
    val toppedUp: Int get() = start - STAKE

    /** With everyone given [by] more. A [target] goes up as much, for nobody to win by it. */
    internal fun toppedUp(by: Int) = copy(start = start + by, target = if (prize == Prize.MONEY) target?.plus(by) else target)

    /** Who has won the night by these [standings], if anyone has. Two who reach the target together play on. */
    fun winner(standings: List<Standing>): String? = target?.let { enough -> standings.filter { it.score >= enough } }?.run { singleOrNull { it.score == first().score } }?.player
}

/** How the player called [player] has done at one table tonight. Where that is played for something, they have a [score], of which they [gained] some in the last game. */
@Serializable
data class Standing(val player: String, val tally: Tally, val score: Int = 0, val gained: Int = 0)

/**
 * A game that ended in [outcome] for [players], who are named in seat order, and left them with its [takings], if it was for money. It keeps the terms
 * of the night by then, for no later ones to change what it came to: the [buyIn], once the night is for money, and what everyone had at the [start].
 */
@Serializable
data class Played(val players: List<String>, val outcome: Outcome, val takings: Takings? = null, val buyIn: Int? = null, val start: Int = STAKE)

/** A night of [games] so far at one table. It may be played for a [goal], which can change at any time, as everything is counted from the games. */
@Serializable
data class Night(val games: List<Played> = emptyList(), val goal: Goal? = null) {
    /** With whoever is ahead first: by their score where there is a goal, then by the most wins and the fewest losses. */
    val standings: List<Standing> by lazy {
        val players = games.flatMap { it.players }.distinct()

        players.map(::standing).sortedWith(compareByDescending<Standing> { it.score }.thenByDescending { it.tally.won }.thenBy { it.tally.lost })
    }

    /** What each game gave its players, in turn, since what one costs them goes by what they had by then. */
    private val gains: List<Map<String, Int>> by lazy {
        if (goal == null) return@lazy games.map { emptyMap() }

        games.fold(emptyList()) { before, game ->
            val has = game.players.map { game.start + before.of(it) }

            before + game.players.zip(goal.prize.given(game, has)).toMap()
        }
    }

    private fun List<Map<String, Int>>.of(player: String) = sumOf { it[player] ?: 0 }

    private fun standing(player: String): Standing {
        val tally = games.filter { player in it.players }.fold(Tally()) { tally, game -> tally.with(game.outcome, Seat(game.players.indexOf(player))) }

        return Standing(player, tally, score = score(player), gained = gains.last()[player] ?: 0)
    }

    private fun score(player: String) = (if (goal?.prize == Prize.MONEY) goal.start else 0) + gains.of(player)

    /** The dollars that each of [players] has, whether or not they have played yet, or null where the night is not for money. */
    internal fun purses(players: List<String>): List<Int>? = if (goal?.prize == Prize.MONEY) players.map(::score) else null

    internal fun with(game: Played) = Night(games + game.copy(start = goal?.start ?: STAKE), goal).priced()

    /** Played for [goal] from then on, with the games already played counted too. */
    internal fun playedFor(goal: Goal) = copy(goal = goal).priced()

    /** With a buy-in for each game that has none yet, once they are for money. */
    private fun priced() = if (goal?.prize == Prize.MONEY) copy(games = games.map { it.copy(buyIn = it.buyIn ?: goal.buyIn) }) else this

    internal fun toppedUp(by: Int) = copy(goal = goal?.toppedUp(by))

    private fun again() = Night(goal = goal?.run { toppedUp(-toppedUp) })

    /** This night, or one that starts again where none of the [guests] at the table has played in it: friends have made way for others. */
    internal fun among(guests: List<String>): Night {
        val isTheirs = guests.isEmpty() || games.any { game -> guests.any { it in game.players } }

        return if (isTheirs || games.isEmpty()) this else again()
    }

    /** This night, or the next once someone has won it. */
    internal fun unlessWon(): Night = if (goal?.winner(standings) == null) this else again()
}

/** Standings sent by another device, made fit for a screen. */
internal fun List<Standing>.shown() = take(MOST_STANDINGS).map { it.copy(player = it.player.shown()) }
