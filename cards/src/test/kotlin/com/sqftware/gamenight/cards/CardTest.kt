package com.sqftware.gamenight.cards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardTest {
    @Test
    fun withAcesLowRanksRunFromAceToKing() {
        assertEquals((1..13).toList(), cards("AC 2C 3C 4C 5C 6C 7C 8C 9C 10C JC QC KC").map { it.rank.aceLow })
    }

    @Test
    fun cardsOfARankAreCountedAsAPlayerSaysThem() {
        assertEquals(listOf("no 8s", "an 8", "two 8s"), (0..2).map(Rank.EIGHT::counted))
        assertEquals(listOf("a king", "an ace", "four aces"), listOf(Rank.KING.counted(1), Rank.ACE.counted(1), Rank.ACE.counted(4)))
    }
}
