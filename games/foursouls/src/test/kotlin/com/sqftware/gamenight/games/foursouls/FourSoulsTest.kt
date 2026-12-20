package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import kotlin.random.Random

class FourSoulsTest : GameContract<Table>(FourSouls) {
    // Each game is hundreds of moves long
    override val seeds = 1L..1L

    /** They change only how long there is to respond. */
    override val beyondRandomPlay = setOf("clock=3", "clock=8", "clock=0")

    /** Mostly someone the game waits for, or it would be all giving coins and letting things go. */
    override fun next(match: Match<Table>, random: Random): Pair<Seat, Move>? {
        val seat = (if (random.nextInt(50) == 0) match.able else match.toAct).random(random)

        return choose(match.snapshot(seat), random)?.let { seat to it }
    }

    override fun choose(snapshot: Snapshot, random: Random): Move {
        val upTo = snapshot.moves.map { it.weight }.runningReduce(Int::plus)
        val at = random.nextInt(upTo.last())

        return snapshot.moves[upTo.indexOfFirst { at < it }]
    }

    private val Move.weight get() = when ((this as? Move.Say)?.word?.substringBefore(' ')) {
        "Give", "Let", "Respond" -> 1
        "Wait!", "Put" -> 20
        "End" -> 100
        "OK", "Go", "Attack", "Buy" -> 1_000
        else -> 300
    }
}
