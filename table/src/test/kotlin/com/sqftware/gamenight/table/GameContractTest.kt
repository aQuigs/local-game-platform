package com.sqftware.gamenight.table

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CountdownContractTest : GameContract<Countdown.State>(Countdown)

/** The contract is only worth having if a broken game fails it. */
class GameContractTest {
    private open class Broken : Game<Countdown.State> by Countdown

    // Anonymous, because the test runner would take a named subclass of the contract for a test class of its own
    private fun contractFor(game: Game<Countdown.State>) = object : GameContract<Countdown.State>(game) {
        override val moveLimit = 200
    }

    private fun assertFails(game: Game<Countdown.State>, check: GameContract<Countdown.State>.() -> MatchCheck<Countdown.State>) {
        assertThrows(AssertionError::class.java) { contractFor(game).run { everyMatch(check()) } }
        assertThrows(AssertionError::class.java) { contractFor(game).everyMatchHoldsToTheContract() }
    }

    @Test
    fun aGameThatNeverEndsFails() {
        val endless = object : Broken() {
            override fun choices(state: Countdown.State, seat: Seat) = Countdown.choices(state, seat).map { it.move.then { state.copy(turn = Seat((seat.index + 1) % state.players)) } }
        }

        assertFails(endless) { { _, _ -> } }
    }

    @Test
    fun aGameWhoseHowToPlayOpensWithItsDealFails() {
        val dealt = object : Broken() {
            override val inPlay = MidGame(after = 0)
        }

        assertThrows(AssertionError::class.java) { contractFor(dealt).howToPlayOpensWithTheGameUnderWay() }
    }

    @Test
    fun aGameThatStopsWithNobodyAbleToMoveFails() {
        val stuck = object : Broken() {
            override fun choices(state: Countdown.State, seat: Seat) = emptyList<Choice<Countdown.State>>()
        }

        assertFails(stuck) { { _, _ -> } }
    }

    @Test
    fun aGameThatLeavesItsBoardCoveredOrCoversItWithNothingFails() {
        fun covering(pieces: List<Piece?>, isCovered: (Countdown.State) -> Boolean) = object : Broken() {
            override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).let { shown ->
                if (isCovered(state)) shown.copy(piles = shown.piles + PileView(PileId("cover"), "", PileLayout.STACK, pieces, PilePlace.Cell(0, 0, Shade.CHOICE))) else shown
            }
        }

        assertFails(covering(listOf(null)) { it.winner != null }) { ::whatLiesOverABoardHidesNothingToTouchAndIsGoneAtTheEnd }
        assertFails(covering(emptyList()) { it.winner == null }) { ::whatLiesOverABoardHidesNothingToTouchAndIsGoneAtTheEnd }
    }

    @Test
    fun aGameThatWaitsOnNobodyOrOnASeatThatCannotMoveFails() {
        for (waits in listOf(emptySet(), setOf(Seat(0), Seat(1)))) {
            val idle = object : Broken() {
                override fun waitingOn(state: Countdown.State, able: Set<Seat>) = waits
            }

            assertFails(idle) { ::theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver }
        }
    }

    @Test
    fun onlyATimeThatNobodyIsShownMayRunForASeatThatCannotMove() {
        fun waiting(isShown: Boolean) = object : Game<Countdown.State> by Dwindling {
            override fun choices(state: Countdown.State, seat: Seat) = emptyList<Choice<Countdown.State>>()

            override fun waitingOn(state: Countdown.State, able: Set<Seat>) = if (outcome(state) == null) setOf(state.turn) else emptySet()

            override fun showsTimer(state: Countdown.State) = isShown
        }

        assertFails(waiting(isShown = true)) { ::theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver }
        contractFor(waiting(isShown = false)).run { everyMatch(::theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver) }
    }

    @Test
    fun aGameThatTellsANumberThatNeverComesToAnythingFails() {
        val boastful = object : Broken() {
            override val stats: Stats<Countdown.State> = Stats(count("Aces") { false })
        }

        assertThrows(AssertionError::class.java) { contractFor(boastful).everyMatchHoldsToTheContract() }
    }

    @Test
    fun aGameThatLeavesASeatUnplacedFails() {
        val forgetful = object : Broken() {
            override fun outcome(state: Countdown.State) = state.winner?.let { Outcome(listOf(setOf(it))) }
        }

        assertFails(forgetful) { ::theEndPlacesEverySeatOnceAndLeavesNoMoves }
    }

    @Test
    fun aGameIsPlayedWithTheMovesItsContractChooses() {
        // Always taking 1 makes a game last exactly as many moves as its count starts from
        val oneAtATime = object : GameContract<Countdown.State>(Countdown) {
            override fun choose(snapshot: Snapshot, random: Random) = taking(snapshot.takes.min())

            fun lengths() = playthroughs().map { it.matches.last().version }.toSet()
        }

        assertEquals(Countdown.startOption.choices.toSet(), oneAtATime.lengths())
    }

    @Test
    fun aPlayerWhoMakesNoMoveWaitsUntilTheTimeIsUp() {
        val patient = object : GameContract<Countdown.State>(Dwindling) {
            override fun choose(snapshot: Snapshot, random: Random) = null

            fun lengths() = playthroughs().map { it.matches.last().version }.toSet()
        }

        assertEquals(Countdown.startOption.choices.toSet(), patient.lengths())
    }

    @Test
    fun aGameWithTwoHouseRulesUnderOneKeyFails() {
        val doubled = object : Broken() {
            override val options = Countdown.options + RuleOption.Switch(Countdown.startOption.key, "Another", default = false)
        }

        assertThrows(AssertionError::class.java) { contractFor(doubled).everyHouseRuleHasAKeyOfItsOwn() }
    }

    @Test
    fun aGameThatDoesNotSayHowItIsPlayedFails() {
        for (nothing in listOf(paragraphs(), paragraphs("Take 1 or 2.", " "))) {
            val silent = object : Broken() {
                override fun howToPlay(rules: Rules) = nothing
            }

            assertThrows(AssertionError::class.java) { contractFor(silent).theGameSaysHowItIsPlayedUnderEachHouseRule() }
        }
    }

    @Test
    fun aGameThatSaysItIsPlayedTheSameWhateverTheHouseRulesFails() {
        val stubborn = object : Broken() {
            override fun howToPlay(rules: Rules) = Countdown.howToPlay(Rules.DEFAULT)
        }

        assertThrows(AssertionError::class.java) { contractFor(stubborn).theGameSaysHowItIsPlayedUnderEachHouseRule() }
    }

    @Test
    fun aGameThatIgnoresAHouseRuleFails() {
        val deaf = object : Broken() {
            override fun start(players: Int, rules: Rules, seed: Long) = Countdown.start(players, Rules.DEFAULT, seed)
        }

        assertThrows(AssertionError::class.java) { contractFor(deaf).everyChoiceOfAHouseRuleChangesWhatSeatsSeeOrMayDo() }
    }

    @Test
    fun aGameThatDealsDifferentlyFromTheSameSeedFails() {
        var deals = 0
        val fickle = object : Broken() {
            override fun start(players: Int, rules: Rules, seed: Long) = Countdown.start(players, rules, seed + deals++)
        }

        assertThrows(AssertionError::class.java) { contractFor(fickle).everyMatchHoldsToTheContract() }
    }
}
