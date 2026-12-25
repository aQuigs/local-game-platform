package com.sqftware.gamenight.games.indianpoker

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.indianpoker.IndianPoker.allIn
import com.sqftware.gamenight.games.indianpoker.IndianPoker.ante
import com.sqftware.gamenight.games.indianpoker.IndianPoker.check
import com.sqftware.gamenight.games.indianpoker.IndianPoker.fold
import com.sqftware.gamenight.games.indianpoker.IndianPoker.shuffle
import com.sqftware.gamenight.games.indianpoker.IndianPoker.take
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndianPokerContractTest : CardGameContract<IndianPokerState>(IndianPoker) {
    @Test
    fun noChipIsEverMadeOrLost() = everyMatch { match, told ->
        val state = match.state
        val all = match.seats.size * state.rules[IndianPoker.chipsOption]

        assertTrue(told, state.chips.values.all { it >= 0 })
        assertEquals(told, all, IndianPoker.stakes(state).values.sumOf { it.sum() })
        assertEquals("$told: each is some seat's, or won and yet to be taken", all, IndianPoker.takings(state).each.sum() + state.won.values.sum())
    }

    @Test
    fun nobodyStillInSeesTheirOwnCardUntilTheBettingIsOver() = everyMatch { match, told ->
        for (seat in if (match.state.won.isEmpty()) match.state.bets.keys - match.state.folded else emptySet()) {
            assertEquals("$told, $seat", listOf(null), match.snapshot(seat).view.piles.single { it.id == IndianPoker.card(seat) }.pieces)
        }
    }
}

/** The last seat deals the first hand, so seat a bets first. */
class IndianPokerTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** A hand in which each seat has the card given, and is about to bet, with so many chips after its ante. */
    private fun hand(text: String, chips: List<Int>? = null, rules: Rules = Rules.DEFAULT): IndianPokerState {
        val held = cards(text)
        val everyone = seats(held.size)
        val dealt = everyone.fold(IndianPoker.start(held.size, rules, seed = 1)) { state, seat -> state.making(seat, ante) }

        val given = everyone.fold(dealt.table.gathered(IndianPoker.deck)) { table, seat -> table.move(IndianPoker.deck, listOf(table[IndianPoker.deck].indexOf(held[seat.index])), IndianPoker.card(seat)) }
        val left = chips?.let { everyone.zip(it).toMap() } ?: dealt.chips

        return dealt.copy(table = given, chips = left, toBet = dealt.toBet.filter { left.getValue(it) > 0 })
    }

    private fun IndianPokerState.making(seat: Seat, vararg moves: Move) = moves.fold(this) { state, move -> IndianPoker.making(state, seat, move) }

    private fun IndianPokerState.offered(seat: Seat) = IndianPoker.legalMoves(this, seat)

    private fun IndianPokerState.seen(by: Seat) = seats(chips.size).map { seat -> IndianPoker.view(this, by).piles.single { it.id == IndianPoker.card(seat) }.pieces.singleOrNull() }

    private val IndianPokerState.inPot get() = IndianPoker.stakes(this).getValue(IndianPoker.pot).sum()

    private fun say(word: String) = Move.Say(word)

    private fun bet(chips: Int) = Move.Say("Bet $chips", bid = Bid(chips))

    private fun raise(chips: Int) = Move.Say("Raise $chips", bid = Bid(chips))

    @Test
    fun eachPlayerAntesForACardThatAllOthersSeeAndNobodyBetsUntilEveryoneHasOne() {
        val two = IndianPoker.start(players = 3, Rules.DEFAULT, seed = 1).run { making(c, ante).making(a, ante) }
        val (first, third) = listOf(a, c).map { two.table[IndianPoker.card(it)].single() }

        assertEquals(listOf(null, null, third), two.seen(by = a))
        assertEquals(listOf(first, null, third), two.seen(by = b))
        assertEquals(listOf(emptyList(), listOf(cashOut, ante), emptyList()), seats(3).map { two.offered(it) })

        val all = two.making(b, ante)

        assertEquals(3, all.inPot)
        assertEquals((1..5).map(::bet) + check, all.offered(a))
        assertEquals(emptyList<Move>(), all.offered(b))
    }

    @Test
    fun theLastBetIsSeenBeforeTheCardsAndWhatNobodyMatchedIsThenGivenBack() {
        val bet = hand("AC KD", chips = listOf(15, 3)).making(a, bet(5))
        val called = IndianPoker.play(bet, b, allIn)

        assertEquals(listOf(10, 0, 10), listOf(called.chips[a], called.chips[b], called.inPot))
        assertEquals(Notice("is all in", b), IndianPoker.notice(called, a))
        assertEquals(12, IndianPoker.onward(called)?.chips?.get(a))
    }

    @Test
    fun ifEveryoneChecksTheHighestCardWinsTheAntes() {
        val over = hand("9C AD KS").making(a, check).making(b, check).making(c, check)

        assertEquals(cards("9C AD KS"), over.seen(by = a))
        assertEquals(Notice("wins with the A♦", b), IndianPoker.notice(over, a))
        assertEquals(listOf(emptyList(), listOf(take(3)), emptyList()), seats(3).map { over.offered(it) })
        assertEquals("the pot is yet to be taken", listOf(19, 19, 19), IndianPoker.takings(over).each)
        assertEquals(mapOf(a to 19, b to 22, c to 19), over.making(b, take(3)).chips)
    }

    @Test
    fun aBetIsCalledRaisedOrFoldedToUntilAllHavePutInTheSame() {
        val bet = hand("9C AD KS").making(a, check).making(b, bet(1))

        assertEquals(listOf(fold) + (1..5).map(::raise) + say("Call 1"), bet.offered(c))

        val raised = bet.making(c, raise(5))

        assertEquals(listOf(fold) + (1..5).map(::raise) + say("Call 6"), raised.offered(a))

        val called = raised.making(a, fold).making(b, say("Call 5"))

        assertEquals(mapOf(b to 15), called.won)
    }

    @Test
    fun whoeverFoldsSeesTheirCardAndTheLastOneInWinsWithAnyCard() {
        val folded = hand("AC 2D KS").making(a, check).making(b, bet(5)).making(c, fold)

        assertEquals(listOf(null, null, cards("KS").single()), listOf(a, b, c).map { folded.seen(by = it)[2] })
        assertEquals(emptyMap<Seat, Int>(), folded.won)

        val won = folded.making(a, fold)

        assertEquals(Notice("wins, as everyone else folded", b), IndianPoker.notice(won, a))
        // The 5 that nobody matched were never at stake
        assertEquals(mapOf(b to 3), won.won)
        assertEquals(19, won.chips[b])
    }

    @Test
    fun aTieSplitsThePotWithTheOddChipToTheFirstFromTheDealersLeft() {
        val tied = hand("KC KD 2S").making(a, check).making(b, check).making(c, check)

        assertEquals(mapOf(a to 2, b to 1), tied.won)
        assertEquals(Notice("It's a tie, so the pot is split"), IndianPoker.notice(tied, a))

        assertEquals(listOf(listOf(take(2)), listOf(take(1)), emptyList()), seats(3).map { tied.offered(it) })
        assertEquals(2, tied.making(b, take(1)).inPot)
    }

    @Test
    fun aSeatThatIsAllInWinsFromEachOtherOnlyAsMuchAsItPutIn() {
        val bet = hand("AC KD 2S", chips = listOf(2, 10, 10)).making(a, check).making(b, bet(5)).making(c, say("Call 5"))

        assertEquals(listOf(allIn, fold), bet.offered(a))

        val over = bet.making(a, allIn)

        assertEquals(mapOf(a to 9, b to 6), over.won)
        assertEquals(Notice("wins 9 with the A♣", a), IndianPoker.notice(over, a))
    }

    @Test
    fun nobodyIsAskedToBetAgainstSeatsThatAreAllIn() {
        val allIns = hand("AC KD 2S", chips = listOf(5, 5, 20)).making(a, allIn).making(b, allIn)

        assertEquals(listOf(fold, say("Call 5")), allIns.offered(c))
        assertEquals(mapOf(a to 18), allIns.making(c, say("Call 5")).won)
    }

    @Test
    fun anyBetUpToTheBiggestRaiseIsOfferedOrAllAPlayerHas() {
        fun offered(biggest: Int, chips: Int) = hand("AC KD", listOf(chips, 20), Rules.DEFAULT.with(IndianPoker.raiseOption, biggest)).offered(a) - check

        assertEquals(listOf(bet(1)), offered(biggest = 1, chips = 20))
        assertEquals(listOf(bet(1), bet(2)), offered(biggest = 2, chips = 20))
        assertEquals(listOf(allIn, bet(1)), offered(biggest = 5, chips = 2))
        assertEquals(listOf(allIn) + (1 until 20).map(::bet), offered(biggest = Int.MAX_VALUE, chips = 20))
    }

    @Test
    fun aPlayerWithoutChipsIsOutAndTheDealPassesOnUntilFewerThanTwoAreLeftIn() {
        val over = hand("AC KD 2S", chips = listOf(5, 20, 5)).making(a, allIn).making(b, fold).making(c, allIn).making(a, take(13))

        assertEquals(setOf(a, b), over.contenders.stillIn)
        assertEquals(a, over.dealer)
        assertEquals(listOf(listOf(shuffle), emptyList(), emptyList()), seats(3).map { over.offered(it) })
        assertNull(IndianPoker.outcome(over))

        val next = over.making(a, shuffle)
        assertEquals(listOf(listOf(cashOut, ante), listOf(cashOut, ante), emptyList()), seats(3).map { next.offered(it) })
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a), setOf(c))), IndianPoker.outcome(next.making(b, cashOut)))

        val alone = over.copy(chips = mapOf(a to 0, b to 30, c to 0), contenders = over.contenders.without(setOf(a)))
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a), setOf(c)), mapOf(1 to "lasted longer")), IndianPoker.outcome(alone))
    }

    @Test
    fun aHandIsPlayedWithoutWhoeverCashedOutAndWhoeverBuysBackInAmidItWaitsForTheNext() {
        val start = IndianPoker.start(players = 3, Rules.DEFAULT, seed = 1)
        val left = start.making(b, ante).making(c, ante).making(a, cashOut)

        assertEquals("the hand begins without a", listOf(listOf(buyIn), (1..5).map(::bet) + check, emptyList()), seats(3).map { left.offered(it) })
        assertEquals("nobody waits for them", setOf(b), IndianPoker.matchFrom(left, players = 3).toAct)

        val back = left.making(a, buyIn).making(b, check).making(c, bet(1))
        assertEquals(emptyList<Move>(), back.offered(a))

        val next = back.making(b, fold).making(c, take(2)).run { making(dealer, shuffle) }
        assertEquals(seats(3).map { listOf(cashOut, ante) }, seats(3).map { next.offered(it) })
    }

    @Test
    fun whoeverIsLeftAloneHasTheirAnteBack() {
        val alone = IndianPoker.start(players = 2, Rules.DEFAULT, seed = 1).making(a, ante).making(b, cashOut)

        assertEquals(listOf(20, 20), alone.chips.values.toList())
        assertEquals(0, alone.inPot)
        assertEquals(outcomeOf(listOf(setOf(a, b))), IndianPoker.outcome(alone))
    }

    @Test
    fun aPlayerWhoFoldsTheHighestCardIsTold() {
        val told = IndianPoker.results(hand("KC AD 2S"), players = 3, a to bet(1), b to fold, c to say("Call 1"), a to take(5), a to shuffle, b to cashOut, c to cashOut)

        assertEquals(listOf(0, 1, 0), told.line("Folded the best"))
        assertEquals(listOf(1, 0, 0), told.line("Pots won"))
        assertEquals(listOf(5, null, null), told.line("Biggest pot won"))
    }
}
