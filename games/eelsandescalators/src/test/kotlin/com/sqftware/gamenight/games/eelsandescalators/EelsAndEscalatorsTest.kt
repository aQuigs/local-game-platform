package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import org.junit.Assert.assertEquals

class EelsAndEscalatorsTest : GameContract<EelsState>(EelsAndEscalators) {
    /** It changes only how long there is to respond. */
    override val beyondRandomPlay = setOf("eels.clock=3", "eels.clock=8", "eels.clock=0")

    /** An Eel or an Escalator has room to turn about its middle. */
    override fun mayReachPast(pile: PileView, whole: PilePlace.Cell): Boolean =
        (pile.pieces.singleOrNull() as? Token)?.sheet == TokenSheet.EELSANDESCALATORS && (pile.place as PilePlace.Cell).middle.let { (x, y) -> x in 0.0..whole.columns.toDouble() && y in 0.0..whole.rows.toDouble() }

    override fun checks(playthrough: Playthrough<EelsState>) = super.checks(playthrough) + noCardIsLostOrDoubled(playthrough.matches.first().state.all())

    private fun noCardIsLostOrDoubled(dealt: List<Copy>): MatchCheck<EelsState> = { match, told -> assertEquals(told, dealt, match.state.all()) }

    private fun EelsState.all() = (packs.values.flatten() + used + players.flatMap { it.hand } + inForce.map { it.copy } + listOfNotNull(shown)).sortedWith(compareBy({ it.card }, { it.number }))
}
