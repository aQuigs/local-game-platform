package com.sqftware.gamenight.platform

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CountdownContractTest : GameContract<Countdown.State, Int, Int>(Countdown)

/** The contract is only worth having if a broken game fails it. */
class GameContractTest {
    private open class Broken : Game<Countdown.State, Int, Int> by Countdown

    // Anonymous, because the test runner would take a named subclass of the contract for a test class of its own
    private fun contractFor(game: Game<Countdown.State, Int, Int>) = object : GameContract<Countdown.State, Int, Int>(game) {
        override val moveLimit = 200
    }

    @Test
    fun aGameThatNeverEndsFails() {
        val endless = object : Broken() {
            override fun play(state: Countdown.State, seat: Seat, move: Int) = state.copy(turn = Seat((seat.index + 1) % state.players))
        }

        assertThrows(AssertionError::class.java) { contractFor(endless).randomPlayEndsWithEverySeatPlacedOnceAndNoMovesLeft() }
    }

    @Test
    fun aGameThatStopsWithNobodyAbleToMoveFails() {
        val stuck = object : Broken() {
            override fun legalMoves(state: Countdown.State, seat: Seat) = emptyList<Int>()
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
    fun aGameThatChangesTheStateItWasGivenFails() {
        // Its state is the list of moves so far, which play adds to in place: seats take turns adding 1 until it holds 5
        val scribbler = object : Game<MutableList<Int>, Int, Int> {
            override val name = "Scribbler"
            override val players = 2..2
            override val options = emptyList<RuleOption<*>>()

            override fun howToPlay(rules: Rules) = listOf("Take turns adding 1.")

            override fun start(players: Int, rules: Rules, seed: Long) = mutableListOf<Int>()

            override fun legalMoves(state: MutableList<Int>, seat: Seat) =
                if (state.size < 5 && seat.index == state.size % 2) listOf(1) else emptyList()

            override fun play(state: MutableList<Int>, seat: Seat, move: Int) = state.apply { add(move) }

            override fun view(state: MutableList<Int>, seat: Seat) = state.size

            override fun outcome(state: MutableList<Int>) =
                if (state.size < 5) null else Outcome(listOf(setOf(Seat(0)), setOf(Seat(1))))
        }
        val contract = object : GameContract<MutableList<Int>, Int, Int>(scribbler) {}

        assertThrows(AssertionError::class.java) { contract.randomPlayEndsWithEverySeatPlacedOnceAndNoMovesLeft() }
    }

    @Test
    fun aGameIsPlayedWithTheMovesItsContractChooses() {
        // Always taking 1 makes a game last exactly as many moves as its count starts from
        val oneAtATime = object : GameContract<Countdown.State, Int, Int>(Countdown) {
            override fun choose(snapshot: Snapshot<Int, Int>, random: Random) = snapshot.moves.min()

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
    fun aGameThatDealsDifferentlyFromTheSameSeedFails() {
        var deals = 0
        val fickle = object : Broken() {
            override fun start(players: Int, rules: Rules, seed: Long) = Countdown.start(players, rules, seed + deals++)
        }

        assertThrows(AssertionError::class.java) { contractFor(fickle).theSameSeedAndMovesGiveTheSameGame() }
    }
}
