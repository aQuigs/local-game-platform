package com.sqftware.gamenight.games.oldmaid

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.legalMoves
import com.sqftware.gamenight.cards.play
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OldMaidContractTest : CardGameContract<OldMaidState>(OldMaid) {
    override fun pack(players: Int, rules: Rules) = OldMaid.packFor(rules)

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
            val loser = checkNotNull(end.outcome).places.last().single()

            assertEquals(playthrough.description, listOf(if (playthrough.rules[OldMaid.joker]) Rank.JOKER else Rank.QUEEN), end.state.table[OldMaid.hand(loser)].map { it.rank })
        }
    }
}

class OldMaidTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun game(vararg hands: String, seed: Long = 0) = OldMaid.deal(hands.map(::cards), seed)

    /** Once any pair has been laid. */
    private fun OldMaidState.taking(seat: Seat, from: Seat): OldMaidState {
        val take = CardMove.Flip(OldMaid.hand(from), OldMaid.hand(seat))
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
        val taken = OldMaid.play(game("7C QD", "2C 3C", "7D"), a, CardMove.Flip(OldMaid.hand(c), OldMaid.hand(a)))

        taken.assertPile("7C QD 7D", OldMaid.hand(a))
        taken.assertTold("takes a card", a)
    }

    @Test
    fun aSeatWithNoCardsIsNeitherTakenFromNorGivenATurn() {
        val dealt = game("7C QD", "2C 3C", "", "7D 2D", "9C 9D")

        assertEquals(listOf(setOf(c, Seat(4))), dealt.out)

        val round = dealt.taking(a, from = d).taking(b, from = a)
        assertEquals(d, round.turn)
        round.taking(d, from = b)
    }

    @Test
    fun theSeatLeftWithTheQueenLosesAndTheOthersArePlacedAsTheyWentOut() {
        // Seat a takes d's last card and pairs it with its own, so d is out first
        val over = game("7C", "QD", "", "7D").also { assertNull(OldMaid.outcome(it)) }.taking(a, from = d)

        assertEquals(Outcome(listOf(setOf(c), setOf(d), setOf(a), setOf(b))), OldMaid.outcome(over))
        seats(4).forEach { assertEquals(emptyList<CardMove>(), OldMaid.legalMoves(over, it)) }
        over.assertTold("is the Old Maid", b)
    }

    @Test
    fun pairsMayHaveToMatchInColor() {
        val laid = OldMaid.deal(listOf("7C 7D 7S", "9H 9D 9C 3C").map(::cards), rules = Rules.DEFAULT.with(OldMaid.colors, true))

        laid.assertPile("7C 7S 9H 9D", OldMaid.pairs)
        laid.assertPile("7D", OldMaid.hand(a))
        laid.assertPile("9C 3C", OldMaid.hand(b))
    }
}
