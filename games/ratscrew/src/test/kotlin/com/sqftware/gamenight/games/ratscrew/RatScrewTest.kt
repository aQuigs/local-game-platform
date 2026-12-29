package com.sqftware.gamenight.games.ratscrew

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.SlapGame
import com.sqftware.gamenight.cards.SlapGameTests
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RatScrewContractTest : CardGameContract<RatScrewState>(RatScrew) {
    /** Nobody here is clocked. */
    override val statsBeyondRandomPlay = setOf("Fastest slap")
}

class RatScrewTest : SlapGameTests<RatScrewState>(RatScrew) {
    private fun game(vararg decks: String, pile: String = "", rules: Rules = Rules.DEFAULT) =
        RatScrewState(SlapGame.deal(decks.map(::cards), cards(pile)), rules)

    private fun RatScrewState.assertWonBy(seat: Seat) {
        assertNull(slaps.turn)
        assertEquals(seat, challenge?.by)
        assertEquals(Notice("wins the pile", seat), RatScrew.notice(this, a))
    }

    private fun assertTaken(pile: String, taken: Boolean, rules: Rules = Rules.DEFAULT) {
        val turned = game("2C 3C", "4C 5C", pile = pile, rules = rules)
        val slapped = turned.slapping(b)

        assertEquals("seats race only for a pile that may be slapped", taken, RatScrew.isContested(turned))
        slapped.assertPile(if (taken) "" else "5C $pile")
        assertEquals(if (taken) b else a, slapped.slaps.turn)
    }

    @Test
    fun numberCardsPassTheTurnOn() {
        val turned = game("2C 3C", "4C 6C", "8C 10C").flipping(a).flipping(b)

        turned.assertPile("3C 6C")
        assertEquals(c, turned.slaps.turn)
        assertEquals(setOf(c), turned.waitingOn())
    }

    @Test
    fun aFaceCardOrAceGivesTheNextSeatItsChances() {
        for ((card, chances) in listOf("JC" to 1, "QC" to 2, "KC" to 3, "AC" to 4)) {
            val challenged = game("2C $card", "3C 4D 6C 8C 10C", "5C").flipping(a)
            assertEquals(Challenge(a, chances), challenged.challenge)
            assertEquals(listOf(Fact("Chances", "$chances", setOf(b))), RatScrew.facts(challenged, c).filter { it.label != "Slap" })

            val failed = (1..chances).fold(challenged) { state, _ -> state.flipping(b) }

            failed.assertWonBy(a)
            assertEquals("the pile is its to take", setOf(a), failed.waitingOn())
            assertEquals(listOf(slap(b)), RatScrew.legalMoves(failed, b))
        }
    }

    @Test
    fun theChallengerTakesThePileUnderItsDeckAndTurnsNext() {
        val taken = game("2C JC", "3C 4D", "5C").flipping(a).flipping(b).slapping(a)

        taken.assertDeck("4D JC 2C", a)
        taken.assertPile("")
        assertEquals(a, taken.slaps.turn)
        assertNull(taken.challenge)
        assertEquals(Notice("takes the pile", a), RatScrew.notice(taken, b))
    }

    @Test
    fun aPileThatIsWonIsSaidToBeItsWinnersEvenAfterAWrongSlap() {
        val won = game("2C JC", "3C 4D 6D", "5C 7C").flipping(a).flipping(b)
        assertEquals(listOf("Touch the pile", "", ""), listOf(a, b, c).map { RatScrew.view(won, it).ask })

        val slapped = won.slapping(c)
        assertEquals(Notice("slaps {0}'s pile!", c), RatScrew.notice(slapped, b))
        assertEquals("", RatScrew.view(slapped.slapping(a), a).ask)
    }

    @Test
    fun onlyASlapIsTimedAndNotTakingAPileThatWasWon() {
        val taken = game("2C JC", "3C 4D", "5C").flipping(a).flipping(b).slapping(a)
        assertEquals(setOf("–"), RatScrew.facts(RatScrew.clocked(taken, a, 420.milliseconds), b).map { it.value }.toSet())
    }

    @Test
    fun aFaceCardTurnedInTimeChallengesTheSeatAfter() {
        val answered = game("2C KC", "3C QC 4C", "5C 6C").flipping(a).flipping(b).flipping(b)

        assertEquals(Challenge(b, 2), answered.challenge)
        assertEquals(c, answered.slaps.turn)
    }

    @Test
    fun aSeatThatRunsOutOfCardsLosesTheChallenge() {
        game("2C KC", "4C", "5C 6C").flipping(a).flipping(b).assertWonBy(a)
        game("2C KC", "4C", "5C 6C", pile = "9C").flipping(a).slapping(b).assertWonBy(a)
    }

    @Test
    fun aChallengeNobodyElseHasACardToAnswerIsWon() {
        game("2C KC", "").flipping(a).assertWonBy(a)
        game("KC", "").flipping(a).assertWonBy(a)
    }

    @Test
    fun aDoubleOrASandwichMayBeSlapped() {
        assertTaken("8C 9C 9D", taken = true)
        assertTaken("9C 9D", taken = true)
        assertTaken("2C 9C 8C 9D", taken = true)
        assertTaken("9C", taken = false)
        assertTaken("9C 8C", taken = false)
        assertTaken("9C 9D 8C", taken = false)
        assertTaken("9C 8C 7C 9D", taken = false)
    }

    @Test
    fun withoutSandwichesOnlyADoubleMayBeSlapped() {
        val plain = Rules.DEFAULT.with(RatScrew.sandwiches, false)

        assertTaken("9C 8C 9D", taken = false, plain)
        assertTaken("8C 9C 9D", taken = true, plain)
    }

    @Test
    fun aSlapTakesThePileFromAChallengeEvenOneAlreadyWon() {
        val challenged = game("2C KC", "3C 4C KD", "5C 6C").flipping(a).flipping(b).slapping(a)
        assertNull(challenged.challenge)
        assertEquals(a, challenged.slaps.turn)

        val won = game("2C JC", "3C 4C", "5C 6C", pile = "4D").flipping(a).flipping(b)
        won.assertWonBy(a)
        won.slapping(c).assertDeck("4C JC 4D 5C 6C", c)
    }

    @Test
    fun aWrongSlapDuringAChallengeCostsACardAndLeavesTheChallengeStanding() {
        val challenged = game("2C KC", "3C 4C", "5C 6C").flipping(a)

        for (seat in listOf(a, b, c)) {
            val slapped = challenged.slapping(seat)

            assertEquals(challenged.challenge, slapped.challenge)
            assertEquals(b, slapped.slaps.turn)
            assertEquals(2, slapped.slaps.pile.size)
        }
        assertEquals(Notice("slaps wrong and loses a card", c), RatScrew.notice(challenged.slapping(c), a))
    }

    @Test
    fun aChallengerWhoGoesOutChallengesNobody() {
        val slapped = game("KC", "3C 4C", "5C 6C").flipping(a).slapping(a)

        assertEquals(listOf(setOf(a)), slapped.slaps.contenders.out)
        assertNull(slapped.challenge)
        assertEquals(c, slapped.flipping(b).slaps.turn)
    }

    @Test
    fun aSeatWithNoCardsStaysInWhoeverTakesThePile() {
        val taken = game("2C 3C", "", "6C 7C", pile = "9C 9D").slapping(c)
        assertEquals(setOf(a, b, c), taken.slaps.contenders.stillIn)

        val back = game("2C 3C", "", "6C 7C", pile = "9C 9D").slapping(b)
        back.assertDeck("9D 9C", b)
    }

    @Test
    fun amongMoreThanItIsMeantForASeatWithNoCardsIsOutOnceAPileIsTaken() {
        fun taken(players: Int) = game("2C 3C", "", *Array(players - 2) { "6C 7C" }, pile = "9C 9D").slapping(c)

        assertEquals(seats(10).toSet(), taken(10).slaps.contenders.stillIn)
        assertEquals(seats(11).toSet() - b, taken(11).slaps.contenders.stillIn)
    }

    @Test
    fun theSeatThatTakesEveryCardWins() {
        val over = game("2C KC", "", "").flipping(a).slapping(a)

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b, c))), RatScrew.outcome(over))
        assertEquals(Notice("wins the game", a), RatScrew.notice(over, b))
        assertEquals(emptyList<Move>(), RatScrew.legalMoves(over, a))
    }

    @Test
    fun theLastCardTurnedIsThereToSlapIfItMayBeAndOtherwiseWinsItsSeatEveryCard() {
        val double = game("9D", "", pile = "8C 9C").flipping(a)
        assertNull(double.slaps.turn)
        double.slapping(b).assertDeck("9D 9C 8C", b)

        for (spent in listOf(game("3C", "", pile = "8C 9C").flipping(a), game("3C", "", pile = "8C 9C").slapping(a))) {
            spent.assertPile("")
            assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), RatScrew.outcome(spent))
        }
    }

    @Test
    fun eachOfTheHouseSlapsCountsOnlyAtATableThatPlaysIt() {
        val slaps = mapOf(
            RatScrew.marriages to listOf("2D KH QS", "2D QS KH"),
            RatScrew.tens to listOf("2D 4H 6S", "2D 9H AS"),
            RatScrew.runs to listOf("9D 4H 5S 6C", "9D 3H 2S AC"),
        )

        for ((option, piles) in slaps) {
            for (pile in piles) {
                assertTaken(pile, taken = false)
                assertTaken(pile, taken = true, Rules.DEFAULT.with(option, true))
            }
        }
    }

    @Test
    fun houseSlapsTakeEveryCardTheyNeed() {
        val all = listOf(RatScrew.marriages, RatScrew.tens, RatScrew.runs).fold(Rules.DEFAULT) { rules, option -> rules.with(option, true) }

        for (pile in listOf("7H", "10H", "5H 6S", "QS AS KH", "4H 6S 5C", "QH KS AC 3D")) {
            assertTaken(pile, taken = false, all)
        }
    }

    @Test
    fun aWrongSlapCostsAsManyCardsAsTheTableSaysAndNoMoreThanASeatHas() {
        fun slapped(deck: String) = RatScrewState(SlapGame.deal(listOf("2C 3C", deck).map(::cards), cards("8D"), penalty = 2), Rules.DEFAULT).slapping(b)

        slapped("4C 5C 6C").assertPile("5C 6C 8D")
        assertEquals(Notice("slaps wrong and loses 2 cards", b), RatScrew.notice(slapped("4C 5C 6C"), a))
        assertEquals(Notice("slaps wrong and loses a card", b), RatScrew.notice(slapped("4C"), a))
        assertEquals(3, RatScrew.start(2, Rules.DEFAULT.with(RatScrew.penalty, 3), seed = 1).slaps.penalty)
    }

    @Test
    fun aPileWonByAChallengeIsNoSlapAndOneWithNothingToSlapIsAWrongOne() {
        val told = RatScrew.results(game("2C KC", "", "", pile = "4C"), players = 3, a to flip(a), c to slap(c), a to slap(a))

        assertEquals(listOf(1, 0, 0), told.line("Challenges won"))
        assertNull(told.line("Slaps won"))
        assertEquals(listOf(0, 0, 1), told.line("Wrong slaps"))
        assertEquals(listOf(2, null, null), told.line("Most won at once"))
    }
}
