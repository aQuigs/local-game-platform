package com.sqftware.gamenight.games.gofish

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoFishContractTest : CardGameContract<GoFishState>(GoFish) {
    override fun pack(players: Int, rules: Rules) = pack(rules[GoFish.decks])

    @Test
    fun onlyTheSeatInTurnOrTheOneItAskedActsAndNoHandHoldsABook() = everyMatch { match, told ->
        if (match.onward != null) return@everyMatch

        assertEquals(told, if (match.outcome == null) setOf(match.state.ask?.of ?: match.state.turn) else emptySet(), match.toAct)

        for (seat in match.seats) {
            assertTrue(told, match.state.table[GoFish.hand(seat)].groupBy { it.rank }.values.none { it.size >= match.state.rules[GoFish.bookOption] })
        }
    }
}

class GoFishTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** The deck is written bottom first, so the last card written is fished first. */
    private fun game(vararg hands: String, deck: String = "") = GoFish.deal(hands.map(::cards), cards(deck))

    private fun GoFishState.making(seat: Seat, move: Move) = GoFish.making(this, seat, move)

    /** As it is once [other] has answered too, which it has one way to. */
    private fun GoFishState.asking(seat: Seat, other: Seat, with: String) = asks(seat, other, with).let { it.making(other, GoFish.legalMoves(it, other).single()) }

    private fun GoFishState.asks(seat: Seat, other: Seat, with: String) =
        making(seat, Move.Play(GoFish.hand(seat), listOf(table[GoFish.hand(seat)].indexOf(card(with))), GoFish.hand(other)))

    private fun fish(seat: Seat) = Move.Flip(GoFish.deck, GoFish.hand(seat))

    private fun GoFishState.fishing(seat: Seat): GoFishState {
        assertEquals(listOf(fish(seat)), GoFish.legalMoves(this, seat))

        return making(seat, fish(seat))
    }

    private fun GoFishState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun GoFishState.assertTold(text: String, seat: Seat?) = assertEquals(Notice(text, seat), GoFish.notice(this, a))

    @Test
    fun twoOrThreePlayersAreDealtSevenCardsAndMoreAreDealtFive() {
        for ((players, each) in mapOf(2 to 7, 3 to 7, 4 to 5, 10 to 5, 16 to 5)) {
            val table = Match.start(GoFish, players, Rules.DEFAULT, seed = 1).state.table

            seats(players).forEach { assertEquals(each, table[GoFish.hand(it)].size + table[GoFish.books(it)].size) }
            assertEquals(mapOf(10 to 104, 16 to 156).getOrDefault(players, 52) - players * each, table[GoFish.deck].size)
        }
    }

    @Test
    fun aSeatAsksWithAnyOfItsCardsAnyOtherSeatThatHoldsSome() {
        val asks = GoFish.legalMoves(game("7C KC", "9C", "", "2C", deck = "3C"), a)

        assertEquals(listOf(b, Seat(3)).flatMap { other -> listOf(0, 1).map { Move.Play(GoFish.hand(a), listOf(it), GoFish.hand(other)) } }, asks)
    }

    @Test
    fun theSeatInTurnIsToldWhatToPick() {
        fun GoFishState.asked() = seats(players).map { GoFish.view(this, it).ask }

        assertEquals(listOf("Pick a rank and a player", "", ""), game("7C KC", "9C", "2C", deck = "3C").asked())
        assertEquals(listOf("Pick a rank to ask for", ""), game("7C KC", "9C", deck = "3C").asked())
        assertEquals(listOf("", ""), game("7C KC", "9C", deck = "3C").asks(a, b, with = "7C").asked())
        assertEquals(listOf("", ""), game("7C KC", "9C", deck = "3C").asking(a, b, with = "7C").asked())
    }

    @Test
    fun anAskWaitsForTheSeatAskedToAnswer() {
        val game = game("7C KC", "9C 7D 7H", "QC", deck = "3C")

        for ((other, answer) in mapOf(b to "Give two 7s", c to "Go fish")) {
            val asked = game.asks(a, other, with = "7C")

            assertEquals(game.table, asked.table)
            asked.assertTold("asks {${other.index}} for 7s", a)
            assertEquals(mapOf(other to listOf(Move.Say(answer))), seats(3).associateWith { GoFish.legalMoves(asked, it) }.filterValues { it.isNotEmpty() })
        }
    }

    @Test
    fun aSeatGetsEveryCardOfTheRankItAskedForAndGoesAgain() {
        val got = game("7C KC", "9C 7D 7H", deck = "3C").asking(a, b, with = "7C")

        got.assertPile("7C KC 7D 7H", GoFish.hand(a))
        got.assertPile("9C", GoFish.hand(b))
        got.assertTold("gives up two 7s", b)
        assertEquals(a, got.turn)
    }

    @Test
    fun aSeatToldToGoFishDrawsAndItsTurnIsOver() {
        val refused = game("7C KC", "9C", deck = "3C KD").asking(a, b, with = "7C")

        refused.assertTold("has no 7s: go fish!", b)
        assertEquals(emptyList<Move>(), GoFish.legalMoves(refused, b))

        val fished = refused.fishing(a)

        fished.assertPile("7C KC KD", GoFish.hand(a))
        // What it drew is its own business
        fished.assertTold("goes fishing for 7s", a)
        assertEquals(b, fished.turn)
    }

    @Test
    fun aSeatThatFishesTheRankItAskedForGoesAgain() {
        val fished = game("7C KC", "9C", deck = "3C 7D").asking(a, b, with = "7C").fishing(a)

        fished.assertTold("fishes a 7", a)
        assertEquals(a, fished.turn)
        assertTrue(GoFish.legalMoves(fished, a).all { it is Move.Play })
    }

    @Test
    fun withNoDeckThereIsNothingToFishForAndTheTurnPasses() {
        val refused = game("7C KC", "9C").asking(a, b, with = "7C")

        refused.assertTold("has no 7s for {0}", b)
        assertEquals(b, refused.turn)
    }

    @Test
    fun fourOfARankAreLaidAsABookHoweverTheyCome() {
        val dealt = game("7C 7D KC 7H 7S", "9C", deck = "3C")
        dealt.assertPile("7C 7D 7H 7S", GoFish.books(a))
        dealt.assertPile("KC", GoFish.hand(a))

        val asked = game("7C 7D KC", "9C 7H 7S", deck = "3C").asking(a, b, with = "7C")
        asked.assertPile("7C 7D 7H 7S", GoFish.books(a))
        asked.assertTold("lays a book: four 7s", a)
        assertEquals(listOf(Fact("Books", "1", setOf(a)), Fact("Books", "0", setOf(b))), GoFish.facts(asked, b))

        val fished = game("7C 7D 7H KC", "9C", deck = "3C 7S").asking(a, b, with = "KC").fishing(a)
        fished.assertPile("7C 7D 7H 7S", GoFish.books(a))
        fished.assertTold("lays a book: four 7s", a)
        assertEquals(b, fished.turn)
    }

    @Test
    fun theCardsThatMakeABookAreSeenInTheHandFirst() {
        val got = GoFish.play(game("7C 7D KC", "9C 7H 7S", deck = "3C").asks(a, b, with = "7C"), b, Move.Say("Give two 7s"))

        got.assertPile("7C 7D KC 7H 7S", GoFish.hand(a))
        got.assertTold("gives up two 7s", b)
    }

    @Test
    fun aSeatWithNoCardsDrawsOneWhenItsTurnComes() {
        val robbed = game("7C 9D", "7D", "2C", deck = "3C 4C").asking(a, b, with = "7C")
        robbed.assertPile("", GoFish.hand(b))

        val itsTurn = robbed.asking(a, c, with = "9D").fishing(a)
        itsTurn.assertPile("3C", GoFish.hand(b))
        assertEquals(b, itsTurn.turn)
    }

    @Test
    fun aSeatThatLaysItsLastCardsDrawsOneToGoOnWith() {
        val laid = game("7C 7D 7H", "7S 9C", deck = "3C 4C").asking(a, b, with = "7C")

        laid.assertPile("4C", GoFish.hand(a))
        assertEquals(a, laid.turn)
    }

    @Test
    fun aSeatWithNoCardsAndNoDeckIsPassedOver() {
        assertEquals(c, game("7C", "", "9C").asking(a, c, with = "7C").turn)
    }

    @Test
    fun aSeatWithNobodyToAskTakesACardFromTheDeckInstead() {
        val drawn = game("7C", "", deck = "3C 4C").fishing(a)

        drawn.assertPile("7C 4C", GoFish.hand(a))
        drawn.assertPile("3C", GoFish.hand(b))
        assertEquals(b, drawn.turn)
    }

    @Test
    fun theMostBooksWinOnceAllAreLaidAndSeatsWithAsManyTie() {
        val won = game("7C 7D 7H 2C 2D 2H 2S", "7S 3C 3D 3H 3S", "4C 4D 4H 4S")
        assertEquals(null, GoFish.outcome(won))

        val over = won.asking(a, b, with = "7C")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b, c))), GoFish.outcome(over))
        assertEquals(emptyList<Move>(), GoFish.legalMoves(over, a))
        over.assertTold("wins the game", a)

        game("2C 2D 2H 2S", "3C 3D 3H 3S").assertTold("It's a tie for first place", null)
    }

    @Test
    fun aBookMayBeAPair() {
        val pairs = Rules.DEFAULT.with(GoFish.bookOption, 2)
        val start = GoFish.deal(listOf("7C 7D 7H KC", "KD 9C").map(::cards), cards("3C"), pairs)

        start.assertPile("7C 7D", GoFish.books(a))
        start.assertPile("7H KC", GoFish.hand(a))

        val laid = start.asking(a, b, with = "KC")

        laid.assertTold("lays a book: two kings", a)
        assertEquals("2", GoFish.facts(laid, a).first().value)
    }

    @Test
    fun aSeatThatFishesWhatItAskedForMayHaveToStopThere() {
        val fished = GoFish.deal(listOf("7C KC", "9C").map(::cards), cards("3C 7D"), Rules.DEFAULT.with(GoFish.goAgain, false)).asking(a, b, with = "7C").fishing(a)

        assertEquals(b, fished.turn)
        fished.assertTold("goes fishing for 7s", a)
    }
}
