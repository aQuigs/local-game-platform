package com.sqftware.gamenight.games.puppyracers

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.Yard
import com.sqftware.gamenight.table.Yard.Companion.GATE
import com.sqftware.gamenight.table.Yard.Companion.STEPS
import com.sqftware.gamenight.table.Yard.Companion.TRACK
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PuppyRacersTest : GameContract<RacersState>(PuppyRacers) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun go(seed: Long = 1) = generateSequence(PuppyRacers.start(2, Rules.DEFAULT, seed), PuppyRacers::onward).last()

    /** Pressed so many [times], two ticks apart, as fast as someone mashes. */
    private fun RacersState.pressed(seat: Seat, times: Int, isHard: Boolean = true) = (1..times).fold(this) { state, _ ->
        PuppyRacers.making(state, seat, PuppyRacers.press.copy(isHard = isHard)).let(PuppyRacers::timeUp).let(PuppyRacers::timeUp)
    }

    private fun RacersState.ticked(times: Int) = (1..times).fold(this) { state, _ -> PuppyRacers.timeUp(state) }

    /** With Ann's puppy turned at the bowl and the balls at rest [at] these places. */
    private fun turnedWith(vararg at: Vector) =
        go().copy(racers = listOf(Yard.Racer(step = STEPS, isComingBack = true, presses = STEPS), Yard.Racer()), balls = at.map { Ball(Marble(it, Vector.NONE)) })

    private val inFrontOfAnn = Vector(-TRACK, 32.5)
    private val bobsLobe = listOf(Vector(TRACK, 32.5), Vector(TRACK, 36.3))

    @Test
    fun theBallsRollDownIntoTheBowlThroughTheCountAndTheRaceStartsOnThree() {
        val counting = generateSequence(PuppyRacers.start(2, Rules.DEFAULT, seed = 1), PuppyRacers::onward).toList()
        val started = counting.last()

        assertEquals(listOf("One", "Two", "THREE!"), counting.map { PuppyRacers.view(it, ann).notice?.text }.distinct())
        assertTrue(started.balls.all { it.isInBowl && it.marble.at.y < 36 })
        assertTrue(started.ticked(30).balls.all { it.isStill })
        assertEquals(1, started.pressed(ann, 1).racers.first().presses)
        assertNull(PuppyRacers.view(started.pressed(ann, 3), ann).notice)
    }

    @Test
    fun eachPressStepsAPuppyUpItsTrackAndBackAndItTurnsAroundAtEachEnd() {
        val racer = { presses: Int -> go().pressed(ann, presses).racers.first() }

        assertEquals(listOf(1, STEPS - 1, STEPS, STEPS - 1, 0, 1), listOf(1, STEPS - 1, STEPS, STEPS + 1, 2 * STEPS, 2 * STEPS + 1).map { racer(it).step })
        assertEquals(listOf(false, true, true, false), listOf(STEPS - 1, STEPS, 2 * STEPS - 1, 2 * STEPS).map { racer(it).isComingBack })
    }

    @Test
    fun aPuppyTurnsAtAnEndOnlyOnAHardPress() {
        val there = go().pressed(ann, STEPS - 1).pressed(ann, 3, isHard = false)
        val turned = there.pressed(ann, 1)
        val back = turned.pressed(ann, STEPS - 1).pressed(ann, 2, isHard = false)

        assertEquals(STEPS to false, there.racers.first().run { step to isComingBack })
        assertEquals(STEPS to true, turned.racers.first().run { step to isComingBack })
        assertEquals(0 to true, back.racers.first().run { step to isComingBack })
        assertEquals(0 to false, back.pressed(ann, 1).racers.first().run { step to isComingBack })
    }

    @Test
    fun aBallThatHasRolledInFrontOfAPuppyIsPushedThroughItsGateAndRollsHome() {
        val back = turnedWith(inFrontOfAnn, *bobsLobe.toTypedArray()).pressed(ann, STEPS)

        assertEquals(listOf(true, false, false), back.balls.map { it.side == ann.index })
        assertEquals(1, back.home(ann))
        assertTrue(back.balls.first().marble.at.y < GATE)
    }

    @Test
    fun aPuppyWithNoBallInFrontOfItRunsAllTheWayBackForNothing() {
        val back = turnedWith(*bobsLobe.toTypedArray()).pressed(ann, STEPS)

        assertEquals(0 to false, back.racers.first().run { step to isComingBack })
        assertEquals(0, back.fetched(ann))
        assertTrue(back.balls.all { it.isInBowl && it.marble.at.x > 0 })
    }

    @Test
    fun aBallPushedOffTheMiddleOfAPuppysNoseRollsAsideRatherThanThroughTheGate() {
        val back = turnedWith(Vector(-TRACK + 2.4, 32.5)).pressed(ann, STEPS)

        assertEquals(0, back.fetched(ann))
    }

    @Test
    fun aPuppyGoingUpGlancesABallInItsWayAsideRatherThanCarryingItToTheRim() {
        val up = go().copy(balls = listOf(Ball(Marble(Vector(-TRACK + 0.3, 32.5), Vector.NONE)))).pressed(ann, STEPS - 1)

        assertTrue(up.balls.single().marble.at.y < up.racers.first().span.start)
    }

    /** A game from [seed] after the count, pressed by [whose] turn it is at each press, a tick after each, until someone wins. */
    private fun raced(seed: Long, whose: (presses: Int) -> Seat, each: (before: RacersState, seat: Seat, after: RacersState) -> Unit = { _, _, _ -> }): RacersState {
        var state = go(seed)
        var presses = 0
        while (PuppyRacers.outcome(state) == null) {
            val seat = whose(presses)
            val next = PuppyRacers.making(state, seat, PuppyRacers.press).let(PuppyRacers::timeUp)
            each(state, seat, next)
            state = next
            assertTrue("seed $seed has gone on for $presses presses", ++presses < 3_000)
        }

        return state
    }

    @Test
    fun mostButNotAllTripsBringABallAndTheCountDoesNotDecideTheGame() {
        var trips = 0
        var withABall = 0
        var wonByTheSideWithThree = 0

        for (seed in 1L..30L) {
            val three = if (go(seed).balls.count { it.marble.at.x < 0 } >= 3) ann else bob
            val fetched = IntArray(2)
            val won = raced(seed, whose = { Seat(it % 2) }) { before, seat, after ->
                if (before.racers[seat.index].isComingBack && !after.racers[seat.index].isComingBack) {
                    trips++
                    if (after.fetched(seat) > fetched[seat.index]) withABall++
                    fetched[seat.index] = after.fetched(seat)
                }
            }
            if (PuppyRacers.outcome(won) == wonBy(listOf(three))) wonByTheSideWithThree++
        }

        assertTrue("$withABall of $trips trips brought a ball", withABall.toDouble() / trips in 0.5..0.95)
        assertTrue("the side with three balls after the count won $wonByTheSideWithThree of 30", wonByTheSideWithThree < 24)
    }

    @Test
    fun theQuickerOfTwoPlayersMostlyWins() {
        val wins = (1L..30L).count { seed -> PuppyRacers.outcome(raced(seed, whose = { Seat(if (it % 4 < 3) 0 else 1) })) == wonBy(listOf(ann)) }

        assertTrue("Ann, pressing three times to Bob's one, won $wins of 30", wins > 20)
    }

    @Test
    fun aPlayerLeftAloneStillFetchesThreeInTheEndThoughTheBallsHaveRolledToTheOtherSide() {
        for (seed in 1L..12L) raced(seed, whose = { Seat(seed.toInt() % 2) })
    }

    @Test
    fun theFirstToFetchThreeWins() {
        val won = generateSequence(go()) { it.pressed(ann, 1) }.first { PuppyRacers.outcome(it) != null }

        assertEquals(3, won.home(ann))
        assertEquals(wonBy(listOf(ann)), PuppyRacers.outcome(won))
        assertEquals("fetches 3!" to ann, PuppyRacers.view(won, bob).notice?.run { text to seat })
    }
}
