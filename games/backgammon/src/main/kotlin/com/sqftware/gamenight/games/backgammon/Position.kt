package com.sqftware.gamenight.games.backgammon

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.other
import kotlinx.serialization.Serializable

/** Where a checker is, by how many points it has left to go. */
internal const val OFF = 0
internal const val BAR = 25
internal const val HOME = 6

/** The same point as the other seat counts it. */
internal fun across(point: Int) = BAR - point

/** One checker moved by one [die]. */
internal data class Step(val from: Int, val to: Int, val die: Int)

/** How many checkers each seat has on each point, as that seat counts them from [OFF] to the [BAR]. */
@Serializable
data class Position(private val checkers: List<List<Int>>) {
    operator fun get(seat: Seat, point: Int): Int = checkers[seat.index][point]

    /** The farthest [seat] has a checker from home. */
    fun farthest(seat: Seat): Int = checkers[seat.index].indexOfLast { it > 0 }

    internal fun after(seat: Seat, step: Step): Position {
        val after = checkers.map { it.toMutableList() }
        val (mine, theirs) = after[seat.index] to after[seat.other.index]

        mine[step.from]--
        mine[step.to]++
        if (hits(seat, step)) {
            theirs[across(step.to)]--
            theirs[BAR]++
        }

        return Position(after)
    }

    internal fun hits(seat: Seat, step: Step): Boolean = step.to != OFF && this[seat.other, across(step.to)] == 1

    /** What [seat] may do first with any of [dice]: all of them have to be used if they can be, or else as many as can, or else the highest that can. */
    internal fun steps(seat: Seat, dice: List<Int>): List<Step> {
        val most = most(seat, dice)
        val longest = dice.distinct().sorted().flatMap { open(seat, it) }.filter { 1 + after(seat, it).most(seat, dice - it.die) == most }
        val allowed = if (most == 1) longest.filter { it.die == longest.last().die } else longest

        // A checker that either die would bear off takes the lower
        return allowed.distinctBy { it.from to it.to }
    }

    private fun most(seat: Seat, dice: List<Int>): Int {
        var most = 0

        for (die in dice.distinct()) {
            for (step in open(seat, die)) {
                most = maxOf(most, 1 + after(seat, step).most(seat, dice - die))
                if (most == dice.size) return most
            }
        }

        return most
    }

    private fun open(seat: Seat, die: Int): List<Step> {
        val from = if (this[seat, BAR] > 0) listOf(BAR) else (1 until BAR).filter { this[seat, it] > 0 }

        return from.map { Step(it, maxOf(it - die, OFF), die) }.filter { isOpen(seat, it) }
    }

    private fun isOpen(seat: Seat, step: Step): Boolean = when (step.to) {
        OFF -> farthest(seat).let { it <= HOME && (step.from == step.die || step.from == it) }
        else -> this[seat.other, across(step.to)] < 2
    }

    companion object {
        val START = Position(List(2) { List(BAR + 1) { mapOf(24 to 2, 13 to 5, 8 to 3, 6 to 5)[it] ?: 0 } })
    }
}
