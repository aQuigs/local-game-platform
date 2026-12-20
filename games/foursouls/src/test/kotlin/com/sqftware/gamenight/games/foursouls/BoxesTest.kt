package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Gold Box and Four Souls+ add, where no situation of the other version says it. */
class BoxesTest {
    @Test
    fun eachIsInTheDecksOnlyByItsRule() {
        val (gold, plus) = FourSouls.added.values.toList()

        assertEquals(setOf(Box.BASE), dealt(Rules.DEFAULT))
        assertEquals(setOf(Box.BASE, Box.GOLD_BOX), dealt(Rules.DEFAULT.with(gold, true)))
        assertEquals(setOf(Box.BASE, Box.PLUS), dealt(Rules.DEFAULT.with(plus, true)))
    }

    private fun dealt(rules: Rules): Set<Box> = FourSouls.start(3, rules, seed = 1).run { piles.values.flatMap { it.deck } }.map { it.card.boxes[it.number - 1] }.toSet()

    @Test
    fun getOutOfJailCardSilencesTheOthersUntilTheTurnIsOver() = played(hands = listOf("get_out_of_jail_card two_cents bomb", "butter_bean"), items = listOf("", "mr_boom")).run {
        Me.plays("get_out_of_jail_card")
        goesOn()
        Me.plays("two_cents")
        goesOn()
        assertEquals("nobody could answer it", 5, Me.cents)

        endsTurn()
        You.uses("mr_boom", "dip")
        assertEquals(1, waiting.size)
    }

    @Test
    fun curseOfTinyHandsKeepsTwoCards() = played(hands = listOf("a_penny bomb two_cents a_dime"), items = listOf("curse_of_tiny_hands")).run {
        endsTurn()
        listOf("bomb", "a_dime").forEach(::answers)

        assertEquals(listOf("a_penny", "two_cents"), Me.hand())
        assertEquals(You, table.active)
    }

    /** Else the Penny would add to it twice. */
    @Test
    fun aGainThatADieDecidesIsAddedToOnce() = played(hands = listOf("three_cents"), items = listOf("counterfeit_penny poker_chip"), cents = 0).run {
        Me.plays("three_cents")
        goesOn()
        nextRolls(5)
        answers("Roll")
        goesOn()

        assertEquals("twice 3¢, and 1¢ more", 7, Me.cents)
    }

    /** They would leave an item nowhere. */
    @Test
    fun aLootCardIsNeverUsedAsWhatHasToBeAnItem() = played(hands = listOf("questionmark_card"), items = listOf("", "decoy modeling_clay diplopia meat")).run {
        assertFalse(Action.Plays(table[Me].hand.single()) in table.actions(Me))
    }

    @Test
    fun aLootCardUsedAsAnItemThatDestroysItselfIsDiscardedOnce() = played(hands = listOf("questionmark_card"), items = listOf("", "chaos_card")).run {
        Me.plays("questionmark_card", "Chaos Card: Kill a player or monster", "dip")
        goesOn()

        assertEquals(listOf("questionmark_card"), discarded(Stock.LOOT))
        assertTrue(isThere("chaos_card"))
        assertFalse(isThere("dip"))
    }

    @Test
    fun whatAMonsterDoesIsNoPlayersDoing() = played(items = listOf("head_of_the_keeper", "head_of_the_keeper"), monsters = "dople fatty", cents = 0).run {
        attacks("dople")
        strikes(6)

        assertEquals("for the hit alone", 1, Me.cents)
        assertEquals("hurt by the Dople", table.mostHealth(You.target) - 1, You.health)
        assertEquals(0, You.cents)
    }

    /** All of a table is somewhere, whatever is asked. */
    @Test
    fun blackCandleAsksBeforeAnyCardMoves() = played(items = listOf("black_candle"), deck = "curse_of_pain dip").run {
        val before = table.piles.getValue(Stock.MONSTERS).deck.size
        Me.uses("black_candle")
        goesOn()
        answers("Done")
        assertEquals(before, table.piles.getValue(Stock.MONSTERS).deck.size)

        answers(You)
        goesOn()
        assertEquals(listOf("curse_of_pain"), table.things(You).filter { it.card.isCurse }.map { it.card.id })
        assertEquals(before - 1, table.piles.getValue(Stock.MONSTERS).deck.size)
    }

    @Test
    fun momsHeartNamesTheWinner() = played(players = 3, items = listOf("chaos_card"), monsters = "moms_heart dip").run {
        table = listOf(You, Third).fold(table) { table, seat -> table.placed(Copy(card("monstro"), seat.index), Spot.SoulOf(seat)).second }.let { it.placed(Copy(card("satan"), 0), Spot.SoulOf(You)).second }
        Me.uses("chaos_card", "Kill a player or monster", "moms_heart")
        goesOn()
        assertEquals("the only ones to pick from", listOf(You.target), checkNotNull(table.asked).question.options)
        answers(You)
        goesOn()

        assertEquals(setOf(You), table.winners)
        assertEquals(listOf(setOf(You), setOf(Me), setOf(Third)), checkNotNull(FourSouls.outcome(table)).places.map { it.toSet() })
    }
}
