package com.sqftware.gamenight.games.oldmaid

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OldMaidContractTest : CardGameContract<OldMaidState>(OldMaid) {
    override fun pack(players: Int, rules: Rules) = OldMaid.packFor(players, rules)

    override fun asOnTable(pile: PileView) = pile.holder?.let { pile.copy(id = OldMaid.hand(it), layout = PileLayout.SPREAD, place = PilePlace.AtSeat, isHandled = false) } ?: pile

    /** Or where the card lies would tell whoever is next to take one from there. */
    @Test
    fun noHandGainsACardAsItIsHandled() {
        for (playthrough in playthroughs()) playthrough.matches.zipWithNext { before, now ->
            for (seat in now.seats) {
                val (lay, lies) = listOf(before, now).map { it.snapshot(seat).view.handledBy(seat)?.pieces }

                if (lay != null && lies != null) assertEquals(playthrough.description, emptyList<Piece?>(), lies - lay.toSet())
            }
        }
    }

    @Test
    fun onlyTheSeatWhoseTurnItIsActsAndNoHandHoldsAPair() = everyMatch { match, told ->
        if (match.onward != null) return@everyMatch

        assertEquals(told, if (match.outcome == null) setOf(match.state.turn) else emptySet(), match.toAct)

        for (seat in match.seats) {
            val held = match.state.table[OldMaid.hand(seat)]
            assertEquals(told, held.distinctBy { it.rank to (match.state.rules[OldMaid.colors] && it.suit.isRed) }, held)
        }
    }

    @Test
    fun theLoserIsLeftWithAQueenOrTheJokerAndNothingElse() {
        for (playthrough in playthroughs()) {
            val end = playthrough.matches.last()
            // A crowd does not play to the end
            val loser = (end.outcome ?: continue).places.last().single()

            assertEquals(playthrough.description, listOf(if (playthrough.rules[OldMaid.joker]) Rank.JOKER else Rank.QUEEN), end.state.table[OldMaid.hand(loser)].map { it.rank })
        }
    }
}

class OldMaidTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** Where a seat takes any card. */
    private fun game(vararg hands: String, seed: Long = 0) = OldMaid.deal(hands.map(::cards), seed, Rules.DEFAULT.with(OldMaid.chooseOption, false))

    /** Once any pair has been laid. */
    private fun OldMaidState.taking(seat: Seat, from: Seat): OldMaidState {
        val take = Move.Flip(OldMaid.hand(from), OldMaid.hand(seat))
        assertEquals("what $seat may do", listOf(take), OldMaid.legalMoves(this, seat))

        return generateSequence(OldMaid.play(this, seat, take), OldMaid::onward).last()
    }

    private fun OldMaidState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun OldMaidState.assertTold(text: String, seat: Seat) = assertEquals(Notice(text, seat), OldMaid.notice(this, a))

    @Test
    fun everyPairInADealtHandIsLaidAndAThirdOfItsRankStays() {
        val laid = game("7C 7D 7H 2C", "9C 9D 9H 9S 3C")

        laid.assertPile("7C 7D 9C 9D 9H 9S", OldMaid.pairs)
        laid.assertPile("7H 2C", OldMaid.hand(a))
        laid.assertPile("3C", OldMaid.hand(b))
    }

    @Test
    fun aSeatTakesACardItsRulesPickFromTheSeatBeforeIt() {
        val dealt = game("2C 3C", "4C 5C", "6C 7C")
        val taken = dealt.taking(a, from = c)

        assertEquals(1, taken.table[OldMaid.hand(c)].size)
        assertEquals(3, taken.table[OldMaid.hand(a)].size)
        // Which card it was is its own business
        taken.assertTold("takes a card", a)
        assertEquals(b, taken.turn)

        val everyCardTaken = (1L..20L).map { game("2C 3C", "4C 5C", "6C 7C", seed = it).taking(a, from = c).table[OldMaid.hand(a)].last() }.toSet()
        assertEquals(cards("6C 7C").toSet(), everyCardTaken)
    }

    @Test
    fun aCardThatMakesAPairIsLaidWithItsPartner() {
        val paired = game("7C QD", "2C 3C", "7D").taking(a, from = c)

        paired.assertPile("7C 7D", OldMaid.pairs)
        paired.assertPile("QD", OldMaid.hand(a))
        paired.assertTold("lays two 7s", a)
    }

    @Test
    fun theCardThatMakesAPairIsSeenInTheHandFirst() {
        val taken = OldMaid.play(game("7C QD", "2C 3C", "7D"), a, Move.Flip(OldMaid.hand(c), OldMaid.hand(a)))

        taken.assertPile("7C QD 7D", OldMaid.hand(a))
    }

    @Test
    fun aSeatWithNoCardsIsNeitherTakenFromNorGivenATurn() {
        val dealt = game("7C QD", "2C 3C", "", "7D 2D", "9C 9D")

        assertEquals(listOf(setOf(c, Seat(4))), dealt.out)
        assertNull(OldMaid.notice(dealt, a))

        val round = dealt.taking(a, from = d).taking(b, from = a)
        assertEquals(d, round.turn)
        round.taking(d, from = b)
    }

    @Test
    fun aSeatThatGoesOutIsCheeredAndKeepsItsPlace() {
        val taken = OldMaid.play(game("7C QD", "2C 3C", "7D"), a, Move.Flip(OldMaid.hand(c), OldMaid.hand(a)))
        assertEquals(Notice("is out first!", c, Sound.CHEER), OldMaid.notice(taken, b))

        val paired = game("7C", "QD 2C", "3C", "7D").taking(a, from = d)
        assertEquals(Notice("is out second!", a, Sound.CHEER), OldMaid.notice(paired, b))

        // Two that the deal left with none share first place, so the next is third
        val next = OldMaid.play(game("7C QD", "2C 3C", "", "7D", ""), a, Move.Flip(OldMaid.hand(d), OldMaid.hand(a)))
        assertEquals(Notice("is out third!", d, Sound.CHEER), OldMaid.notice(next, a))
    }

    @Test
    fun theSeatLeftWithTheQueenLosesAndTheOthersArePlacedAsTheyWentOut() {
        // Seat a takes d's last card and pairs it with its own, so d is out first
        val over = game("7C", "QD", "", "7D").also { assertNull(OldMaid.outcome(it)) }.taking(a, from = d)

        assertEquals(outcomeOf(listOf(setOf(c), setOf(d), setOf(a), setOf(b))), OldMaid.outcome(over))
        seats(4).forEach { assertEquals(emptyList<Move>(), OldMaid.legalMoves(over, it)) }
        over.assertTold("is the Old Maid", b)
    }

    @Test
    fun pairsMayHaveToMatchInColor() {
        val laid = OldMaid.deal(listOf("7C 7D 7S", "9H 9D 9C 3C").map(::cards), rules = Rules.DEFAULT.with(OldMaid.colors, true))

        laid.assertPile("7C 7S 9H 9D", OldMaid.pairs)
        laid.assertPile("7D", OldMaid.hand(a))
        laid.assertPile("9C 3C", OldMaid.hand(b))
    }

    private fun take(at: Int, by: Seat) = Move.Play(OldMaid.offered, listOf(at), OldMaid.hand(by), word = "Take")

    @Test
    fun aSeatChoosesWhichCardToTakeUnlessTheRuleIsOtherwise() {
        val dealt = OldMaid.deal(listOf("2C 3C", "4C 5C", "6C 7C 8C").map(::cards))
        assertEquals((0..2).map { take(it, by = a) }, OldMaid.legalMoves(dealt, a))

        val held = dealt.table[OldMaid.hand(c)]
        for (at in held.indices) {
            assertTrue(held[at] in OldMaid.play(dealt, a, take(at, by = a)).table[OldMaid.hand(a)])
        }
    }

    @Test
    fun aHandToChooseFromIsHeldOutOnlyToTheSeatInTurnAndNeverShowsAFace() {
        val dealt = OldMaid.deal(listOf("2C 3C", "4C 5C", "6C 7C 8C").map(::cards))
        fun seen(by: Seat) = OldMaid.view(dealt, by).piles.associateBy { it.id }

        assertEquals(PilePlace.Owned(c) to listOf(null, null, null), seen(by = a).getValue(OldMaid.offered).run { place to pieces })
        assertTrue(OldMaid.hand(c) !in seen(by = a))
        assertTrue(listOf(b, c).none { OldMaid.offered in seen(by = it) })
    }

    @Test
    fun aCardThatWasChosenIsSeenToReachAHandBeforeThatIsShuffledForTheNextSeat() {
        val chosen = (1L..20).map { seed ->
            OldMaid.play(OldMaid.deal(listOf("2C 3C", "4C 5C", "6C").map(::cards), seed), a, take(0, by = a))
        }
        assertTrue(chosen.all { state -> OldMaid.view(state, b).piles.none { it.id == OldMaid.offered } })
        assertEquals(setOf(cards("2C 3C 6C")), chosen.map { it.table[OldMaid.hand(a)] }.toSet())

        val offered = chosen.map { checkNotNull(OldMaid.onward(it)) }
        assertEquals(setOf(b), offered.map { it.turn }.toSet())
        assertEquals(setOf(0, 1, 2), offered.map { it.table[OldMaid.hand(a)].indexOf(cards("6C").single()) }.toSet())
    }

    @Test
    fun whoeverHoldsOutTheHandHandlesItForAllToSeeUntilTheTurnPasses() {
        fun handledIn(state: OldMaidState) = listOf(a, b, c).map { seat -> OldMaid.view(state, seat).piles.filter { it.isHandled }.map { it.holder } }
        val dealt = OldMaid.deal(listOf("2C 3C", "4C 5C", "6C 7C 8C").map(::cards))
        val taken = OldMaid.play(dealt, a, take(0, by = a))

        for (state in listOf(dealt, taken)) assertEquals(List(3) { listOf(c) }, handledIn(state))
        assertEquals(List(3) { listOf(a) }, handledIn(checkNotNull(OldMaid.onward(taken))))
        assertEquals(List(3) { emptyList<Seat>() }, handledIn(game("2C 3C", "4C 5C", "6C 7C")))
    }

    @Test
    fun theOldMaidIsToldOfAsSheIsTakenAndPassedOn() {
        fun OldMaidState.take(card: String, by: Seat, from: Seat) = by to Move.Play(OldMaid.offered, listOf(table[OldMaid.hand(from)].indexOf(card(card))), OldMaid.hand(by), word = "Take")

        val start = OldMaid.deal(listOf(cards("2C"), cards("QD 2D")))
        val queen = start.take("QD", by = a, from = b)
        val two = OldMaid.making(start, a, queen.second).take("2C", by = b, from = a)
        val told = OldMaid.results(start, players = 2, queen, two)

        assertEquals(listOf(1, 0), told.line("Old Maid taken"))
        assertEquals(listOf(0, 1), told.line("Old Maid passed on"))
        assertEquals(listOf(0, 1), told.line("Pairs made"))
    }
}
