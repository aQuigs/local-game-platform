package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class MunchkinTest : GameContract<Table>(Munchkin) {
    override fun sizes(rules: Rules) = if (rules == Rules.DEFAULT) Munchkin.players else listOf(4)

    // Each game is a thousand moves long or more
    override val seeds = 1L..1L

    /** They change only how long there is to respond, and who wins with whoever is first at Level 10. */
    override val beyondRandomPlay = setOf("munchkin.clock=3", "munchkin.clock=8", "munchkin.clock=0", "munchkin.sharesWins=true")

    /** Mostly what brings a player nearer to Level 10, or lets the others go on: at random, levels go as fast as they come. */
    override fun choose(snapshot: Snapshot, random: Random): Move? =
        snapshot.moves.filter { move -> move.word.let { word -> GOOD.any(word::startsWith) } }.takeIf { random.nextInt(4) > 0 }?.randomOrNull(random) ?: snapshot.sensibleMove(random)

    private val Move.word get() = (this as? Move.Say)?.word ?: (this as? Move.PointAt)?.word.orEmpty()

    override fun checks(playthrough: Playthrough<Table>) = super.checks(playthrough) + noCardIsLost

    private val noCardIsLost: MatchCheck<Table> = { match: Match<Table>, told -> if (match.state.asked == null) assertEquals(told, 168, match.state.cards.toSet().size) }

    /** Or whoever is up could not touch anything for as long as another sorts through what to trade. */
    @Test
    fun `what a player does at their desk leaves what the others are offered as it was`() {
        val random = Random(1)
        val trade = Move.Say("Trade")
        fun Match<Table>.trader() = state.others(state.active).firstOrNull { trade in snapshot(it).moves }
        val turn = generateSequence(Match.start(Munchkin, 3, Rules.DEFAULT, 1)) { match -> match.onward ?: match.able.random(random).let { match.play(it, checkNotNull(choose(match.snapshot(it), random)), match.version) } }
            .first { match -> match.state.turn.phase == Phase.BEFORE && match.state.asked == null && match.trader() != null }
        val other = checkNotNull(turn.trader())
        val sat = checkNotNull(turn.play(other, trade, turn.version))
        val active = turn.state.active

        assertEquals(turn.snapshot(active).run { listOf(offeredSince, promptedSince, moves) }, sat.snapshot(active).run { listOf(offeredSince, promptedSince, moves) })
    }

    private companion object {
        val GOOD = listOf("Go up a level", "Kill", "OK", "Lay it down", "Loot", "Kick", "End turn", "Accept", "Sell for", "Help for", "Ready")
    }
}
