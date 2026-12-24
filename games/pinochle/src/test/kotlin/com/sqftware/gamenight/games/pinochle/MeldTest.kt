package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Suit
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class MeldTest {
    private fun told(hand: String, trump: Suit = Suit.HEARTS) = melds(cards(hand), trump).associate { it.name to it.points }

    @Test
    fun eachCombinationScoresOnceOrDoubled() {
        assertEquals(mapOf("Run" to 150), told("AH 10H KH QH JH"))
        assertEquals(mapOf("Double run" to 1500), told("AH 10H KH QH JH AH 10H KH QH JH"))
        assertEquals(mapOf("Royal marriage" to 40, "Marriage" to 20), told("KH QH KC QC"))
        assertEquals(mapOf("Double nine of trump" to 20), told("9H 9H 9S"))
        assertEquals(listOf(40, 300), listOf("QS JD QS", "QS JD QS JD").map { melds(cards(it), Suit.HEARTS).points })
        assertEquals(listOf(100, 80, 60, 40), listOf("A", "K", "Q", "J").map { rank -> melds(cards("${rank}C ${rank}D ${rank}H ${rank}S"), Suit.HEARTS).filterNot { "marriage" in it.name.lowercase() }.points })
        assertEquals(mapOf("Double aces" to 1000), told("AC AD AH AS AS AH AD AC"))
        assertEquals("tens around are nothing", emptyMap<String, Int>(), told("10C 10D 10H 10S"))
    }

    @Test
    fun aCardCountsOnceInARunOrMarriageAndAgainInAnotherKind() {
        assertEquals("one extra king is nothing", mapOf("Run" to 150), told("AH 10H KH KH QH JH"))
        assertEquals("a marriage beside a run is", mapOf("Run" to 150, "Royal marriage" to 40), told("AH 10H KH KH QH QH JH"))
        assertEquals("no run but in trump", mapOf("Marriage" to 20), told("AC 10C KC QC JC"))
        // Known as a roundhouse, worth 240
        assertEquals(240, melds(cards("KC QC KD QD KH QH KS QS"), Suit.HEARTS).points)
        assertEquals(mapOf("Marriage" to 20, "Queens" to 60, "Pinochle" to 40), told("KS QS QC QD QH JD"))
    }

    @Test
    fun everyCardOfAMeldIsLaidOnceAndNoOther() {
        repeat(2_000) { seed ->
            val hand = Pinochle.deck.shuffled(Random(seed)).take(15)
            val melds = melds(hand, Suit.HEARTS)
            val laid = melds.spreads()
            val counts = laid.flatMap { it.cards }.groupingBy { it }.eachCount()

            assertEquals(melds.toSet(), laid.flatMap { it.melds }.toSet())
            assertEquals("they score as they lie", melds, melds(laid.flatMap { it.cards }, Suit.HEARTS))
            // As many of a card as the kind that needs the most of it
            val needed = melds.groupBy { it.kind }.values.map { alike -> alike.flatMap { it.cards }.groupingBy { it }.eachCount() }
            assertEquals(needed.flatMap { it.keys }.distinct().associateWith { card -> needed.maxOf { it[card] ?: 0 } }, counts)
        }
    }

    @Test
    fun meldsThatShareCardsLieTogether() {
        fun spreads(hand: String) = melds(cards(hand), Suit.HEARTS).spreads().map { spread -> spread.melds.map { it.name } to spread.cards }

        assertEquals(listOf(listOf("Run") to cards("AH 10H KH QH JH"), listOf("Kings") to cards("KC KD KS")), spreads("AH 10H KH QH JH KC KD KS"))
        assertEquals("a marriage takes a king that the run has not", listOf(listOf("Run") to cards("AH 10H KH QH JH"), listOf("Royal marriage") to cards("KH QH")), spreads("AH 10H KH QH JH KH QH"))
        assertEquals("a card is not left alone", listOf(listOf("Marriage", "Pinochle") to cards("KS QS JD")), spreads("KS QS JD"))
        assertEquals(listOf("Marriage", "Kings", "Queens"), spreads("KC QC KD QD KH QH KS QS").last().first)
    }
}
