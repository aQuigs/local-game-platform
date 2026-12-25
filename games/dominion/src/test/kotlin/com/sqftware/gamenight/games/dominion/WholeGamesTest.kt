package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.leaveToCiWhenQuick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WholeGamesTest {
    @Test
    fun everyKingdomIsPlayedToAnEndByAnyNumberAndNoCardIsLost() {
        leaveToCiWhenQuick()
        val met = mutableSetOf<Card>()

        for (kingdom in Kingdom.entries) for (players in 2..6) for (seed in 1L..4L) {
            val deals = Realm.dealt(players, kingdom.cards.toList(), seed)
            val all = deals.everything()
            val game = played(players, kingdom.cards.toList(), seed).onEach { realm ->
                met += realm.current.inPlay
                if (realm.asked == null) assertEquals("$kingdom $players $seed", all, realm.everything())
                assertTrue(realm.turn.run { actions >= 0 && buys >= 0 && coins >= 0 } && realm.supply.values.all { it >= 0 })
            }

            val last = game.last()
            assertTrue("$kingdom with $players of seed $seed never ended", last.isOver && last.isLast)
            val turns = last.players.map { it.turns }
            assertTrue("$turns", turns.max() - turns.min() <= 1)
        }

        assertEquals("never in play", emptySet<Card>(), Card.entries.filter { it.isAction || it.isTreasure }.toSet() - met)
    }

    private fun Realm.everything(): Map<Card, Int> =
        (players.flatMap { it.cards } + trash).groupingBy { it }.eachCount().let { held -> supply.keys.associateWith { (held[it] ?: 0) + supply.getValue(it) } }
}
