package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Rank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CardTest {
    @Test
    fun withAcesLowRanksRunFromAceToKing() {
        assertThrows(IllegalStateException::class.java) { Rank.JOKER.aceLow }
        assertEquals((1..13).toList(), cards("AC 2C 3C 4C 5C 6C 7C 8C 9C 10C JC QC KC").map { it.rank.aceLow })
    }

    @Test
    fun cardsOfARankAreCountedAsAPlayerSaysThem() {
        assertEquals(listOf("no 8s", "an 8", "two 8s"), (0..2).map(Rank.EIGHT::counted))
        assertEquals(listOf("a king", "an ace", "four aces"), listOf(Rank.KING.counted(1), Rank.ACE.counted(1), Rank.ACE.counted(4)))
        assertEquals(listOf("5 kings", "6 kings"), (5..6).map(Rank.KING::counted))
        assertEquals(listOf("a joker", "two jokers"), (1..2).map(Rank.JOKER::counted))
    }

    @Test
    fun aPackIsAnyNumberOfDecksEachWithItsTwoJokersOrWithout() {
        assertEquals(standardDeck(), pack())
        assertEquals(List(52) { 2 }, pack(decks = 2).groupingBy { it }.eachCount().values.toList())
        assertEquals(cards("*H *S *H *S"), pack(decks = 2, jokers = true).filter { it.isJoker })
        assertEquals(listOf("red joker", "black joker"), twoJokers.map { it.toString() })
    }
}
