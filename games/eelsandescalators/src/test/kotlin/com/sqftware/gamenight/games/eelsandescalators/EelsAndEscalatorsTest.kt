package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.MatchCheck
import org.junit.Assert.assertEquals

class EelsAndEscalatorsTest : GameContract<EelsState>(EelsAndEscalators) {
    /** It changes only how long there is to respond. */
    override val beyondRandomPlay = setOf("eels.clock=3", "eels.clock=8", "eels.clock=0")

    override fun checks(playthrough: Playthrough<EelsState>) = super.checks(playthrough) + noCardIsLostOrDoubled(playthrough.matches.first().state.all())

    private fun noCardIsLostOrDoubled(dealt: List<Copy>): MatchCheck<EelsState> = { match, told -> assertEquals(told, dealt, match.state.all()) }

    private fun EelsState.all() = (packs.values.flatten() + used + players.flatMap { it.hand } + inForce.map { it.copy } + listOfNotNull(shown)).sortedWith(compareBy({ it.card }, { it.number }))
}
