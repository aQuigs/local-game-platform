package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.MatchCheck
import org.junit.Assert.assertEquals

class ExplodingKittensTest : GameContract<KittensState>(ExplodingKittens) {
    /** It changes only how long there is to stop what is played. */
    override val beyondRandomPlay = setOf("explodingkittens.clock=5", "explodingkittens.clock=8", "explodingkittens.clock=0")

    override fun checks(playthrough: Playthrough<KittensState>) = super.checks(playthrough) + noCardIsLostOrDoubled(playthrough.matches.first().state.all())

    private fun noCardIsLostOrDoubled(dealt: List<Copy>): MatchCheck<KittensState> = { match, told -> assertEquals(told, dealt, match.state.all()) }

    private fun KittensState.all() = (hands.flatten() + deck + discards + played + lost.values + listOfNotNull(stage.kitten)).sortedWith(compareBy({ it.card }, { it.number }))
}
