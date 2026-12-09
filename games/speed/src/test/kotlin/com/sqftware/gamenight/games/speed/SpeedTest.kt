package com.sqftware.gamenight.games.speed

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.legalMoves
import com.sqftware.gamenight.cards.making
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.play
import com.sqftware.gamenight.cards.prompt
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedContractTest : CardGameContract<SpeedState>(Speed) {
    override fun pack(players: Int, rules: Rules) = pack(jokers = rules[Speed.jokers])
}

/** A seat's cards are written as its hand and then its deck, as in "2C 3C | 4C", and a middle pile with its reserve alike. */
class SpeedTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun game(first: String, second: String, left: String = "7H | 2D", right: String = "7S | 2S", rules: Rules = Rules.DEFAULT): SpeedState {
        val (hands, stocks) = listOf(first, second).map(::twoPiles).unzip()
        val (middle, reserves) = listOf(left, right).map(::twoPiles).unzip()

        return Speed.deal(hands, stocks, middle, reserves, rules)
    }

    private fun twoPiles(text: String): Pair<List<Card>, List<Card>> = cards(text.substringBefore("|").trim()) to cards(text.substringAfter("|", "").trim())

    private fun play(seat: Seat, position: Int, to: PileId) = CardMove.Play(Speed.hand(seat), listOf(position), to)

    private fun draw(seat: Seat) = CardMove.Flip(Speed.stock(seat), Speed.hand(seat))

    private fun SpeedState.making(seat: Seat, move: CardMove) = Speed.making(this, seat, move)

    private fun SpeedState.offered(seat: Seat) = Speed.legalMoves(this, seat)

    /** What [seat] is offered that does anything. */
    private fun SpeedState.useful(seat: Seat) = offered(seat).filter { Speed.play(this, seat, it) != this }

    private fun SpeedState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    @Test
    fun eachSeatIsDealtFiveAndADeckOfFifteenAndTheMiddleTheRest() {
        val dealt = Speed.start(players = 2, Rules.DEFAULT, seed = 1).table

        assertEquals(listOf(5, 5, 15, 15), listOf(Speed.hand(a), Speed.hand(b), Speed.stock(a), Speed.stock(b)).map { dealt[it].size })
        assertEquals(listOf(1, 1, 5, 5), listOf(Speed.left, Speed.right, Speed.leftReserve, Speed.rightReserve).map { dealt[it].size })
    }

    @Test
    fun aSeatSeesItsHandAndTheMiddleAndOnlyTheBacksOfTheRest() {
        val seen = Speed.view(game("2C | 3C", "4C | 5C"), a).piles.filter { pile -> pile.cards.any { it != null } }.map { it.id }

        assertEquals(setOf(Speed.hand(a), Speed.left, Speed.right), seen.toSet())
    }

    @Test
    fun aCardGoesOnEitherMiddlePileOneRankAboveOrBelowIt() {
        val state = game("5C 6C 7C 8C 9C", "KC", left = "7H | 2D", right = "8S | 2S")

        assertEquals(
            listOf(play(a, 1, Speed.left), play(a, 2, Speed.right), play(a, 3, Speed.left), play(a, 4, Speed.right)),
            state.useful(a),
        )

        val played = state.making(a, play(a, 3, Speed.left))

        played.assertPile("5C 6C 7C 9C", Speed.hand(a))
        played.assertPile("7H 8C", Speed.left)
    }

    @Test
    fun aPlayIsTimedFromTheCardItGoesOnWhateverIsPlayedOnTheOther() {
        val before = game("8C 2C", "KC 6C")
        val after = before.making(a, play(a, 0, Speed.left))

        assertEquals(Speed.prompt(before, b, play(b, 0, Speed.right)), Speed.prompt(after, b, play(b, 0, Speed.right)))
        assertEquals(card("8C"), Speed.prompt(after, b, play(b, 0, Speed.left)))
    }

    @Test
    fun anAceIsNextToAKingAndATwo() {
        assertEquals(listOf(play(a, 0, Speed.left), play(a, 2, Speed.left)), game("KC AC 2C", "7C", left = "AH | 2D").useful(a))
    }

    @Test
    fun bothSeatsActAtOnceAndEachMayDrawUpToFive() {
        val state = game("8C 9C 10C JC | 2C 3C", "6C | 4C")
        assertEquals(listOf(play(a, 0, Speed.left), play(a, 0, Speed.right), draw(a)), state.useful(a))
        assertEquals(listOf(play(b, 0, Speed.left), play(b, 0, Speed.right), draw(b)), state.useful(b))

        val drawn = state.making(a, draw(a))

        drawn.assertPile("8C 9C 10C JC 3C", Speed.hand(a))
        assertTrue(draw(a) !in drawn.offered(a))
    }

    @Test
    fun onceNeitherCanPlayOrDrawBothAskAndANewCardIsTurnedOntoEachMiddlePile() {
        val stuck = game("2C", "3C", left = "7H | 4D 5D", right = "7S | 4S 5S")
        assertEquals(listOf(listOf(Speed.ask), listOf(Speed.ask)), listOf(stuck.offered(a), stuck.offered(b)))
        assertEquals(Notice("Nobody can play"), Speed.notice(stuck, a))

        val asked = stuck.making(b, Speed.ask)
        asked.assertPile("7H", Speed.left)
        assertEquals(emptyList<CardMove>(), asked.offered(b))

        val turned = asked.making(a, Speed.ask)
        turned.assertPile("7H 5D", Speed.left)
        turned.assertPile("7S 5S", Speed.right)
        turned.assertPile("4D", Speed.leftReserve)
        assertEquals(listOf(Speed.ask), turned.offered(b))
    }

    @Test
    fun aSeatThatCannotPlayWaitsWhileTheOtherCan() {
        val state = game("2C", "8C 9C")

        assertEquals(emptyList<CardMove>(), state.useful(a))
        assertTrue(Speed.ask !in state.offered(a))
        assertNull(Speed.notice(state, a))
    }

    @Test
    fun whatOneSeatPlaysChangesNothingTheOtherIsOfferedSoThatAPlayOnItsWayStillCounts() {
        val state = game("8C 3C", "6C KC", left = "7H | 2D", right = "7S | 2S")
        val covered = state.making(b, play(b, 0, Speed.left))

        assertEquals(state.offered(a), covered.offered(a))
        covered.making(a, play(a, 0, Speed.right)).assertPile("7S 8C", Speed.right)
        assertEquals(covered, covered.making(a, play(a, 0, Speed.left)))
    }

    @Test
    fun aReserveThatHasRunOutIsTheMiddlePileShuffled() {
        val turned = game("2C", "2H", left = "10H JH QH", right = "10S JS QS").making(a, Speed.ask).making(b, Speed.ask)

        assertEquals(listOf(1, 2, 1, 2), listOf(Speed.left, Speed.leftReserve, Speed.right, Speed.rightReserve).map { turned.table[it].size })
        assertEquals(cards("10H JH QH").toSet(), (turned.table[Speed.left] + turned.table[Speed.leftReserve]).toSet())
        assertEquals(cards("10S JS QS").toSet(), (turned.table[Speed.right] + turned.table[Speed.rightReserve]).toSet())
    }

    @Test
    fun theFirstSeatWithNoCardsInHandOrDeckWins() {
        assertNull(Speed.outcome(game("8C | 2C", "6C").making(a, play(a, 0, Speed.left))))

        val over = game("8C", "6C").making(b, play(b, 0, Speed.right))

        assertEquals(Outcome(listOf(setOf(b), setOf(a))), Speed.outcome(over))
        assertEquals(Notice("wins the game", b), Speed.notice(over, a))
        assertEquals(emptyList<CardMove>(), over.offered(a))
    }

    @Test
    fun theSameRankPlaysWhereTheTableSaysSo() {
        val state = game("7C 9C", "KC", rules = Rules.DEFAULT.with(Speed.sameRank, true))

        assertEquals(listOf(play(a, 0, Speed.left), play(a, 0, Speed.right)), state.useful(a))
    }

    @Test
    fun anAceMayBeKeptFromKings() {
        assertEquals(listOf(play(a, 2, Speed.left)), game("KC AC 2C", "7C", left = "AH | 2D", rules = Rules.DEFAULT.with(Speed.acesOnKings, false)).useful(a))
    }

    @Test
    fun aJokerGoesOnAnythingAndAnythingOnIt() {
        val state = game("*H 2C", "KC", left = "7H | 2D", right = "*S | 2S")

        assertEquals(listOf(play(a, 0, Speed.left), play(a, 0, Speed.right), play(a, 1, Speed.right)), state.useful(a))
    }
}
