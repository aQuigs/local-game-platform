package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LimitsTest {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val spot = PileId("spot")
    private val limits = Limits("game")

    private fun rules(chips: Int, smallest: Int) = Rules.DEFAULT.with(buyInOption, chips).with(limits.smallestBetOption, smallest)

    private fun stakes(chips: Int, smallest: Int) = limits.stakes<PileId>(players = 2, rules(chips, smallest))

    @Test
    fun theChipsToBetWithGoFromTheSmallestBetToHalfOfAStackAndAreFiveAtTheMost() {
        val worths = mapOf(
            (200 to 1) to listOf(1, 5, 25, 100),
            (1_000 to 5) to listOf(5, 25, 100, 500),
            (10_000 to 1) to listOf(1, 100, 500, 1_000, 5_000),
            (1_000_000 to 1) to listOf(1, 1_000, 5_000, 25_000, 100_000),
            (1_000_000 to 5_000) to listOf(5_000, 25_000, 100_000),
        )

        for ((chosen, expected) in worths) assertEquals("$chosen", expected, stakes(chosen.first, chosen.second).worths)
    }

    @Test
    fun aSmallestBetTooBigForTheBuyInGivesWayAndTellsWhatItNeeds() {
        val smallest = limits.smallestBetOption

        assertEquals(listOf(1, 5_000), listOf(200, 50_000).map { rules(it, smallest = 5_000).fitted(limits.options, players = null)[smallest] })
        assertEquals(listOf(null, 1_000, 50_000), listOf(5, 100, 5_000).map { smallest.part?.needs(it, rules(chips = 200, smallest = 1)) })
        assertNull(smallest.part?.needs(5_000, rules(chips = 50_000, smallest = 1)))
    }

    @Test
    fun aSeatBuysInForNoMoreThanItHas() {
        val stakes = stakes(chips = 10_000, smallest = 100).within(listOf(100_000, 3_437))

        assertEquals(mapOf(ann to 10_000, bob to 3_437), stakes.chips)
        assertEquals(listOf(10_000, 3_437), stakes.put(bob, spot, 100).takings.each)
    }

    @Test
    fun aSeatWithLessThanTheSmallestBetIsOut() {
        val stakes = stakes(chips = 1_000, smallest = 25).run { copy(chips = mapOf(ann to 24, bob to 26)) }

        assertEquals(setOf(bob), stakes.playing)
        assertNull(stakes.betting(ann, listOf(spot)))
        assertEquals(listOf(PiecePlace(rack, 0)), stakes.betting(bob, listOf(spot))?.pieces)

        val bet = stakes.put(bob, spot, stakes.staked(Move.Play(rack, listOf(0), spot)))
        assertEquals("with a bet up", setOf(bob), bet.playing)
        assertNull(bet.betting(bob, listOf(spot)))
    }

    @Test
    fun whatABetWonIsToldWhereItLiesUntilThereAreNoMoreBets() {
        val other = PileId("other")
        val up = stakes(chips = 200, smallest = 1).put(ann, spot, 5).put(ann, other, 10).put(bob, spot, 1)
        val settled = up.settle { _, place, bet -> if (place == spot) Settled(mapOf(spot to bet), paid = bet * 35) else Settled(emptyMap()) }

        fun Stakes<PileId>.paid(seat: Seat) = listOf(spot, other).map { spot(seat, it, "", PilePlace.AtSeat, listOf(it)).paid }

        assertEquals(listOf(175, 0), settled.paid(ann))
        assertEquals(listOf(35, 0), settled.paid(bob))
        assertEquals(mapOf(ann to 165, bob to 35), settled.last?.gained)
        assertEquals(listOf(0, 0), settled.closed().paid(ann))
    }

    @Test
    fun aBetInWordsIsTheSmallestOrAShareOfAStackOrAllThatIsLeft() {
        val rules = rules(chips = 10_000, smallest = 100)

        assertEquals(listOf(100, 500, 1_000, 2_000), limits.bets(rules, chips = 10_000))
        assertEquals(listOf(100), limits.bets(rules, chips = 499))
        assertEquals(listOf(99), limits.bets(rules, chips = 99))
    }

    @Test
    fun anAmountIsAsShortAsItIsWrittenOnAChip() {
        val written = mapOf(1 to "1", 500 to "500", 1_000 to "1K", 1_250 to "1250", 10_000 to "10K", 12_540 to "12.5K", 100_000 to "100K", 100_900 to "100K", 999_999 to "999K", 1_000_000 to "1M", 1_035_000 to "1.03M", 20_500_000 to "20.5M")

        assertEquals(written.values.toList(), written.keys.map { it.short })
        assertEquals(listOf("1,000,000", "-260"), listOf(1_000_000, -260).map { it.grouped })
    }
}
