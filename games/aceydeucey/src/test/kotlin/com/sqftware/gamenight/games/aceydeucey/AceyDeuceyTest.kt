package com.sqftware.gamenight.games.aceydeucey

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.betThePot
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.betting
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.deck
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.discards
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.high
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.higher
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.left
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.low
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.lower
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.middle
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.pass
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.right
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AceyDeuceyContractTest : CardGameContract<AceyDeuceyState>(AceyDeucey) {
    @Test
    fun noChipIsEverMadeOrLost() = everyMatch { match, told ->
        val takings = AceyDeucey.takings(match.state)

        assertTrue(told, match.state.chips.values.all { it >= 0 })
        assertEquals(told, match.seats.size * 20, takings.each.sum() + match.state.pot)
    }
}

/** The last seat deals the first round, so seat a goes first. */
class AceyDeuceyTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** A game about to deal [text] off the deck in that order, the first two cards to a, with [deck] more under them and the rest in the discards. Everyone has anted, unless [pot] is empty. */
    private fun laid(text: String, players: Int = 2, rules: Rules = Rules.DEFAULT, chips: List<Int> = List(players) { 19 }, pot: Int = players, deck: Int = 52): AceyDeuceyState {
        val start = AceyDeucey.start(players, rules, seed = 1)
        val dealing = cards(text)
        val all = start.table.gathered(discards)
        val under = all[discards].filter { it !in dealing }.take(deck)
        val laid = (under + dealing.reversed()).fold(all) { table, card -> table.move(discards, listOf(table[discards].indexOf(card)), AceyDeucey.deck) }

        return start.copy(table = laid, chips = seats(players).zip(chips).toMap(), pot = pot)
    }

    private val AceyDeuceyState.settled get() = AceyDeucey.settled(this)

    private fun AceyDeuceyState.steps() = generateSequence(this, AceyDeucey::onward).toList()

    private fun AceyDeuceyState.saying(move: Move, seat: Seat = a) = AceyDeucey.play(this, seat, move)

    /** What bets [chips]: a count, or for the most there is to bet a button of its own. */
    private fun AceyDeuceyState.bet(chips: Int, seat: Seat = a) =
        AceyDeucey.legalMoves(this, seat).single { it == betting(chips) || it == Move.Say(if (chips == pot) "Bet the pot" else "Bet $chips") }

    /** As the third card lands once [seat] has bet [chips]. */
    private fun AceyDeuceyState.landing(chips: Int, seat: Seat = a) = checkNotNull(AceyDeucey.onward(saying(bet(chips, seat), seat)))

    private val AceyDeuceyState.turnedUp get() = listOf(left, right).flatMap { table[it] }

    @Test
    fun aThirdCardBetweenWinsTheBetFromThePotAndOneOutsideLosesItToThePot() {
        val dealt = laid("5C JD 9H").settled

        assertEquals(listOf(cashOut, betting(1), betThePot, pass), AceyDeucey.legalMoves(dealt, a))
        assertEquals(emptyList<Move>(), AceyDeucey.legalMoves(dealt, b))

        val won = dealt.landing(2)
        assertEquals(Notice("wins 2", a), won.said)
        assertEquals(listOf(21, 0), listOf(won.chips[a], won.pot))

        val lost = laid("5C JD 3H").settled.landing(2)
        assertEquals(Notice("loses 2", a), lost.said)
        assertEquals(listOf(17, 4), listOf(lost.chips[a], lost.pot))
    }

    @Test
    fun aBetIsTheBettorsUntilTheThirdCardLands() {
        val bet = laid("5C JD 9H").settled.saying(betThePot)

        assertEquals(listOf(19, 19), AceyDeucey.takings(bet).each)
        assertEquals(listOf(21, 19), AceyDeucey.takings(checkNotNull(AceyDeucey.onward(bet))).each)

        // What it could pay on the post is still enough to bet, with the bet
        val last = laid("5C JD", chips = listOf(2, 19)).settled.saying(Move.Say("Bet 1"))
        assertEquals(emptyList<Fact>(), AceyDeucey.facts(last, a).filter { it.label == "Out" })
    }

    @Test
    fun hittingThePostCostsDoubleUnlessThatHouseRuleIsOff() {
        val double = laid("5C JD JS").settled.landing(2)
        assertEquals(Notice("hits the post and loses 4", a), double.said)
        assertEquals(listOf(15, 6), listOf(double.chips[a], double.pot))

        val single = laid("5C JD 5S", rules = Rules.DEFAULT.with(AceyDeucey.postPaysDouble, false)).settled.landing(2)
        assertEquals(Notice("hits the post and loses 2", a), single.said)
        assertEquals(listOf(17, 4), listOf(single.chips[a], single.pot))
    }

    @Test
    fun aBetIsNeverMoreThanThePotNorThanThePlayerCouldPayOnThePost() {
        fun offered(chips: Int, pot: Int, double: Boolean = true) =
            AceyDeucey.legalMoves(laid("2C AD", chips = listOf(chips, 20), pot = pot, rules = Rules.DEFAULT.with(AceyDeucey.postPaysDouble, double)).settled, a)

        assertEquals(listOf(cashOut, betting(1), betting(2), betThePot, pass), offered(chips = 20, pot = 3))
        assertEquals(listOf(cashOut, betting(1), betting(2), Move.Say("Bet 3"), pass), offered(chips = 7, pot = 30))
        assertEquals(Move.Say("Bet 7"), offered(chips = 7, pot = 30, double = false).dropLast(1).last())
    }

    @Test
    fun consecutiveCardsHaveNothingBetweenThemSoThereIsNoBet() {
        val steps = laid("7C 8D 2S KH").steps()
        val consecutive = steps.first { it.turnedUp.size == 2 }

        assertEquals(Notice("has two cards in a row, so no bet", a), consecutive.said)
        assertEquals(emptyList<Move>(), AceyDeucey.legalMoves(consecutive, a))
        assertEquals(cards("2S KH"), steps.last().turnedUp)
        assertEquals(listOf(cashOut, betting(1), betThePot, pass), AceyDeucey.legalMoves(steps.last(), b))
        assertEquals(19, steps.last().chips[a])
    }

    @Test
    fun aPairIsCalledHigherOrLowerAndAThirdOfItsRankIsThePost() {
        val pair = laid("9C 9D KH").settled
        assertEquals(listOf(cashOut, higher, lower, pass), AceyDeucey.legalMoves(pair, a))

        val up = pair.saying(higher)
        assertEquals(listOf(cashOut, betting(1), betThePot, pass), AceyDeucey.legalMoves(up, a))
        assertEquals(Notice("wins 1", a), up.landing(1).said)
        assertEquals(Notice("loses 1", a), pair.saying(lower).landing(1).said)
        assertEquals(Notice("wins 1", a), laid("9C 9D 4H").settled.saying(lower).landing(1).said)
        assertEquals(Notice("hits the post and loses 2", a), laid("9C 9D 9H").settled.saying(higher).landing(1).said)

        // Nothing is lower than a 2
        assertEquals(listOf(cashOut, higher, pass), AceyDeucey.legalMoves(laid("2C 2D").settled, a))
    }

    @Test
    fun aFirstAceIsCalledHighOrLowBeforeTheSecondCardIsDealt() {
        val ace = laid("AC 5D 3H").settled
        assertEquals(listOf(cashOut, high, low), AceyDeucey.legalMoves(ace, a))
        assertEquals(cards("AC"), ace.turnedUp)

        val calledLow = ace.saying(low).settled
        assertEquals(cards("AC 5D"), calledLow.turnedUp)
        assertEquals(listOf(Fact("Ace low", seats = setOf(a))), AceyDeucey.facts(calledLow, a).filter { it.label.startsWith("Ace") })
        assertEquals(Notice("wins 1", a), calledLow.landing(1).said)
        assertEquals(Notice("loses 1", a), ace.saying(high).settled.landing(1).said)

        // A second ace is high, so a low one and another are as far apart as can be, and two high ones a pair
        assertEquals(Notice("wins 1", a), laid("AC AD KH").settled.saying(low).settled.landing(1).said)
        assertEquals(Notice("hits the post and loses 2", a), laid("AC AD AH").settled.saying(low).settled.landing(1).said)
        assertEquals(listOf(cashOut, lower, pass), AceyDeucey.legalMoves(laid("AC AD").settled.saying(high).settled, a))
    }

    @Test
    fun everyoneAntesAgainOnceThePotIsEmpty() {
        val steps = laid("5C JD 9H 2S KH").settled.landing(2).steps()
        val anted = steps.single { it.said == Notice("Everyone antes 1") }

        assertEquals(listOf(20, 18, 2), listOf(anted.chips[a], anted.chips[b], anted.pot))
        assertEquals(cards("2S KH"), steps.last().turnedUp)

        val broke = checkNotNull(AceyDeucey.onward(laid("5C JD", players = 3, chips = listOf(19, 0, 19), pot = 0)))
        assertEquals(Notice("Everyone with chips antes 1"), broke.said)
    }

    @Test
    fun anAnteAfterTheDealersTurnIsTheNextRoundsAndNoPartOfWhatTheLastEndedWith() {
        val steps = laid("7C 8D 5C JD 9H 2S KH").settled.landing(2, b).steps()
        val ended = steps.first { it.round == 2 }
        val anted = steps.single { it.said == Notice("Everyone antes 1") }

        assertEquals(mapOf(a to 19, b to 21), ended.chips)
        assertEquals(listOf(2, 0), listOf(anted.round, anted.dealer.index))
    }

    @Test
    fun theDiscardsAreShuffledIntoTheDeckWhenItRunsOut() {
        val bet = laid("5C JD", deck = 0).settled.saying(betting(1))
        val shuffled = checkNotNull(AceyDeucey.onward(bet))

        assertEquals(Notice("The discards are shuffled into the deck"), shuffled.said)
        assertEquals(listOf(50, 0), listOf(shuffled.table[deck].size, shuffled.table[discards].size))
        assertEquals(1, checkNotNull(AceyDeucey.onward(shuffled)).table[middle].size)
    }

    @Test
    fun theTurnSkipsWhoeverCannotBetAndTheDealPassesLeftAfterTheDealersTurn() {
        val skipped = laid("7C 8D 5C JD", players = 3, chips = listOf(19, 1, 19), pot = 3).settled

        assertEquals(cards("5C JD"), skipped.turnedUp)
        assertTrue(AceyDeucey.legalMoves(skipped, c).isNotEmpty())
        assertTrue(Fact("Out", seats = setOf(b)) in AceyDeucey.facts(skipped, a))

        val next = laid("7C 8D 2S 3D 5C JD").settled
        assertEquals(listOf(2, 0), listOf(next.round, next.dealer.index))
        assertTrue(AceyDeucey.legalMoves(next, b).isNotEmpty())
    }

    @Test
    fun whoeverCashesOutIsSkippedUntilTheyBuyBackInForAnAnte() {
        val left = laid("5C JD 2S KH 3C QD 7C JH 4C 9H", players = 3).settled.saying(cashOut).settled

        assertEquals(cards("2S KH"), left.turnedUp)
        assertEquals(listOf(buyIn), AceyDeucey.legalMoves(left, a))
        assertTrue(Fact("Cashed out", seats = setOf(a)) in AceyDeucey.facts(left, b))
        assertEquals("nobody waits for them", setOf(b), AceyDeucey.matchFrom(left, players = 3).toAct)

        val nextRound = left.saying(pass, b).settled.saying(pass, c).settled
        assertEquals("the deal passes a by, and so does the turn", listOf(b, c), listOf(nextRound.dealer, nextRound.toPlay.first()))
        assertEquals(listOf(b), nextRound.saying(pass, c).settled.toPlay)

        val bought = left.saying(buyIn)
        assertEquals(listOf(18, 4), listOf(bought.chips[a], bought.pot))

        val back = bought.saying(pass, b).settled.saying(pass, c).settled
        assertEquals(listOf(a, b), listOf(back.dealer, back.toPlay.first()))
        assertEquals(listOf(c, a), back.saying(pass, b).settled.toPlay)

        val short = laid("5C JD 2S KH", players = 3, chips = listOf(2, 19, 19)).settled.saying(cashOut).settled
        assertEquals("too few chips to bet after an ante", emptyList<Move>(), AceyDeucey.legalMoves(short, a))
    }

    @Test
    fun onceFewerThanTwoPlayOnThePotIsSplitWithThoseWhoLeftTooAndTheMostChipsWin() {
        val one = laid("5C JD 2S KH", players = 3, chips = listOf(19, 19, 17), pot = 10).settled.saying(cashOut).settled
        assertNull(AceyDeucey.outcome(one))

        val steps = one.saying(cashOut, b).steps()
        val split = steps.first { it.said == Notice("The pot is split: 3 each, 1 left in it") }
        assertNull(AceyDeucey.outcome(split))

        val over = steps.last()

        // The odd chip stays in the pot, so it puts nobody ahead
        assertEquals(mapOf(a to 22, b to 22, c to 20), over.chips)
        assertEquals(listOf(1, 1), listOf(over.pot, over.round))
        assertEquals(outcomeOf(listOf(setOf(a, b), setOf(c))), AceyDeucey.outcome(over))
    }

    @Test
    fun theGameEndsWithTheLastButOneWhoCanBetThoughTheSplitGivesThemEnoughToBet() {
        val over = laid("5C JD JS", chips = listOf(4, 19), pot = 10).settled.landing(2).settled

        assertEquals(mapOf(a to 7, b to 26), over.chips)
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a))), AceyDeucey.outcome(over))
    }

    @Test
    fun theStatsTellOfTheBiggestWinThePostsHitAndTheBiggestPot() {
        val told = AceyDeucey.results(laid("5C JD 9H 4C KD KS 2S KH"), players = 2, a to betThePot, b to betThePot, b to cashOut)

        assertEquals(listOf(2, null), told.line("Biggest win"))
        assertEquals(listOf(0, 1), told.line("Posts hit"))
        assertEquals(listOf(2, 6), told.line("Biggest pot faced"))
    }
}
