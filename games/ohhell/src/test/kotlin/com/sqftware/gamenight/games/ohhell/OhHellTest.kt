package com.sqftware.gamenight.games.ohhell

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.sayable
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OhHellContractTest : CardGameContract<OhHellState>(OhHell)

class OhHellTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** Two tricks with hearts trump: the first seat's, then the third's. */
    private val twoTricks = arrayOf("AC 3D", "2C KD", "3C 2H")

    /** A hand of as many cards as are given, the last of the game that has so many. Seat c deals, so a bids first. */
    private fun dealt(vararg hands: String, rules: Rules = Rules.DEFAULT): OhHellState {
        val held = hands.map(::cards)
        val turnedUp = cards("9H")

        return OhHell.deal(held, standardDeck() - (held.flatten() + turnedUp).toSet(), turnedUp, hand = OhHell.hands(rules).lastIndexOf(held.first().size), rules)
    }

    private fun OhHellState.bidding(vararg bids: Int) = bids.foldIndexed(this) { index, state, bid -> OhHell.making(state, Seat(index), OhHell.bidding(bid)) }

    private fun OhHellState.playing(text: String) = OhHell.playing(this, text)

    private fun OhHellState.playingBoth() = playing("AC 2C 3C 3D KD 2H")

    private fun OhHellState.told(label: String) = OhHell.facts(this, a).filter { it.label == label }.map(Fact::value)

    private val over = dealt(*twoTricks).bidding(1, 1, 2).playingBoth()

    @Test
    fun handsShrinkToOneCardAndGrowBack() {
        assertEquals(listOf(7, 6, 5, 4, 3, 2, 1, 2, 3, 4, 5, 6, 7), OhHell.hands(Rules.DEFAULT))
        assertEquals(listOf(10, 1, 10), OhHell.hands(Rules.DEFAULT.with(OhHell.cardsOption, 10)).let { listOf(it.first(), it.min(), it.last()) })
        assertEquals(listOf(5, 4, 3, 2, 1), OhHell.hands(Rules.DEFAULT.with(OhHell.backUp, false).with(OhHell.cardsOption, 5)))
    }

    @Test
    fun everySeatIsDealtItsHandWithTrumpTurnedUpAndTheSeatAfterTheDealerBidsFirst() {
        for (players in OhHell.players) {
            val cards = if (players <= 7) 7 else if (players <= 10) 5 else 3
            val start = OhHell.start(players, Rules.DEFAULT.playedBy(OhHell, players), seed = 1)
            val turnedUp = start.tricks.table[Tricks.turnedUp].single()

            assertEquals(List(players) { cards }, seats(players).map { start.tricks.table[Tricks.hand(it)].size })
            assertEquals(listOf(turnedUp.suit.word), start.told("Trump"))
            assertEquals((0..cards).map { "Bid $it" }, OhHell.sayable(start, b))
            assertEquals(emptyList<Move>(), OhHell.legalMoves(start, a))
        }
    }

    @Test
    fun theDealerCannotMakeTheBidsAddUp() {
        val dealersTurn = dealt(*twoTricks).bidding(1, 0)

        assertEquals(listOf("Bid 0", "Bid 2"), OhHell.sayable(dealersTurn, c))
        assertEquals(Notice("How many tricks will you take? It can't be 1"), OhHell.notice(dealersTurn, c))

        val overbid = dealt(*twoTricks).bidding(2, 1)
        assertEquals(listOf("Bid 0", "Bid 1", "Bid 2"), OhHell.sayable(overbid, c))
        assertEquals(Notice("How many tricks will you take?"), OhHell.notice(overbid, c))

        assertEquals(listOf("Bid 0", "Bid 1", "Bid 2"), OhHell.sayable(dealt(*twoTricks, rules = Rules.DEFAULT.with(OhHell.unevenBids, false)).bidding(1, 0), c))
    }

    @Test
    fun theHighestTrumpTakesATrickOrElseTheHighestOfTheSuitLed() {
        val bid = dealt(*twoTricks).bidding(1, 1, 1)
        assertEquals(listOf("3 for 2"), bid.told("Bids"))

        val first = bid.playing("AC 2C 3C")
        assertEquals(Notice("wins the trick", a), OhHell.notice(first, b))
        assertEquals(listOf("1 of 1", "0 of 1", "0 of 1"), first.told("Tricks"))

        assertEquals("a club has to be followed", cards("2C").toSet(), OhHell.playable(bid.playing("AC"), b))
        assertEquals(c, first.playing("3D KD 2H").tricks.winner)
    }

    @Test
    fun aBidMadeScoresTenAndAPointForEachTrickAndOneMissedOnlyThePoints() {
        assertEquals(listOf(11, 0, 1), over.scores.values.toList())
        assertEquals(listOf("11 (+11)", "0 (+0)", "1 (+1)"), over.told("Score"))
        assertEquals(Notice("makes their bid", a), OhHell.notice(over, b))

        val hard = dealt(*twoTricks, rules = Rules.DEFAULT.with(OhHell.missesScoreNothing, true)).bidding(1, 0, 2).playingBoth()
        assertEquals(listOf(11, 10, 0), hard.scores.values.toList())
        assertEquals(Notice("{0} and {1} make their bids"), OhHell.notice(hard, c))
    }

    @Test
    fun theTableIsToldWhenAllOrNoneMakeTheirBids() {
        assertEquals(Notice("Oh hell! Nobody makes their bid"), OhHell.notice(dealt(*twoTricks).bidding(0, 1, 0).playingBoth(), a))
        assertEquals(Notice("Everyone makes their bid"), OhHell.notice(dealt(*twoTricks, rules = Rules.DEFAULT.with(OhHell.unevenBids, false)).bidding(1, 0, 1).playingBoth(), a))
    }

    @Test
    fun theNextSeatDealsTheNextHandWithScoresKept() {
        val next = OhHell.making(over, a, nextHand)

        assertEquals(a, next.dealer)
        assertEquals(over.hand + 1, next.hand)
        assertEquals(List(3) { 3 }, seats(3).map { next.tricks.table[Tricks.hand(it)].size })
        assertEquals(over.scores, next.scores)
        assertEquals(4, OhHell.sayable(next, b).size)
    }

    @Test
    fun theMostPointsAfterTheLastHandWinAndATieIsShared() {
        fun last(a: Int, b: Int) = dealt("AC", "2C", "3C", rules = Rules.DEFAULT.with(OhHell.backUp, false))
            .run { copy(scores = scores.keys.zip(listOf(a, b, 0)).toMap()) }.bidding(1, 0, 1).playing("AC 2C 3C")

        assertEquals(outcomeOf(listOf(setOf(b), setOf(a), setOf(c)), tied = emptySet()), OhHell.outcome(last(a = 5, b = 20)))
        assertEquals(outcomeOf(listOf(setOf(a, b), setOf(c)), tied = setOf(0)), OhHell.outcome(last(a = 5, b = 6)))
        assertNull(OhHell.outcome(over))
    }
}
