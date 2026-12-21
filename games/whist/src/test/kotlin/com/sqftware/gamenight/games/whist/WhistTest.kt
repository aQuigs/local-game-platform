package com.sqftware.gamenight.games.whist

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
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WhistContractTest : CardGameContract<WhistState>(Whist)

class WhistTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun dealt(vararg hands: String, trump: Suit? = Suit.HEARTS, seed: Long = 0) = hands.map(::cards).let { Whist.deal(it, standardDeck() - it.flatten().toSet(), trump, seed) }

    private fun WhistState.playing(text: String) = Whist.playing(this, text)

    private fun WhistState.held() = seats(3).map { tricks.table[Tricks.hand(it)].size }

    /** Three seats play three cards each: the first takes two tricks, the second one, and the third is out. */
    private val over = dealt("AC 2D KS", "3C KD 4S", "2C 3D 5S").playing("AC 3C 2C 2D KD 3D 4S 5S KS")

    @Test
    fun theFirstHandIsSevenCardsWithTrumpTurnedFromTheDeck() {
        for (players in Whist.players) {
            val start = Whist.start(players, Rules.DEFAULT, seed = 1)
            val turned = start.tricks.table[Tricks.turnedUp].single()

            assertEquals(List(players) { 7 }, seats(players).map { start.tricks.table[Tricks.hand(it)].size })
            assertEquals(Fact("Trump", turned.suit.word), Whist.facts(start, a).first())
            assertEquals(7, Whist.playable(start, b).size)
        }
    }

    @Test
    fun theHighestTrumpTakesATrick() {
        val taken = dealt("AC 2D", "2H KD", "KC 3D").playing("AC 2H KC")

        assertEquals(Notice("wins the trick", b), Whist.notice(taken, a))
        assertEquals(listOf("Hearts", "0", "1", "0"), Whist.facts(taken, a).map(Fact::value))
    }

    @Test
    fun aSeatThatTakesNoTrickIsOutAndTheNextHandIsACardShorter() {
        assertEquals(Notice("{2}'s out! {0} picks trump"), Whist.notice(over, b))
        assertEquals(listOf(Fact("Out", seats = setOf(c))), Whist.facts(over, a).filter { it.label == "Out" })
        assertEquals(List(3) { listOf(nextHand) }, seats(3).map { Whist.legalMoves(over, it) })
        assertNull(Whist.outcome(over))

        val twoOut = dealt("AC AD", "3C 3D", "2C 2D", "KC KH").playing("AC 3C 2C KC AD 3D 2D KH")
        assertEquals(Notice("2 are out! {3} wins the tie at random and picks trump"), Whist.notice(twoOut, a))

        val next = Whist.making(over, b, nextHand)

        assertEquals(listOf(2, 2, 0), next.held())
        assertEquals(emptyList<Move>(), Whist.legalMoves(next, c))
    }

    @Test
    fun theSeatWithTheMostTricksNamesTrumpAndLeads() {
        val next = Whist.making(over, b, nextHand)

        assertNull(next.trump)
        assertEquals(listOf("Clubs", "Diamonds", "Hearts", "Spades"), Whist.sayable(next, a))
        assertEquals(emptyList<Move>(), Whist.legalMoves(next, b))
        assertEquals(listOf(Notice("Name the trump suit"), null), listOf(a, b).map { Whist.notice(next, it) })

        val named = Whist.making(next, a, Move.Say("Spades"))

        assertEquals(Suit.SPADES, named.trump)
        assertEquals(2, Whist.playable(named, a).size)
    }

    @Test
    fun aTieForTheMostTricksIsBrokenByTheSeed() {
        val namers = (1L..20L).map { seed -> Whist.notice(dealt("AC 2D", "2C KD", seed = seed).playing("AC 2C 2D KD"), a)?.seat }

        assertEquals(setOf(a, b), namers.toSet())

        val tied = dealt("AC 2D", "2C KD", seed = 3).playing("AC 2C 2D KD")
        assertEquals("wins the tie at random and picks trump next", Whist.notice(tied, a)?.text)
        assertEquals(Whist.notice(tied, a)?.seat, Whist.making(tied, a, nextHand).tricks.leader)
    }

    @Test
    fun theLastSeatInWinsAndSeatsKnockedOutTogetherShareAPlace() {
        val over = dealt("AC", "2C", "3C").playing("AC 2C 3C")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b, c))), Whist.outcome(over))
        assertEquals(Notice("wins the game", a), Whist.notice(over, b))
        assertEquals(emptyList<Move>(), Whist.legalMoves(over, a))

        val inTurn = this.over.copy(tricks = dealt("AD", "2D", "").tricks.copy(playing = listOf(a, b))).playing("AD 2D")
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b), setOf(c))), Whist.outcome(inTurn))
    }

    @Test
    fun trumpMayBeTurnedUpForEveryHand() {
        val turnedUp = over.copy(rules = Rules.DEFAULT.with(Whist.winnerNames, false))
        assertEquals(Notice("{2}'s out! {0} leads"), Whist.notice(turnedUp, b))

        val next = Whist.making(turnedUp, b, nextHand)

        assertEquals(next.tricks.table[Tricks.turnedUp].single().suit, next.trump)
        assertEquals(2, Whist.playable(next, a).size)
    }

    @Test
    fun theTableSaysHowLongTheFirstHandIs() {
        val start = Whist.start(players = 5, Rules.DEFAULT.with(Whist.cardsOption, 10), seed = 1)

        assertEquals(List(5) { 10 }, seats(5).map { start.tricks.table[Tricks.hand(it)].size })
    }
}
