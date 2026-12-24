package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassicWhistContractTest : CardGameContract<ClassicWhistState>(ClassicWhist)

class ClassicWhistTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** Seat d deals, so a leads, and the last of d's cards is turned up. */
    private fun dealt(vararg hands: String, rules: Rules = Rules.DEFAULT): ClassicWhistState {
        val held = hands.map(::cards)
        val turnedUp = held.last().takeLast(1)

        return ClassicWhist.deal(held.map { it - turnedUp.toSet() }, standardDeck() - held.flatten().toSet(), turnedUp, rules)
    }

    private fun ClassicWhistState.playing(text: String) = ClassicWhist.playing(this, text)

    /** Eight tricks, of which the first seat takes seven with its clubs, and the dealer the last with a trump. */
    private fun played(scores: List<Int> = listOf(0, 0), rules: Rules = Rules.DEFAULT): ClassicWhistState {
        val hands = arrayOf("AC KC QC JC 10C 9C 8C 7C", "2S 3S 4S 5S 6S 7S 8S 9S", "10S JS QS KS AS 9D 10D JD", "2D 3D 4D 5D 6D 7D 8D 2H")
        val tricks = hands.map { it.split(' ') }

        return dealt(*hands, rules = rules).copy(scores = partners.zip(scores).toMap()).playing((0..7).joinToString(" ") { trick -> tricks.joinToString(" ") { it[trick] } })
    }

    @Test
    fun everySeatIsDealtThirteenWithTheDealersLastTurnedUpForTrump() {
        val start = ClassicWhist.start(players = 4, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(12, 13, 13, 13), seats(4).map { start.tricks.table[Tricks.hand(it)].size })
        assertEquals(start.tricks.table[Tricks.turnedUp].single().suit, start.trump)
        assertEquals(b, start.tricks.turn)
    }

    @Test
    fun theDealerTakesUpTheCardAsTheirFirstTurnComes() {
        val begun = dealt("3H AC", "4H 2C", "5H 3C", "4C 2H")
        assertEquals(cards("2H"), begun.playing("3H 4H").tricks.table[Tricks.turnedUp])
        assertEquals("a card that may not follow cannot be set aside", emptyList<Any>(), ClassicWhist.premoves(begun.playing("3H"), d))

        val dealers = begun.playing("3H 4H 5H")
        assertEquals(emptyList<Any>(), dealers.tricks.table[Tricks.turnedUp])
        assertEquals("a heart has to be followed", cards("2H").toSet(), ClassicWhist.playable(dealers, d))
        assertEquals(listOf(Fact("Trump", "Hearts")), ClassicWhist.facts(dealers, a).filter { it.label == "Trump" })
    }

    @Test
    fun aSideScoresAPointForEachTrickPastSixAndTheNextSeatDeals() {
        assertEquals(listOf(0, 0, 1, 7), listOf(0, 6, 7, 13).map(ClassicWhist::pointsFor))

        val over = played()
        assertEquals(listOf(1, 0), over.scores.values.toList())
        assertEquals(Notice("and partner score 1", a), ClassicWhist.notice(over, b))
        assertEquals(listOf("7", "1"), ClassicWhist.facts(over, a).filter { it.label == "Tricks" }.map(Fact::value))

        val next = ClassicWhist.making(over, c, nextHand)
        assertEquals(listOf(a, b), listOf(next.dealer, next.tricks.turn))
        assertEquals(over.scores, next.scores)
    }

    @Test
    fun theFirstSideToTheTargetWins() {
        assertNull(ClassicWhist.outcome(played(scores = listOf(3, 4))))
        assertEquals(outcomeOf(listOf(setOf(a, c), setOf(b, d)), tied = emptySet()), ClassicWhist.outcome(played(scores = listOf(4, 4))))
        assertNull(ClassicWhist.outcome(played(scores = listOf(4, 4), rules = Rules.DEFAULT.with(ClassicWhist.targetOption, 7))))
    }
}
