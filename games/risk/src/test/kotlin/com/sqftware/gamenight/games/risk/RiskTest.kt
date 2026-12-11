package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskTest : GameContract<RiskState>(Risk) {
    // Games are long, and there are many sizes of table
    override val seeds = 1L..1L

    // Or armies grow without end, and a blitz asks their owner hundreds of times
    override fun alongside(option: RuleOption<*>) = if (option == Risk.defense) Rules.DEFAULT.with(Risk.thirty, true) else Rules.DEFAULT

    /** Attacks wherever it has more armies, all the way, and trades when it can. Two who are careful would never be done. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val moves = snapshot.moves
        val armies = snapshot.view.piles.associate { it.id to it.counts.sum() }
        val bold = listOf(Say.blitz, Say.moveAll, Say.restHere).filter { it in moves }.ifEmpty {
            moves.filter { it is Move.Play && Say.back !in moves && (it.from.seat != null || armies.getValue(it.from) > armies.getValue(it.to)) }
        }

        return bold.takeIf { random.nextInt(10) > 0 }.orEmpty().ifEmpty { moves }.random(random)
    }

    @Test
    fun noCardIsLostAndEveryTerritoryIsHeld() = everyMatch { match, told ->
        val state = match.state

        assertEquals(told, 44, state.deck.size + state.traded.size + state.hands.sumOf { it.size })
        assertTrue(told, state.armies.values.all { it.count > 0 } && state.reserves.all { it.left >= 0 })
        assertTrue(told, state.phase is Phase.Setup || state.contenders.stillIn.all { state.ownedBy(it).isNotEmpty() })
    }
}
