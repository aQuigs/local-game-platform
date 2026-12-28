package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExplodingKittensTest : GameContract<KittensState>(ExplodingKittens) {
    /** It changes only how long there is to stop what is played. */
    override val beyondRandomPlay = setOf("explodingkittens.clock=5", "explodingkittens.clock=8", "explodingkittens.clock=0")

    @Test
    fun `every game is won, and no card is lost or doubled on the way`() {
        leaveToCiWhenQuick()

        for (game in 0 until GAMES) {
            val random = Random(game)
            val players = 2 + game % 4
            var state = ExplodingKittens.start(players, Rules.DEFAULT, game.toLong())
            val cards = state.all()

            for (step in 1..MOST_STEPS) {
                state = ExplodingKittens.settled(state)
                val at = "game $game, step $step"
                assertEquals(at, cards, state.all())
                if (state.contenders.outcome != null) break

                val moves = seats(players).flatMap { seat -> ExplodingKittens.choices(state, seat).map { seat to it } }
                assertEquals("$at: someone waited for cannot move", emptySet<Seat>(), state.waitsFor - moves.map { it.first }.toSet())
                state = moves.random(random).second.let { it.effect(it.move) }
            }
            assertNotNull("game $game is not over", state.contenders.outcome)
        }
    }

    private fun KittensState.all() = (hands.flatten() + deck + discards + played + lost.values + listOfNotNull((stage as? Stage.Drawn)?.kitten, (stage as? Stage.Hiding)?.kitten)).sortedWith(compareBy({ it.card }, { it.number }))

    private companion object {
        const val GAMES = 400
        const val MOST_STEPS = 2000
    }
}
