package com.sqftware.gamenight.games.jiujitsu

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.collect
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.bid
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.deck
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.hand
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.prize
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.spent
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.won
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PsychologicalJiuJitsuContractTest : CardGameContract<JiuJitsuState>(PsychologicalJiuJitsu) {
    override fun pack(players: Int, rules: Rules) = PsychologicalJiuJitsu.prizes + PsychologicalJiuJitsu.hands(players).flatten()
}

/** The first prize is the last written. */
class PsychologicalJiuJitsuTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun game(vararg hands: String, prizes: String, cancel: Boolean = true) =
        PsychologicalJiuJitsu.deal(hands.map { cards(it) }, cards(prizes), Rules.DEFAULT.with(PsychologicalJiuJitsu.cancel, cancel)).onward()

    private fun JiuJitsuState.onward() = checkNotNull(PsychologicalJiuJitsu.onward(this))

    private fun JiuJitsuState.moves(seat: Seat) = PsychologicalJiuJitsu.legalMoves(this, seat)

    private fun JiuJitsuState.bids(seat: Seat) = PsychologicalJiuJitsu.play(this, seat, bidding(seat, 0))

    private fun bidding(seat: Seat, at: Int) = Move.Play(hand(seat), listOf(at), bid(seat), word = "Bid")

    /** Every seat bids its first card, and all are turned up. */
    private fun JiuJitsuState.allBid() = seats(players).fold(this) { state, seat -> state.bids(seat) }.onward()

    private fun JiuJitsuState.collects(seat: Seat) = PsychologicalJiuJitsu.play(this, seat, collect(listOf(prize)))

    private fun JiuJitsuState.assertPile(text: String, pile: PileId) = assertEquals(cards(text), table[pile])

    private fun JiuJitsuState.assertTold(text: String, seat: Seat? = null) = assertEquals(Notice(text, seat), PsychologicalJiuJitsu.notice(this, a))

    private fun JiuJitsuState.seen(pile: PileId, by: Seat) = PsychologicalJiuJitsu.view(this, by).piles.single { it.id == pile }.pieces

    @Test
    fun everyoneHasASuitAndTheDiamondsAreThePrizes() {
        val start = PsychologicalJiuJitsu.start(5, Rules.DEFAULT, seed = 1)
        val hands = seats(5).map { start.table[hand(it)] }

        assertEquals(List(5) { Rank.inSuit }, hands.map { hand -> hand.map { it.rank } })
        assertEquals(List(5) { 1 }, hands.map { hand -> hand.distinctBy { it.suit }.size })
        assertEquals(setOf(Suit.DIAMONDS), start.table[deck].map { it.suit }.toSet())
    }

    @Test
    fun everyoneBidsOnceAndNobodySeesItUntilAllHave() {
        val start = game("KS 2S", "QC 3C", prizes = "AD 7D")
        start.assertTold("Bid for 7 points")

        val one = start.bids(a)
        assertEquals(emptyList<Move>(), one.moves(a))
        assertEquals(listOf(bidding(b, 0), bidding(b, 1)), one.moves(b))
        assertEquals(listOf(null) to cards("KS"), one.seen(bid(a), by = b) to one.seen(bid(a), by = a))

        assertEquals(cards("KS"), one.bids(b).onward().seen(bid(a), by = b))
    }

    @Test
    fun theHighestBidTakesThePrizeAndAnAceIsLow() {
        val shown = game("2S KS", "AC 3C", prizes = "5D QD").allBid()
        shown.assertTold("wins the bid", a)
        assertEquals(emptyList<Move>(), shown.moves(b))

        val next = shown.collects(a).onward()
        next.assertPile("QD", won(a))
        next.assertPile("2S", spent(a))
        next.assertPile("5D", prize)
        assertEquals("12", PsychologicalJiuJitsu.facts(next, b).single { a in it.seats }.value)
    }

    @Test
    fun theOthersSeeWhatASeatHasSpentAndNothingElseOfItsCards() {
        val second = game("2S KS 5S", "AC 3C 6C", prizes = "5D 9D QD").allBid().collects(a).onward().bids(a)

        assertEquals(cards("2S"), second.seen(spent(a), by = b))
        assertEquals(listOf(listOf(null), listOf(null), listOf(null)), listOf(bid(a), hand(a), deck).map { second.seen(it, by = b) })
    }

    @Test
    fun aPrizeThatNobodyWinsStaysForTheNextRound() {
        val tied = game("7S 8S", "7C 9C", prizes = "2D KD").allBid()
        tied.assertTold("A tie! It stays for the next round")

        val next = tied.onward().onward()
        next.assertPile("KD 2D", prize)
        next.assertTold("Bid for 15 points")

        val over = next.allBid().collects(b)
        over.assertPile("KD 2D", won(b))
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), PsychologicalJiuJitsu.outcome(over))
    }

    @Test
    fun nobodyGetsTheLastPrizeOnATie() {
        val tied = game("7S", "7C", prizes = "KD").allBid()
        tied.assertTold("A tie! Nobody wins")
        assertNull(PsychologicalJiuJitsu.outcome(tied))

        assertEquals(outcomeOf(listOf(setOf(a, b))), PsychologicalJiuJitsu.outcome(tied.onward()))
    }

    @Test
    fun bidsThatTieCancelOutUnlessThatRuleIsOff() {
        fun tied(cancel: Boolean) = game("KS 2S", "KC 3C", "4H 5H", prizes = "2D 9D", cancel = cancel).allBid()

        tied(cancel = true).assertTold("wins the bid", c)
        tied(cancel = false).assertTold("A tie! It stays for the next round")
        game("KS 2S", "4C 3C", "4H 5H", prizes = "2D 9D", cancel = false).allBid().assertTold("wins the bid", a)
    }
}
