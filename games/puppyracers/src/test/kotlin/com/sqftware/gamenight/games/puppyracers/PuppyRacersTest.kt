package com.sqftware.gamenight.games.puppyracers

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.Yard.Companion.STEPS
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuppyRacersTest : GameContract<RacersState>(PuppyRacers) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val every = arrayOf(Dye.RED, Dye.ORANGE, Dye.YELLOW, Dye.BLUE, Dye.PURPLE)

    /** Back to its gate from the bowl. */
    private val toGate = STEPS - GATE

    private fun go(seed: Long = 1) = generateSequence(PuppyRacers.start(2, Rules.DEFAULT, seed), PuppyRacers::onward).last()

    private fun RacersState.pressed(seat: Seat, times: Int, isHard: Boolean = true) = (1..times).fold(this) { state, _ -> PuppyRacers.making(state, seat, PuppyRacers.press.copy(isHard = isHard)) }

    /** With the balls of these colors left in the bowl and the others home in turn on Ann's side and Bob's. */
    private fun yard(vararg left: Dye, seed: Long = 1): RacersState {
        val fetched = every.filter { it !in left }

        return go(seed).run { copy(yard = yard.copy(balls = yard.balls.map { ball -> fetched.indexOf(ball.dye).let { if (it < 0) ball else ball.copy(track = it % 2, home = it / 2) } })) }
    }

    @Test
    fun theRaceStartsOnThree() {
        val counting = generateSequence(PuppyRacers.start(2, Rules.DEFAULT, seed = 1), PuppyRacers::onward).toList()

        assertEquals(listOf("One", "Two", "THREE!"), counting.map { PuppyRacers.view(it, ann).notice?.text })
        assertEquals(1, go().pressed(ann, 1).yard.racers.first().presses)
        assertNull(PuppyRacers.view(go().pressed(ann, 3), ann).notice)
    }

    @Test
    fun eachPressStepsAPuppyUpItsTrackAndBackAndItTurnsAroundAtEachEnd() {
        val racer = { presses: Int -> go().pressed(ann, presses).yard.racers.first() }

        assertEquals(listOf(1, STEPS - 1, STEPS, STEPS - 1, 0, 1), listOf(1, STEPS - 1, STEPS, STEPS + 1, 2 * STEPS, 2 * STEPS + 1).map { racer(it).step })
        assertEquals(listOf(false, true, true, false), listOf(STEPS - 1, STEPS, 2 * STEPS - 1, 2 * STEPS).map { racer(it).isComingBack })
    }

    @Test
    fun aPuppyTurnsAtAnEndOnlyOnAHardPressAndFetchesNothingUntilItDoes() {
        val there = go().pressed(ann, STEPS - 1).pressed(ann, 3, isHard = false)
        val turned = there.pressed(ann, 1)
        val back = turned.pressed(ann, STEPS - 1).pressed(ann, 2, isHard = false)

        assertEquals(STEPS to false, there.yard.racers.first().run { step to isComingBack })
        assertEquals(every.size, there.bowl.size)
        assertEquals(STEPS to true, turned.yard.racers.first().run { step to isComingBack })
        assertEquals(0 to true, back.yard.racers.first().run { step to isComingBack })
        assertEquals(0 to false, back.pressed(ann, 1).yard.racers.first().run { step to isComingBack })
    }

    @Test
    fun aPuppyFindsABallInFrontOfItLessOftenAsFewerAreLeftAndTheNearestToItsTrack() {
        fun fetched(vararg left: Dye, seat: Seat = ann) = (1L..400L).map { yard(*left, seed = it).pressed(seat, STEPS).carried(seat) }

        val all = fetched(*every)
        assertEquals(0.92, all.count { it != null } / 400.0, 0.04)
        assertEquals(setOf(null, 0), all.toSet())
        assertEquals(setOf(null, 4), fetched(*every, seat = bob).toSet())
        assertEquals(0.4, fetched(Dye.BLUE).count { it != null } / 400.0, 0.08)
    }

    @Test
    fun aPuppyThatFindsNoBallRunsAllTheWayBackForAnotherTry() {
        val missed = (1L..50L).map { yard(Dye.BLUE, seed = it).pressed(ann, STEPS) }.first { it.carried(ann) == null }
        val again = missed.pressed(ann, STEPS)

        assertEquals(0 to false, again.yard.racers.first().run { step to isComingBack })
        assertEquals(missed.yard.balls, again.yard.balls)
    }

    @Test
    fun aBallPushedThroughTheGateRollsIntoItsSideYardUnlessItPopsOutBackIntoTheBowl() {
        val carrying = (1L..400L).map { yard(Dye.RED, Dye.BLUE, seed = it).pressed(ann, STEPS) }.filter { it.carried(ann) != null }
        val through = carrying.map { it.pressed(ann, toGate) }
        val home = through.filter { it.home(ann) == 3 }

        assertTrue(carrying.all { it.pressed(ann, toGate - 1).carried(ann) != null })
        assertEquals(0.85, home.size.toDouble() / through.size, 0.06)
        assertTrue(through.all { it.carried(ann) == null && (it.home(ann) == 3 || it.bowl.size == 2) })
        assertEquals(setOf(2), home.map { state -> state.yard.balls.first { it.dye == Dye.RED }.home }.toSet())
    }

    @Test
    fun theFirstToFetchThreeWins() {
        val won = generateSequence(go()) { it.pressed(ann, 1) }.first { PuppyRacers.outcome(it) != null }

        assertEquals(3, won.home(ann))
        assertEquals(wonBy(listOf(ann)), PuppyRacers.outcome(won))
        assertEquals("fetches 3!" to ann, PuppyRacers.view(won, bob).notice?.run { text to seat })
    }
}
