package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.games.dominion.Card.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealmTest {
    @Test
    fun theSupplyIsAsTheRulebookHasItForEachNumberOfPlayers() {
        fun supply(players: Int) = Realm.dealt(players, listOf(GARDENS, MOAT), seed = 1).supply.values.toList()

        // Copper, Silver, Gold, Estate, Duchy, Province, Curse, Moat, Gardens
        assertEquals(listOf(46, 40, 30, 8, 8, 8, 10, 10, 8), supply(2))
        assertEquals(listOf(39, 40, 30, 12, 12, 12, 20, 10, 12), supply(3))
        assertEquals(listOf(32, 40, 30, 12, 12, 12, 30, 10, 12), supply(4))
        assertEquals(listOf(85, 80, 60, 12, 12, 15, 40, 10, 12), supply(5))
        assertEquals(listOf(78, 80, 60, 12, 12, 18, 50, 10, 12), supply(6))
    }

    @Test
    fun aTurnGoesOnToBuyingOnceNoActionIsLeft() {
        val start = realm(listOf(VILLAGE, SMITHY, COPPER), deck = List(9) { COPPER })
        assertFalse(start.turn.isBuying)
        assertTrue(start.plays(VILLAGE).plays(SMITHY).turn.isBuying)
        assertEquals("nothing is bought before that", listOf(Deed.PlaysAction(0), Deed.PlaysAction(1), Deed.GoesToBuy), start.deeds())
    }

    @Test
    fun noTreasureIsPlayedOnceSomethingWasBought() {
        val rich = realm(listOf(GOLD, GOLD, COPPER)).copy(turn = Turn(ME, buys = 2, isBuying = true)).does(Deed.PlaysTreasures(listOf(0, 1)))
        assertEquals(6, rich.turn.coins)
        assertTrue(rich.deeds().any { it is Deed.PlaysTreasures })
        val bought = rich.does(Deed.Buys(SILVER))

        assertEquals(3 to 1, bought.turn.run { coins to buys })
        assertFalse(bought.deeds().any { it is Deed.PlaysTreasures })
        assertTrue(bought.does(Deed.Buys(SILVER)).isTurnDone)
    }

    @Test
    fun aBuyLaysAllTheTreasuresInHandUnlessTheirPlayerLaidSome() {
        val start = realm(listOf(GOLD, SILVER, ESTATE))
        val bought = start.does(Deed.Buys(DUCHY))

        assertEquals(listOf(GOLD, SILVER) to 0, bought.run { current.inPlay to turn.coins })
        assertEquals(listOf(ESTATE), bought.current.hand)
        assertEquals("kept back on purpose", listOf(SILVER, ESTATE), start.does(Deed.PlaysTreasures(listOf(0))).does(Deed.Buys(SILVER)).current.hand)
        assertFalse(start.does(Deed.PlaysTreasures(listOf(1))).deeds().any { it == Deed.Buys(DUCHY) })
    }

    @Test
    fun allThatWasPlayedAndHeldIsDiscardedAndFiveDrawn() {
        val after = realm(listOf(COPPER, ESTATE), deck = listOf(GOLD, GOLD), discard = listOf(SILVER)).does(Deed.PlaysTreasures(listOf(0))).does(Deed.CleansUp).seen()

        assertEquals(listOf(GOLD, GOLD, COPPER, ESTATE, SILVER).sorted(), after[ME].hand.sorted())
        assertEquals(Turn(YOU, isBuying = true), after.turn)
        assertEquals(1, after[ME].turns)
    }

    @Test
    fun theGameEndsWithATurnThatLeavesNoProvincesOrThreePilesEmptyOrFourWithMorePlayers() {
        fun ends(vararg gone: Card, players: Int = 2) = realm(listOf(COPPER), others = List(players - 1) { Player() }).run { copy(supply = supply + gone.map { it to 0 }) }.does(Deed.CleansUp).seen().isOver

        assertTrue(ends(PROVINCE))
        assertFalse(ends(MOAT, CURSE))
        assertTrue(ends(MOAT, CURSE, DUCHY))
        assertFalse(ends(MOAT, CURSE, DUCHY, players = 5))
        assertTrue(ends(MOAT, CURSE, DUCHY, GOLD, players = 5))
    }

    @Test
    fun gardensAreWorthAPointForEveryTenCards() {
        val realm = realm(List(2) { GARDENS } + CURSE, deck = List(16) { COPPER } + PROVINCE)

        assertEquals("of twenty", 2 * 2 - 1 + 6, realm[ME].points)
        assertEquals("of nineteen", 2 * 1 - 1 + 6, realm.with(ME) { copy(deck = deck.drop(1)) }[ME].points)
    }
}
