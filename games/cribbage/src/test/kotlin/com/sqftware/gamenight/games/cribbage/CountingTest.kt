package com.sqftware.gamenight.games.cribbage

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountingTest {
    private val none = emptyMap<String, Int>()

    private fun shown(hand: String, starter: String, isCrib: Boolean = false) = counted(cards(hand), card(starter), isCrib).associate { it.of to it.points }

    private fun played(text: String) = pegged(cards(text)).associate { it.of to it.points }

    @Test
    fun theBestHandThereIsCounts29() = assertEquals(mapOf("fifteens" to 16, "pairs" to 12, "nobs" to 1), shown("5C 5D 5S JH", "5H"))

    @Test
    fun aHandCanBeWorthNothing() = assertEquals(none, shown("2C 4D 6S QH", "8C"))

    @Test
    fun aDoubleRunCountsEachOfItsRunsAndItsPair() = assertEquals(mapOf("fifteens" to 4, "pair" to 2, "runs" to 6), shown("7C 8D 8S 9H", "2C"))

    @Test
    fun aLongRunIsNotAlsoTheShorterOnesInIt() = assertEquals(mapOf("fifteens" to 4, "run" to 5), shown("2C 3D 4S 5H", "6C"))

    @Test
    fun anAceIsOnlyLow() = assertEquals(none, shown("QC KD AS 7H", "9C"))

    @Test
    fun fourOfASuitAreAFlushInAHandButNotInACrib() {
        assertEquals(4, shown("2H 4H 8H QH", "KC")["flush"])
        assertEquals(5, shown("2H 4H 8H QH", "KH")["flush"])
        assertNull(shown("2H 4H 8H QH", "KC", isCrib = true)["flush"])
        assertEquals(5, shown("2H 4H 8H QH", "KH", isCrib = true)["flush"])
    }

    @Test
    fun playingTo15Or31ScoresTwo() {
        assertEquals(mapOf("fifteen" to 2), played("7C 8D"))
        assertEquals(mapOf("31" to 2), played("KC QD 9S 2H"))
        assertEquals(none, played("7C KD"))
    }

    @Test
    fun cardsPlayedAlikeScoreUnlessAnotherComesBetween() {
        assertEquals(mapOf("a pair" to 2), played("4C 4D"))
        assertEquals(mapOf("three of a kind" to 6), played("4C 4D 4S"))
        assertEquals(mapOf("four of a kind" to 12), played("4C 4D 4S 4H"))
        assertEquals(none, played("4C 9D 4S"))
    }

    @Test
    fun aRunIsPlayedInAnyOrderAndBrokenByACardAlike() {
        assertEquals(mapOf("a run" to 3), played("4C 2D 3S"))
        assertEquals(mapOf("a run" to 4), played("4C 2D 3S 5H"))
        assertEquals(none, played("2C 3D 3S 4H"))
    }
}
