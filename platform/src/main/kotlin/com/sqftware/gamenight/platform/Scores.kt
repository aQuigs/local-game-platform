package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

// More than come to a night, and few enough to scroll through
internal const val MOST_STANDINGS = 20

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

/** How the player called [player] has done at one table tonight. */
@Serializable
data class Standing(val player: String, val tally: Tally)

/** A night of games so far: how everyone has done, and when the [lastGame] they are counted from ended. */
data class Night(val standings: List<Standing> = emptyList(), val lastGame: Instant = Instant.EPOCH) {
    /** This night, or a new one once it is long over, so that nobody is shown who played at a table some other day. */
    internal fun at(now: Instant): Night = if (lastGame.isAnotherNight(now)) Night() else this
}

/** These standings after another game, which ended in [outcome] for [players], who are named in seat order. The most wins come first. */
internal fun List<Standing>.after(players: List<String>, outcome: Outcome): List<Standing> {
    val before = associate { it.player to it.tally }
    val after = before + players.mapIndexed { index, name -> name to (before[name] ?: Tally()).with(outcome, Seat(index)) }

    return after.map { (player, tally) -> Standing(player, tally) }.sortedWith(compareByDescending<Standing> { it.tally.won }.thenBy { it.tally.lost })
}

/** Standings sent by another device, made fit for a screen. */
internal fun List<Standing>.shown() = take(MOST_STANDINGS).map { it.copy(player = it.player.shown()) }
