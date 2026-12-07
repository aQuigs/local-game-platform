package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MatchTest {
    // Seed 0 gives seat 0 the first turn
    private val start = Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0)

    private fun Match<Countdown.State, Int, Int>.afterPlaying(seat: Int, move: Int) =
        (play(Seat(seat), move, version) as Played.Accepted).match

    @Test
    fun aSnapshotGivesASeatItsViewItsMovesAndWhoTheGameWaitsOn() {
        assertEquals(Snapshot(version = 0, view = 10, moves = listOf(1, 2), toAct = setOf(Seat(0)), outcome = null), start.snapshot(Seat(0)))
        assertEquals(emptyList<Int>(), start.snapshot(Seat(1)).moves)
    }

    @Test
    fun anAcceptedMoveGivesTheNextMatchAndLeavesThisOneAsItWas() {
        val next = start.afterPlaying(seat = 0, move = 2)

        assertEquals(Snapshot(version = 1, view = 8, moves = listOf(1, 2), toAct = setOf(Seat(1)), outcome = null), next.snapshot(Seat(1)))
        assertEquals(10, start.state.left)
    }

    @Test
    fun aMoveIsRefusedOutOfTurnOrWhenTheRulesDoNotAllowIt() {
        assertEquals(Played.Refused(Refusal.NOT_LEGAL), start.play(Seat(1), 1, start.version))
        assertEquals(Played.Refused(Refusal.NOT_LEGAL), start.play(Seat(0), 3, start.version))
    }

    @Test
    fun aMoveIsStaleOnceWhatItsSeatMayDoHasChangedSinceTheSnapshotItAnswers() {
        val twoMovesOn = start.afterPlaying(seat = 0, move = 1).afterPlaying(seat = 1, move = 1)

        // Seat 0 is offered the same moves as at the start, but its turn came round again in between
        assertEquals(Played.Refused(Refusal.STALE), twoMovesOn.play(Seat(0), 1, seen = 0))
        assertEquals(Played.Refused(Refusal.STALE), twoMovesOn.play(Seat(0), 1, seen = 3))
    }

    @Test
    fun seatsActingAtOnceDoNotMakeEachOtherStaleButASecondTapIs() {
        val everyoneToAct = Match.start(AllReady, players = 3, Rules.DEFAULT, seed = 0)

        val oneReady = (everyoneToAct.play(Seat(0), Unit, seen = 0) as Played.Accepted).match
        val twoReady = oneReady.play(Seat(1), Unit, seen = 0)

        assertEquals(setOf(Seat(2)), (twoReady as Played.Accepted).match.toAct)
        assertEquals(Played.Refused(Refusal.STALE), twoReady.match.play(Seat(1), Unit, seen = 0))
    }

    @Test
    fun aSeatsOwnMoveMakesItsEarlierSnapshotStaleEvenWhenItIsOfferedTheSameMovesAgain() {
        val counted = (Match.start(Tally, players = 2, Rules.DEFAULT, seed = 0).play(Seat(0), Unit, seen = 0) as Played.Accepted).match

        assertEquals(Played.Refused(Refusal.STALE), counted.play(Seat(0), Unit, seen = 0))
        assertEquals(2, (counted.play(Seat(0), Unit, seen = 1) as Played.Accepted).match.state)
        // The other seat has not moved and is offered what it was, so its first snapshot still stands
        assertEquals(2, (counted.play(Seat(1), Unit, seen = 0) as Played.Accepted).match.state)
    }

    /** Any seat may add one at any time, so a seat is offered the same move before and after making it. */
    private object Tally : Game<Int, Unit, Int> {
        override val name = "Tally"
        override val players = 2..2
        override val options = emptyList<RuleOption<*>>()

        override fun start(players: Int, rules: Rules, seed: Long) = 0

        override fun legalMoves(state: Int, seat: Seat) = listOf(Unit)

        override fun play(state: Int, seat: Seat, move: Unit) = state + 1

        override fun view(state: Int, seat: Seat) = state

        override fun outcome(state: Int): Outcome? = null
    }

    /** Every seat acts at once: each says it is ready, in any order, and the game ends when all have. */
    private object AllReady : Game<Set<Seat>, Unit, Int> {
        override val name = "All ready"
        override val players = 2..3
        override val options = emptyList<RuleOption<*>>()

        override fun start(players: Int, rules: Rules, seed: Long) = emptySet<Seat>()

        override fun legalMoves(state: Set<Seat>, seat: Seat) = if (seat in state) emptyList() else listOf(Unit)

        override fun play(state: Set<Seat>, seat: Seat, move: Unit) = state + seat

        override fun view(state: Set<Seat>, seat: Seat) = state.size

        override fun outcome(state: Set<Seat>): Outcome? = null
    }

    @Test
    fun theOutcomeAppearsWhenTheGameEndsAndNobodyMayMoveAfter() {
        val rules = Rules.DEFAULT.with(Countdown.startOption, 5)
        val oneLeft = Match.start(Countdown, players = 2, rules, seed = 0).afterPlaying(0, 2).afterPlaying(1, 2)
        assertNull(oneLeft.outcome)

        val over = oneLeft.afterPlaying(seat = 0, move = 1)

        assertEquals(Outcome(listOf(setOf(Seat(0)), setOf(Seat(1)))), over.outcome)
        assertEquals(emptySet<Seat>(), over.toAct)
    }

    @Test
    fun aGameCannotStartWithMoreOrFewerPlayersThanItTakes() {
        assertThrows(IllegalArgumentException::class.java) { Match.start(Countdown, players = 4, Rules.DEFAULT, seed = 0) }
    }
}
