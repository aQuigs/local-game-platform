package com.sqftware.gamenight.games.quickhands

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickHandsTest : GameContract<QuickHandsState>(QuickHands) {
    private fun dealt(players: Int) = Match.start(QuickHands, players, Rules.DEFAULT, seed = 1)

    private fun started(players: Int) = dealt(players).settled()

    /** Once the count is down, or the next call has come. */
    private fun Match<QuickHandsState>.settled() = generateSequence(this) { it.onward }.last()

    private fun Match<QuickHandsState>.answer(seat: Int, isRight: Boolean = true, took: Duration = 100.milliseconds): Match<QuickHandsState> {
        val control = if (isRight) state.call else state.controls.first { it != state.call }

        return checkNotNull(play(Seat(seat), Move.Say(Skin.call(control)), version, took))
    }

    /** Whether each seat still in is [right], in turn. */
    private fun Match<QuickHandsState>.round(vararg right: Boolean) =
        state.standing.zip(right.toList()).fold(this) { match, (seat, isRight) -> match.answer(seat.index, isRight) }.settled()

    @Test
    fun nobodyCanMoveUntilTheCountIsDown() {
        assertTrue(dealt(2).able.isEmpty())
        assertNull(dealt(2).timer)
        assertEquals(seats(2).toSet(), started(2).able)
    }

    @Test
    fun theNextCallWaitsForEveryoneAndLeavesLessTime() {
        val first = started(2)
        val half = first.answer(0)

        assertNull(half.onward)
        assertEquals(first.timerSince, half.timerSince)

        val next = half.answer(1).settled()
        assertEquals(1, next.state.cleared)
        assertTrue(next.state.window < first.state.window)
    }

    @Test
    fun theLastOneStandingWins() {
        val match = started(3).round(true, true, false).round(false, true)

        assertEquals(Outcome(listOf(setOf(Seat(1)), setOf(Seat(0)), setOf(Seat(2)))), match.outcome)
    }

    @Test
    fun thoseWhoGoOutTogetherShareAPlace() =
        assertEquals(Outcome(listOf(setOf(Seat(0)), setOf(Seat(1), Seat(2)))), started(3).round(true, false, false).outcome)

    @Test
    fun theRightMoveMadeLateIsOut() {
        val first = started(2)
        val match = first.answer(0).answer(1, took = first.state.window + 1.milliseconds).settled()

        assertEquals(setOf(Seat(1)), match.state.outs.keys)
    }

    @Test
    fun whoeverDoesNothingInTimeIsOut() = assertEquals(setOf(Seat(1)), started(2).answer(0).timeUp().settled().state.outs.keys)

    @Test
    fun allWhoMissTheSameCallStayInAtTheSameSpeed() {
        val first = started(2)
        val match = first.round(false, false)

        assertNull(match.outcome)
        assertEquals(seats(2), match.state.standing)
        assertEquals(first.state.window, match.state.window)
    }

    @Test
    fun aTableLeftAloneEndsInASharedWin() =
        assertEquals(Outcome(listOf(seats(2).toSet())), generateSequence(started(2)) { it.timeUp().settled() }.first { it.outcome != null }.outcome)

    private val Match<QuickHandsState>.heard get() = snapshot(Seat(0)).view.notice?.sound

    @Test
    fun everyCallIsHeardOnceEvenWhereItIsTheSameAgain() {
        val first = started(2)
        val half = first.answer(0)

        assertNull(dealt(2).heard)
        assertEquals(first.state.call.call, first.heard)
        assertEquals(first.heard, half.heard)
        assertNull(half.answer(1).heard)
    }

    @Test
    fun aMissIsHeard() = assertEquals(Sound.MISSED, started(2).answer(0).answer(1, isRight = false).heard)

    @Test
    fun oneAlonePlaysUntilTheFirstMiss() {
        val match = started(1).round(true).round(true).round(false)

        assertEquals(Outcome(listOf(setOf(Seat(0)))), match.outcome)
        assertEquals(mapOf(Seat(0) to 2), match.state.outs)
    }
}
