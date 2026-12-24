package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GermanWhistContractTest : CardGameContract<GermanWhistState>(GermanWhist)

class GermanWhistTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val take = GermanWhist.take(b)

    /** Hearts are trump. With no [turnedUp], the deck is gone, and what is left of the pack only waits for the next deal. */
    private fun dealt(first: String, second: String, turnedUp: String = "", undealt: String = "", rules: Rules = Rules.DEFAULT): GermanWhistState {
        val hands = listOf(cards(first), cards(second))
        val rest = if (turnedUp.isEmpty()) standardDeck() - hands.flatten().toSet() else cards(undealt)

        return GermanWhist.deal(hands, rest, cards(turnedUp), rules).copy(trump = Suit.HEARTS)
    }

    private fun GermanWhistState.playing(text: String) = GermanWhist.playing(this, text)

    private fun GermanWhistState.held(seat: Seat): List<Card> = tricks.table[Tricks.hand(seat)]

    private fun GermanWhistState.told(label: String) = GermanWhist.facts(this, a).filter { it.label == label }.map(Fact::value)

    @Test
    fun bothAreDealtThirteenWithTrumpTurnedUpOnTheDeckAndTheOtherSeatLeads() {
        val start = GermanWhist.start(players = 2, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(13, 13, 25, 1), listOf(Tricks.hand(a), Tricks.hand(b), Tricks.undealt, Tricks.turnedUp).map { start.tricks.table[it].size })
        assertEquals(start.tricks.table[Tricks.turnedUp].single().suit, start.trump)
        assertEquals(b, start.tricks.turn)
    }

    @Test
    fun theWinnerTakesTheCardTurnedUpAndTheLoserTheOneUnderIt() {
        val won = dealt("JS 3C", "KS 4C", turnedUp = "AH", undealt = "5D 6D 9C").playing("JS KS")
        assertEquals(Notice("wins the A♥", b), GermanWhist.notice(won, a))
        assertEquals(listOf(emptyList(), listOf(take)), seats(2).map { GermanWhist.legalMoves(won, it) })

        val next = GermanWhist.making(won, b, take)
        assertEquals(listOf(cards("3C 9C"), cards("4C AH")), seats(2).map { next.held(it) })
        assertEquals(cards("6D"), next.tricks.table[Tricks.turnedUp])
        assertEquals("trump stays as it was", listOf("Hearts"), next.told("Trump"))
        assertEquals(b, next.tricks.turn)
        assertEquals("a trick for the deck doesn't count", emptyList<String>(), next.told("Tricks"))
    }

    @Test
    fun onceTheDeckIsGoneItIsSaidWhatChanges() {
        fun said(vararg options: Pair<RuleOption.Switch, Boolean>): String? {
            val start = GermanWhist.start(players = 2, options.fold(Rules.DEFAULT) { rules, (option, isOn) -> rules.with(option, isOn) }, seed = 1)
            val gone = generateSequence(start) { state -> seats(2).flatMap { GermanWhist.choices(state, it) }.first().run { effect(move) } }.first { it.tricks.table[Tricks.turnedUp].isEmpty() }

            assertEquals(listOf(13, 13), seats(2).map { gone.held(it).size })
            return GermanWhist.notice(gone, a)?.text
        }

        assertEquals("The deck is gone. Now the tricks count", said())
        assertEquals("The deck is gone. Now the tricks count and you have to follow suit", said(GermanWhist.followOption to false))
        assertEquals("The deck is gone. Now you have to follow suit", said(GermanWhist.followOption to false, GermanWhist.allCountOption to true))
        assertNull(said(GermanWhist.allCountOption to true))
    }

    @Test
    fun onlyTheTricksAfterTheDeckCount() {
        val last = GermanWhist.making(dealt("JS 3C", "KS 4C", turnedUp = "AH", undealt = "9C").playing("JS KS"), b, take)

        assertEquals(listOf("0", "0"), last.told("Tricks"))
        assertEquals(listOf(1, 1), last.playing("AH 3C 4C 9C").run { seats(2).map(tricks::taken) })
    }

    @Test
    fun suitMayHaveToBeFollowedOnlyOnceTheDeckIsGone() {
        fun answers(rules: Rules, turnedUp: String) = GermanWhist.playable(dealt("JS 5C", "KS 4C", turnedUp, undealt = "9C", rules = rules).playing("JS"), b)

        assertEquals(cards("KS").toSet(), answers(Rules.DEFAULT, turnedUp = "AH"))
        assertEquals(cards("KS 4C").toSet(), answers(Rules.DEFAULT.with(GermanWhist.followOption, false), turnedUp = "AH"))
        assertEquals(cards("KS").toSet(), answers(Rules.DEFAULT.with(GermanWhist.followOption, false), turnedUp = ""))
    }

    @Test
    fun theMostOfTheTricksThatCountWinsTheHandAndEnoughHandsTheGame() {
        fun over(won: List<Int>, rules: Rules = Rules.DEFAULT) = dealt("AS KS 2C", "3S 4S 5C", rules = rules).run { copy(won = this.won.keys.zip(won).toMap()) }.playing("AS 3S KS 4S 2C 5C")

        val first = over(listOf(0, 1))
        assertEquals(Notice("wins the hand, 2 tricks to 1", a), GermanWhist.notice(first, b))
        assertEquals(listOf(1, 1), first.won.values.toList())
        assertNull(GermanWhist.outcome(first))
        assertEquals(a, GermanWhist.making(first, a, nextHand).dealer)

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b)), tied = emptySet()), GermanWhist.outcome(over(listOf(1, 1))))
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b)), tied = emptySet()), GermanWhist.outcome(over(listOf(0, 0), Rules.DEFAULT.with(GermanWhist.handsOption, 1))))
    }

    @Test
    fun whereAllTricksCountThoseForTheDeckDoTooAndASplitWinsNobodyTheHand() {
        val counted = GermanWhist.making(dealt("JS 3C", "KS 4C", turnedUp = "AH", undealt = "9C", rules = Rules.DEFAULT.with(GermanWhist.allCountOption, true)).playing("JS KS"), b, take)
        assertEquals(listOf("0", "1"), counted.told("Tricks"))

        val split = dealt("AS 2C", "3S 5C", rules = Rules.DEFAULT.with(GermanWhist.allCountOption, true)).playing("AS 3S 2C 5C")
        assertEquals(Notice("Both take 13 tricks, so nobody wins the hand"), GermanWhist.notice(split, a))
        assertEquals(listOf(0, 0), split.won.values.toList())
    }
}
