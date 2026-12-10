package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Choice
import com.sqftware.gamenight.platform.Countdown
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.platform.takes
import com.sqftware.gamenight.platform.taking
import com.sqftware.gamenight.platform.then
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CountdownContractTest : TableGameContract<Countdown.State>(Countdown)

/** The contract is only worth having if a broken game fails it. */
class TableGameContractTest {
    private open class Broken : Game<Countdown.State> by Countdown

    // Anonymous, because the test runner would take a named subclass of the contract for a test class of its own
    private fun contractFor(game: Game<Countdown.State>) = object : TableGameContract<Countdown.State>(game) {
        override val moveLimit = 200
    }

    @Test
    fun aGameThatNeverEndsFails() {
        val endless = object : Broken() {
            override fun choices(state: Countdown.State, seat: Seat) = Countdown.choices(state, seat).map { it.move.then { state.copy(turn = Seat((seat.index + 1) % state.players)) } }
        }

        assertThrows(AssertionError::class.java) { contractFor(endless).randomPlayEndsWithEverySeatPlacedOnceAndNoMovesLeft() }
    }

    @Test
    fun aGameThatStopsWithNobodyAbleToMoveFails() {
        val stuck = object : Broken() {
            override fun choices(state: Countdown.State, seat: Seat) = emptyList<Choice<Countdown.State>>()
        }

        assertThrows(AssertionError::class.java) { contractFor(stuck).randomPlayEndsWithEverySeatPlacedOnceAndNoMovesLeft() }
    }

    @Test
    fun aGameThatWaitsOnNobodyOrOnASeatThatCannotMoveFails() {
        for (waits in listOf(emptySet(), setOf(Seat(0), Seat(1)))) {
            val idle = object : Broken() {
                override fun waitingOn(state: Countdown.State, able: Set<Seat>) = waits
            }

            assertThrows(AssertionError::class.java) { contractFor(idle).theGameWaitsOnSomebodyWhoCanMoveUntilItIsOver() }
        }
    }

    @Test
    fun aGameThatLeavesASeatUnplacedFails() {
        val forgetful = object : Broken() {
            override fun outcome(state: Countdown.State) = state.winner?.let { Outcome(listOf(setOf(it))) }
        }

        assertThrows(AssertionError::class.java) { contractFor(forgetful).randomPlayEndsWithEverySeatPlacedOnceAndNoMovesLeft() }
    }

    @Test
    fun aGameIsPlayedWithTheMovesItsContractChooses() {
        // Always taking 1 makes a game last exactly as many moves as its count starts from
        val oneAtATime = object : TableGameContract<Countdown.State>(Countdown) {
            override fun choose(snapshot: Snapshot, random: Random) = taking(snapshot.takes.min())

            fun lengths() = playthroughs().map { it.matches.last().version }.toSet()
        }

        assertEquals(Countdown.startOption.choices.toSet(), oneAtATime.lengths())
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
        for (nothing in listOf(emptyList(), listOf("Take 1 or 2.", " "))) {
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

        assertThrows(AssertionError::class.java) { contractFor(fickle).theSameSeedAndMovesGiveTheSameGame() }
    }
}
