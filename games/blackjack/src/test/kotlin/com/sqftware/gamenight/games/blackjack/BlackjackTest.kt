package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.blackjack.Blackjack.bet
import com.sqftware.gamenight.games.blackjack.Blackjack.double
import com.sqftware.gamenight.games.blackjack.Blackjack.hit
import com.sqftware.gamenight.games.blackjack.Blackjack.stand
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackjackContractTest : CardGameContract<BlackjackState>(Blackjack) {
    override fun pack(players: Int, rules: Rules) = pack(rules[Blackjack.decksOption])

    @Test
    fun chipsAreNeverOwedAndOnlySeatsThatHaveBetAreDealtCards() = everyMatch { match, told ->
        val state = match.state

        assertTrue(told, state.chips.values.all { it >= 0 })
        assertTrue(told, match.seats.all { it in state.bets || state.table[Blackjack.hand(it)].isEmpty() })
    }
}

/** Cards are written in the order they are dealt: two around the seats, the dealer's two with the hidden one last, then those drawn. */
class BlackjackTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun game(cards: String) = Blackjack.laidOut(players = 2, cards(cards).reversed())

    /** A hand both seats have bet 10 on. */
    private fun hand(cards: String) = game(cards).saying(a, bet(10)).saying(b, bet(10))

    private fun BlackjackState.saying(seat: Seat, vararg words: CardMove) = words.fold(this) { state, word ->
        assertTrue("$seat may not $word", word in offered(seat))

        generateSequence(Blackjack.play(state, seat, word), Blackjack::onward).last()
    }

    private fun BlackjackState.offered(seat: Seat) = Blackjack.legalMoves(this, seat)

    private fun BlackjackState.facts(seat: Seat) = Blackjack.facts(this, a).filter { it.seats == setOf(seat) }.map { it.label to it.value }

    @Test
    fun everySeatBetsAtOnceAndTheCardsAreDealtOnceAllHave() {
        val dealt = game("2C 3C 4C 5C 6C 7C")
        val oneBet = dealt.saying(b, bet(25))

        assertEquals(listOf(bet(5), bet(10), bet(25)), dealt.offered(a))
        assertEquals(Notice("Place your bets"), Blackjack.notice(oneBet, a))
        assertEquals(emptyList<CardMove>(), oneBet.offered(b))
        assertEquals(listOf("Chips" to "75", "Bet" to "25"), oneBet.facts(b))

        val table = oneBet.saying(a, bet(5)).table

        assertEquals(cards("2C 4C"), table[Blackjack.hand(a)])
        assertEquals(cards("3C 5C"), table[Blackjack.hand(b)])
        assertEquals(cards("6C"), table[Blackjack.upcards])
        assertEquals(cards("7C"), table[Blackjack.hole])
    }

    @Test
    fun aSeatBetsOnlyWhatItCanAffordOrTheLittleItHasLeft() {
        fun offered(chips: Int) = game("").copy(chips = mapOf(a to chips, b to 100)).offered(a)

        assertEquals(listOf(bet(5), bet(10)), offered(chips = 24))
        assertEquals(listOf(bet(3)), offered(chips = 3))
        assertEquals(emptyList<CardMove>(), offered(chips = 0))
    }

    @Test
    fun theDealersHiddenCardIsSeenAndCountedOnlyAtTheShowdown() {
        val playing = hand("10C 9C 10D 9D KS 8H")
        val shown = playing.saying(a, stand).saying(b, stand)

        fun BlackjackState.hole() = Blackjack.view(this, a).piles.single { it.id == Blackjack.hole }.cards

        assertEquals(listOf(null), playing.hole())
        assertTrue(Fact("Dealer", "10") in Blackjack.facts(playing, a))
        assertEquals(cards("8H"), shown.hole())
        assertTrue(Fact("Dealer", "18") in Blackjack.facts(shown, a))
        assertEquals(Notice("The dealer has 18"), Blackjack.notice(shown, a))
    }

    @Test
    fun theDealerTurnsOverTheHiddenCardThenDrawsOneAtATime() {
        val stood = Blackjack.play(hand("10C 9C 10D 9D 2S 3H 4C 5C 6D").saying(a, stand), b, stand)
        val steps = generateSequence(stood, Blackjack::onward).toList()

        fun BlackjackState.dealt() = Blackjack.view(this, a).piles.filter { it.label == "Dealer" }.sumOf { pile -> pile.cards.count { it != null } }

        assertEquals(listOf(1, 2, 3, 4, 5), steps.map { it.dealt() })
        assertEquals(listOf(null, null, null, null), steps.dropLast(1).map { it.won })
        assertEquals(Notice("The dealer has 20"), Blackjack.notice(steps.last(), a))
    }

    @Test
    fun seatsPlayInTurnAndDoubleOnlyBeforeTheyTakeACard() {
        val playing = hand("2C 9C 3D 9D KS 8H 4S")

        assertEquals(listOf(hit, stand, double), playing.offered(a))
        assertEquals(emptyList<CardMove>(), playing.offered(b))

        val hitOnce = playing.saying(a, hit)

        assertEquals(listOf(hit, stand), hitOnce.offered(a))
        assertEquals(listOf("Chips" to "90", "Bet" to "10", "Total" to "9"), hitOnce.facts(a))
        assertEquals(listOf(hit, stand, double), hitOnce.saying(a, stand).offered(b))
    }

    @Test
    fun aSeatThatCannotCoverItsBetAgainMayNotDouble() {
        val dealt = hand("2C 9C 3D 9D KS 8H")

        assertEquals(listOf(hit, stand), dealt.copy(chips = mapOf(a to 9, b to 90)).offered(a))
    }

    @Test
    fun aDoubleTakesOneCardForTwiceTheBet() {
        val over = hand("5C 9C 6D 9D KS 8H 10S").saying(a, double).saying(b, stand)

        assertEquals(mapOf(a to 20, b to 0), over.won)
        assertEquals(mapOf(a to 120, b to 100), over.chips)
        assertEquals(listOf("Chips" to "120", "Won" to "20", "Total" to "21"), over.facts(a))
        assertEquals(listOf("Chips" to "100", "Tied" to "", "Total" to "18"), over.facts(b))
    }

    @Test
    fun aSeatThatGoesOverLosesAtOnceEvenIfTheDealerGoesOverToo() {
        val bust = hand("10C 9C 6D 9D KS 6H JS QS").saying(a, hit)

        assertEquals(listOf(hit, stand, double), bust.offered(b))

        val over = bust.saying(b, stand)

        assertEquals(mapOf(a to -10, b to 10), over.won)
        assertEquals(listOf("Chips" to "90", "Lost" to "10", "Total" to "26 (bust)"), over.facts(a))
        assertEquals(Notice("The dealer has 26 (bust)"), Blackjack.notice(over, a))
    }

    @Test
    fun aSeatThatReachesTwentyOneHasNothingMoreToSay() {
        assertEquals(listOf(b), hand("10C 9C 6D 9D KS 8H 5S").saying(a, hit).toPlay)
    }

    @Test
    fun theDealerDrawsToSeventeenAndStandsOnASoftOne() {
        val drew = hand("10C 9C 8D 9D 2S 3H 4H 5D 3S KD").saying(a, stand).saying(b, stand)
        val soft = hand("10C 9C 8D 9D 6S AH KD").saying(a, stand).saying(b, stand)

        assertEquals(cards("2S 4H 5D 3S"), drew.table[Blackjack.upcards])
        assertEquals(cards("6S"), soft.table[Blackjack.upcards])
        assertEquals(mapOf(a to 10, b to 10), soft.won)
    }

    @Test
    fun theDealerDrawsNothingWhenEverySeatHasGoneOver() {
        val over = hand("10C 10D 6C 6D 2S 3H KS KD").saying(a, hit).saying(b, hit)

        assertEquals(cards("2S"), over.table[Blackjack.upcards])
        assertEquals(mapOf(a to -10, b to -10), over.won)
    }

    @Test
    fun aBlackjackPaysThreeToTwoRoundedDownAndBeatsAnotherTwentyOne() {
        val over = game("AC 7C KC 7D 10S 6H 7S 5H").saying(a, bet(5)).saying(b, bet(5)).saying(b, hit)

        assertEquals(mapOf(a to 7, b to 0), over.won)
        assertEquals(listOf("Chips" to "107", "Won" to "7", "Total" to "blackjack"), over.facts(a))
    }

    @Test
    fun theDealersBlackjackEndsTheHandAndOnlyABlackjackTiesIt() {
        val over = hand("AC 7C KC 7D AS KH")

        assertEquals(mapOf(a to 0, b to -10), over.won)
        assertEquals(Notice("The dealer has blackjack"), Blackjack.notice(over, a))
    }

    @Test
    fun acesCountAsElevenUntilThatGoesOver() {
        val two = hand("AC 9C AD 9D KS 8H 9H")

        assertTrue("Total" to "12" in two.facts(a))
        assertTrue("Total" to "21" in two.saying(a, hit).facts(a))
    }

    @Test
    fun theHandLiesOnTheTableUntilASeatWithChipsCallsForTheNext() {
        val over = hand("10C 9C 8D 9D KS 7H").saying(a, stand).saying(b, stand)

        assertEquals(listOf(nextHand), over.offered(b))
        assertEquals(emptyList<CardMove>(), over.copy(chips = mapOf(a to 0, b to 110)).offered(a))

        val next = over.saying(b, nextHand)

        assertEquals(6, next.table[Blackjack.deck].size)
        assertEquals(listOf(bet(5), bet(10), bet(25)), next.offered(a))
        assertTrue(Fact("Hand", "2 of 10") in Blackjack.facts(next, a))
        assertEquals(listOf("Chips" to "110"), next.facts(a))
    }

    @Test
    fun aSeatOutOfChipsIsDealtNoMoreHands() {
        val playing = game("10C 8D KS 7H").copy(chips = mapOf(a to 0, b to 40)).saying(b, bet(5))

        assertEquals(cards("10C 8D"), playing.table[Blackjack.hand(b)])
        assertEquals(listOf(b), playing.toPlay)
    }

    @Test
    fun theGameIsOverAfterTheLastHandAndTheMostChipsWin() {
        val rules = Rules.DEFAULT.with(Blackjack.handsOption, 5)
        val last = hand("10C 9C 10D 9D KS 9H").copy(hand = 5, hands = Blackjack.start(players = 2, rules, seed = 1).hands)
        val over = last.saying(a, stand).saying(b, stand)

        assertNull(Blackjack.outcome(last))
        assertEquals(Outcome(listOf(setOf(a), setOf(b))), Blackjack.outcome(over))
        assertEquals(Notice("wins the game", a), Blackjack.notice(over, b))
    }

    @Test
    fun theGameIsOverOnceNobodyHasAChip() {
        val over = hand("10C 9C 6D 9D KS 9H").copy(chips = mapOf(a to 0, b to 0)).saying(a, stand).saying(b, stand)

        assertEquals(Outcome(listOf(seats(2).toSet())), Blackjack.outcome(over))
        assertEquals(Notice("It's a tie for first place"), Blackjack.notice(over, a))
    }
}
