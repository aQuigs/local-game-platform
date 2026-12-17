package com.sqftware.gamenight.games.bridge

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeContractTest : CardGameContract<BridgeState>(Bridge) {
    /** Sides that outbid each other at random would never make a contract. */
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))
}

/** Seat a deals. */
class BridgeTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private val ours = partners[0]
    private val theirs = partners[1]

    private fun bid(text: String) = bids.single { it.bid == Bid(text.first().digitToInt(), suit = trump(text)) }

    /** None for "3NT". */
    private fun trump(text: String) = Suit.entries.find { it.name.startsWith(text.drop(1)) }

    private fun call(text: String) = mapOf("P" to pass, "X" to double, "XX" to redouble)[text] ?: bid(text)

    private fun auction(text: String) = text.split(" ").fold(Auction(dealer = a)) { auction, call -> auction.copy(calls = auction.calls + call(call)) }

    /** A hand of one suit each: a has the spades, b the hearts, c the diamonds and d the clubs. */
    private fun dealt(rules: Rules = Rules.DEFAULT) = Bridge.deal(standardDeck().chunked(13).reversed(), rules = rules)

    private fun BridgeState.calling(text: String) = text.split(" ").fold(this) { state, call -> Bridge.making(state, state.auction.turn, call(call)) }

    private fun BridgeState.movers() = everyone.filter { Bridge.legalMoves(this, it).isNotEmpty() }

    /** To the end of the hand, with whatever may be played first. */
    private tailrec fun BridgeState.playedOut(): BridgeState {
        val seat = if (isHandOver) null else movers().first()

        return if (seat == null) this else Bridge.making(this, seat, Bridge.legalMoves(this, seat).first()).playedOut()
    }

    private fun scored(contract: Contract, over: Int, vulnerable: Boolean = false) = if (over < 0) -contract.penalty(-over, vulnerable) else contract.trickScore + contract.bonus(over, vulnerable)

    private fun contract(text: String, times: Int = 1) = Contract(a, text.first().digitToInt(), trump(text), times)

    @Test
    fun aBidMustBeHigherThanTheLastAndNoTrumpIsHighest() {
        assertEquals(bid("1C"), auction("P").legal()[1])
        assertEquals(bid("2C"), auction("1NT").legal().first { it.bid != null })
        assertEquals(listOf(pass, double), auction("7NT").legal())
    }

    @Test
    fun theDealerDeals() {
        val start = Bridge.start(players = 4, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(a), start.movers())
        assertEquals(List(4) { 13 }, everyone.map { Bridge.making(start, a, Bridge.dealing).tricks.table[Tricks.hand(it)].size })
    }

    @Test
    fun theAuctionGoesAroundTheTableFromTheDealer() = assertEquals(listOf(a, b, c, d, a, b, c, d, a), List(9) { Auction(a, bids.take(it)).turn })

    @Test
    fun everySeatSeesEachCallInTheColumnOfWhoeverMadeIt() {
        val state = dealt().calling("1NT P 2NT X P")

        for (seat in everyone) {
            val lines = checkNotNull(Bridge.view(state, seat).sheet).lines

            assertEquals(listOf(listOf("1NT", "Pass"), listOf("Pass"), listOf("2NT"), listOf("Double")), everyone.map { each -> lines.map { it.marks[each.index] }.filter { it.isNotEmpty() } })
        }
        assertEquals(listOf("1NT", "Pass", "", ""), Bridge.view(state, c).sheet?.lines?.first()?.marks)
    }

    @Test
    fun onlyTheOtherSidesBidIsDoubledAndOnlyADoubleOfOnesOwnIsRedoubled() {
        fun doubles(text: String) = auction(text).legal().filter { it == double || it == redouble }

        assertEquals(emptyList<Move>(), doubles("P"))
        assertEquals(listOf(double), doubles("1H"))
        assertEquals(emptyList<Move>(), doubles("1H P"))
        assertEquals(listOf(redouble), doubles("1H X"))
        assertEquals(emptyList<Move>(), doubles("1H X P"))
        assertEquals(listOf(redouble), doubles("1H X P P"))
        assertEquals("a higher bid is not doubled yet", listOf(double), doubles("1H X 2H"))
    }

    @Test
    fun threePassesEndTheAuctionAndTheFirstOfTheSideToNameTheSuitPlaysIt() {
        assertTrue(!auction("P P P").isOver)
        assertTrue(auction("P P P P").isOver)
        assertNull(auction("P P P P").contract)

        assertEquals(Contract(a, 4, Suit.HEARTS, times = 1), auction("1H 1S 2H P 4H P P P").contract)
        assertEquals("a named spades first, but for the other side", Contract(b, 2, Suit.SPADES, times = 2), auction("1S 2S X P P P").contract)
        assertEquals(Contract(b, 3, trump = null, times = 4), auction("P 1NT P 3NT X XX P P P").contract)
    }

    @Test
    fun theHandToTheLeftLeadsThenDummyLaysItsHandDownAndTheDeclarerPlaysIt() {
        val state = dealt().calling("7S P P P")

        assertEquals(listOf(b), state.movers())

        val led = Bridge.making(state, b, Bridge.legalMoves(state, b).first())
        assertEquals(listOf(c), led.movers())
        assertEquals(listOf(Bridge.layDown), Bridge.legalMoves(led, c))

        val laid = Bridge.making(led, c, Bridge.layDown)
        assertEquals(listOf(a), laid.movers())
        assertEquals(setOf(Tricks.laid), Bridge.legalMoves(laid, a).map { (it as Move.Play).from }.toSet())
        assertEquals(cards("AD KD QD JD 10D 9D 8D 7D 6D 5D 4D 3D 2D"), Bridge.view(laid, d).piles.single { it.id == Tricks.laid }.pieces)
        assertEquals(13, laid.playedOut().tricks.taken(a))
    }

    @Test
    fun theDeclarerSetsACardAsideOnlyWhileTheSeatBeforeItPlaysSinceOtherwiseItPlaysFromTheDummyFirst() {
        val state = dealt().calling("7S P P P")
        val laid = Bridge.making(Bridge.making(state, b, Bridge.legalMoves(state, b).first()), c, Bridge.layDown)
        val fromDummy = Bridge.making(laid, a, Bridge.legalMoves(laid, a).first())

        assertEquals(listOf(d), fromDummy.movers())
        assertEquals(listOf(true, true, false), listOf(state, laid, fromDummy).map { Bridge.premoves(it, a).isEmpty() })
    }

    @Test
    fun aHandEveryonePassesIsDealtAgainByTheNextDealerOrInFourHandsByTheSameOne() {
        for ((rules, dealer) in mapOf(Rules.DEFAULT to b, Rules.DEFAULT.with(Bridge.isRubber, false) to a)) {
            val passed = dealt(rules).calling("P P P P")
            val next = Bridge.making(passed, dealer, Bridge.dealing)

            assertEquals(Notice("Everyone passes"), Bridge.notice(passed, a))
            assertEquals(listOf(dealer), passed.movers())
            assertEquals(dealer to 0, next.auction.dealer to next.hands)
        }
    }

    @Test
    fun aContractMadeScoresAsItDoesAtABridgeTable() {
        assertEquals(listOf(20, 60, 40, 120, 400), listOf(contract("1C"), contract("2H"), contract("1NT"), contract("4S"), contract("3NT", times = 4)).map { it.trickScore })
        assertEquals("an overtrick", 90 + 30, scored(contract("3S"), over = 1))
        assertEquals("doubled, with one over", 60 + 50 + 100, scored(contract("1H", times = 2), over = 1))
        assertEquals("redoubled, vulnerable, with one over", 120 + 100 + 400, scored(contract("1H", times = 4), over = 1, vulnerable = true))
        assertEquals("a small slam", 180 + 500, scored(contract("6S"), over = 0))
        assertEquals("a vulnerable grand slam", 220 + 1500, scored(contract("7NT"), over = 0, vulnerable = true))
    }

    @Test
    fun aContractThatGoesDownScoresForTheOtherSide() {
        assertEquals(-150, scored(contract("3S"), over = -3))
        assertEquals(-300, scored(contract("3S"), over = -3, vulnerable = true))
        assertEquals(-800, scored(contract("3S", times = 2), over = -4))
        assertEquals(-1100, scored(contract("3S", times = 2), over = -4, vulnerable = true))
        assertEquals(-1600, scored(contract("3S", times = 4), over = -4))
    }

    @Test
    fun twoGamesWinARubberAndAGameIsMadeOfPartScoresThatThenStartOver() {
        val part = dealt().copy(below = mapOf(ours to 60, theirs to 80)).calling("2S P P P").playedOut()

        assertEquals(Notice("makes 2 spades with 5 over: 210 points and a game", a), Bridge.notice(part, d))
        assertEquals(mapOf(ours to 1, theirs to 0), part.games)
        assertEquals(mapOf(ours to 0, theirs to 0), part.below)
        assertNull(Bridge.outcome(part))

        val won = dealt().copy(games = mapOf(ours to 1, theirs to 0)).calling("7S P P P").playedOut()

        assertEquals(mapOf(ours to 210 + 1500 + 700, theirs to 0), won.scores)
        assertEquals(outcomeOf(listOf(ours, theirs), tied = emptySet()), Bridge.outcome(won))
    }

    @Test
    fun inFourHandsAGameScoresABonusAtOnceAndTheMostPointsWin() {
        val four = Rules.DEFAULT.with(Bridge.isRubber, false)

        assertEquals(60 + 5 * 30 + 50, dealt(four).calling("2S P P P").playedOut().scores[ours])
        assertEquals("vulnerable in the last", 120 + 3 * 30 + 500, dealt(four).copy(hands = 3).calling("4S P P P").playedOut().scores[ours])
        assertEquals(outcomeOf(listOf(ours, theirs), tied = emptySet()), Bridge.outcome(dealt(four).copy(hands = 3).calling("4S P P P").playedOut()))
    }
}
