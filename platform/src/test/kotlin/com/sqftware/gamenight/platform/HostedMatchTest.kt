package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Dwindling
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scramble
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.takes
import com.sqftware.gamenight.table.taking
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostedMatchTest {
    // Seed 0 gives seat 0 the first turn, counting down from 10
    private val links = Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0).hosted()
    private val first = links[0]
    private val second = links[1]

    // Seat 0 has three minutes for its first turn, after which only two are left of the count
    private val onTheClock = object : Game<Countdown.State> by Countdown {
        override fun timer(state: Countdown.State) = if (state.left > 2) 3.minutes else null
        override fun timeUp(state: Countdown.State) = state.copy(left = 2)
        override fun isStudied(state: Countdown.State) = true
    }

    @Test
    fun eachSeatsLinkShowsThatSeatsOwnSnapshot() = runBlocking {
        assertEquals(listOf(1, 2), first.snapshots.first().takes)
        assertEquals(emptyList<Int>(), second.snapshots.first().takes)
    }

    @Test
    fun aMoveThroughOneLinkReachesEveryLink() = runBlocking {
        val seen = mutableListOf<Int>()
        val watching = launch { second.snapshots.take(2).toList().mapTo(seen) { it.left } }
        yield()

        first.take(2, seen = 0)
        watching.join()

        assertEquals(listOf(10, 8), seen)
        assertEquals(listOf(1, 2), second.snapshots.first().takes)
    }

    @Test
    fun movesArrivingAtTheSameMomentAreAllPlayed() {
        repeat(200) {
            val everyone = Match.start(Scramble, players = 8, Rules.DEFAULT, seed = 0).hosted()
            val go = CountDownLatch(1)

            val players = everyone.map { link ->
                thread {
                    go.await()
                    link.take(1, seen = 0)
                }
            }
            go.countDown()
            players.forEach { it.join() }

            assertEquals(10 - 8, runBlocking { everyone[0].snapshots.first() }.left)
        }
    }

    @Test
    fun aRefusedMoveChangesNothing() = runBlocking {
        second.take(1, seen = 0)
        first.take(2, seen = 7)

        assertEquals(0, first.snapshots.first().version)
    }

    @Test
    fun theLogHasEveryStateAndWhatLedToItButNothingRefused() {
        first.take(2, seen = 0)
        first.take(1, seen = 1)
        second.take(1, seen = 1)

        val log = listOf(
            "0 Dealt: ${Countdown.State(left = 10, Seat(0), players = 2)}",
            "1 ${Seat(0)} ${taking(2)}: ${Countdown.State(left = 8, Seat(1), players = 2)}",
            "2 ${Seat(1)} ${taking(1)}: ${Countdown.State(left = 7, Seat(0), players = 2)}",
        )
        links.forEach { assertEquals(log, it.log?.toList()) }
    }

    @Test
    fun theEndOfAMatchIsToldOnceWhateverIsTriedAfterIt() {
        val told = mutableListOf<Outcome>()
        val (first, second) = Match.start(Countdown, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted { told += it }

        first.take(2, seen = 0)
        second.take(2, seen = 1)
        assertEquals(emptyList<Outcome>(), told)

        first.take(1, seen = 2)
        first.take(1, seen = 3)
        second.take(1, seen = 3)
        assertEquals(1, told.size)
    }

    // Every even count but the last goes down by one more on its own
    private val falling = object : Game<Countdown.State> by Countdown {
        override fun onward(state: Countdown.State) = if (state.left % 2 == 0) state.copy(left = state.left - 1) else null
    }

    @Test
    fun whatHappensByItselfDoesSoInAMomentAndNobodyMovesUntilThen() = runBlocking {
        val due = ArrayDeque<() -> Unit>()
        val told = mutableListOf<Outcome>()
        val (first, second) = Match.start(falling, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted({ _, next -> due += next }) { told += it }

        first.take(1, seen = 0)
        val shown = second.snapshots.first()
        second.take(1, seen = 1)

        assertEquals(4, shown.left)
        assertEquals(emptySet<Seat>(), shown.toAct)
        assertEquals(shown.version, second.snapshots.first().version)

        due.removeFirst()()
        assertEquals(3, second.snapshots.first().left)
        assertEquals(listOf(1, 2), second.snapshots.first().takes)

        second.take(2, seen = 2)
        first.take(1, seen = 3)
        assertEquals(1, told.size)
        assertEquals(0, due.size)
    }

    @Test
    fun whatIsStoppedInTimeDoesNotHappen() = runBlocking {
        val due = ArrayDeque<() -> Unit>()
        val stoppable = object : Game<Countdown.State> by falling {
            override fun canBeStopped(state: Countdown.State) = true
        }
        val (first, second) = Match.start(stoppable, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted({ _, next -> due += next })

        first.take(1, seen = 0)
        second.take(2, seen = 1)
        due.removeFirst()()
        assertEquals("what would have been 3 stays 4 less 2", 2, second.snapshots.first().left)

        due.removeFirst()()
        assertEquals("what that led to happens", 1, second.snapshots.first().left)
    }

    @Test
    fun whatHappensByItselfOrThatNobodyCanActOnIsToldWhenItWasMade() = runBlocking {
        val clock = TestTimeSource()
        val due = ArrayDeque<() -> Unit>()
        val hosted = HostedMatch(Match.start(falling, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0), clock, pace = { _, next -> due += next })
        val (first, second) = hosted.links
        suspend fun made() = hosted.madeAt(second.snapshots.first())

        assertNull("dealt", made())
        clock += 300.milliseconds
        val moved = clock.markNow()
        first.take(1, seen = 0)
        assertEquals("a move that something follows by itself", moved, made())
        due.removeFirst()()
        assertNotNull("what follows", made())
        second.take(2, seen = 2)
        assertNull("a move that a seat can act after", made())
    }

    @Test
    fun timeIsUpForAllWhateverTheyDoMeanwhileUnlessTheyAreDoneFirst() = runBlocking {
        val timed = object : Game<Countdown.State> by Countdown {
            override fun timer(state: Countdown.State) = if (state.left > 2) 3.minutes else null
            override fun timeUp(state: Countdown.State) = state.copy(left = 2)
        }
        val due = ArrayDeque<() -> Unit>()
        fun deal() = Match.start(timed, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted({ _, next -> due += next })

        val (first, second) = deal()
        val timer = checkNotNull(second.snapshots.first().timer)
        first.take(1, seen = 0)
        assertEquals(timer, second.snapshots.first().timer)

        due.removeFirst()()
        assertEquals(2, second.snapshots.first().left)
        assertNull(second.snapshots.first().timer)

        val (early, late) = deal()
        early.take(2, seen = 0)
        late.take(1, seen = 1)
        due.removeFirst()()
        assertEquals(2, late.snapshots.first().version)
    }

    @Test
    fun aResultIsPutAwayOnceEveryoneHasOrInAWhileAfterTheFirst() = runBlocking {
        val round = object : Game<Countdown.State> by Countdown {
            override fun choices(state: Countdown.State, seat: Seat) =
                if (state.left > 2) listOf(nextRound.together { state.copy(left = 2) }) else Countdown.choices(state, seat)
        }
        val due = ArrayDeque<() -> Unit>()
        fun deal() = HostedMatch(Match.start(round, players = 2, Rules.DEFAULT, seed = 0), pace = { _, next -> due += next }).links

        val (quick, slow) = deal()
        assertEquals("until someone has", 0, due.size)
        quick.play(nextRound, seen = 0)
        assertEquals(emptyList<Move>(), quick.snapshots.first().moves)
        assertNull(slow.snapshots.first().timer)
        due.removeFirst()()
        assertEquals(2, slow.snapshots.first().left)

        val (first, last) = deal()
        first.play(nextRound, seen = 0)
        last.play(nextRound, seen = 1)
        assertEquals(2, last.snapshots.first().left)
        due.removeFirst()()
        assertEquals("the time of a result that is gone", 2, last.snapshots.first().version)
    }

    @Test
    fun aSeatDoneBeforeTheOthersIsNotShownTheirTimer() = runBlocking {
        val timed = object : Game<Countdown.State> by Countdown {
            override fun timer(state: Countdown.State) = 3.minutes
            override fun showsTimerTo(state: Countdown.State, seat: Seat) = seat.index == 1
        }
        val (done, playing) = Match.start(timed, players = 2, Rules.DEFAULT, seed = 0).hosted()

        assertNull(done.snapshots.first().timer)
        assertNotNull(playing.snapshots.first().timer)
    }

    @Test
    fun timeThatASeatLostIsUpSoonerForThatSeatAlone() = runBlocking {
        val timed = object : Game<Countdown.State> by Countdown {
            override fun choices(state: Countdown.State, seat: Seat) = if (state.left > 5) listOf(nextRound.then(prompt = "round") { state.copy(left = state.left - 1) }) else emptyList()
            override fun timer(state: Countdown.State) = 3.minutes
            override fun timeLost(state: Countdown.State, seat: Seat) = if (seat.index == 0 && state.left < 10) 1.minutes else Duration.ZERO
            override fun timeUpFor(state: Countdown.State, seat: Seat) = state.copy(left = 5)
        }
        val clock = TestTimeSource()
        val due = mutableListOf<Pair<Duration, () -> Unit>>()
        val (first, second) = HostedMatch(Match.start(timed, players = 2, Rules.DEFAULT, seed = 0), clock, pace = { pause, next -> due += pause to next }).links

        clock += 30.seconds
        first.play(nextRound, seen = 0)
        assertEquals(listOf(90.seconds, 150.seconds), listOf(first, second).map { -checkNotNull(it.snapshots.first().timer).end.elapsedNow() })
        assertEquals(listOf(3.minutes, 90.seconds), due.map { it.first })

        clock += 91.seconds
        first.play(nextRound, seen = 1)
        assertEquals("too late for one seat", 9, first.snapshots.first().left)
        second.play(nextRound, seen = 1)
        assertEquals("but not for the other", 8, first.snapshots.first().left)
        assertEquals("nor is its end told of again", 2, due.size)

        due.last().second()
        assertEquals(5, first.snapshots.first().left)
    }

    @Test
    fun nobodyIsToldOfTimeThatChangesNothingTheySee() = runBlocking {
        val ticking = object : Game<Countdown.State> by Dwindling {
            override fun showsTimer(state: Countdown.State) = false

            override fun timeUp(state: Countdown.State) = state
        }
        val due = ArrayDeque<() -> Unit>()
        val (first) = Match.start(ticking, players = 2, Rules.DEFAULT, seed = 0).hosted({ _, next -> due += next })
        val told = mutableListOf<Int>()
        val telling = launch(Dispatchers.Unconfined) { first.snapshots.collect { told += it.version } }

        repeat(3) { due.removeFirst()() }
        // What it was told of last still stands
        first.take(1, seen = 0)
        telling.cancel()

        assertEquals(listOf(0, 4), told)
    }

    @Test
    fun timeThatIsUpRunsAgainUntilTheGameIsOver() = runBlocking {
        val due = ArrayDeque<() -> Unit>()
        val (first) = Match.start(Dwindling, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted({ _, next -> due += next })

        repeat(3) { due.removeFirst()() }
        assertEquals(2, first.snapshots.first().left)
        assertEquals(1, due.size)

        // It runs on through a move
        first.take(1, seen = 3)
        assertEquals(1, due.size)
        due.removeFirst()()
        assertEquals(0, first.snapshots.first().left)
        assertEquals(0, due.size)
    }

    @Test
    fun aGameAgainstTheClockHoldsWithItsTimeStandingStillWhileASeatIsAway() = runBlocking {
        val clock = TestTimeSource()
        val due = ArrayDeque<() -> Unit>()
        var away = emptySet<Seat>()
        val match = HostedMatch(Match.start(onTheClock, players = 2, Rules.DEFAULT, seed = 1), clock, pace = { _, next -> due += next }, away = { away })
        val onTurn = match.links[1]
        suspend fun areCovered(aside: Boolean) = (match.links + match.watching).map { it.snapshots.first().isCovered(aside) }.distinct().single()

        assertFalse(areCovered(aside = false))
        assertTrue("for nobody to study it while away", areCovered(aside = true))

        clock += 1.minutes
        away = setOf(Seat(1))
        match.awayChanged()
        assertTrue(areCovered(aside = false))
        clock += 10.minutes
        due.removeFirst()()
        onTurn.take(2, seen = 0)

        val held = onTurn.snapshots.first()
        assertEquals(Hold(setOf(Seat(1))), held.hold)
        assertEquals(emptyList<Move>(), held.moves)
        assertEquals("with no move taken, nor time up", 0, held.version)
        assertEquals(2.minutes, -checkNotNull(held.timer).end.elapsedNow())

        away = emptySet()
        match.awayChanged()
        assertEquals(Hold(emptySet(), Timer(COUNTDOWN, clock.markNow() + COUNTDOWN)), onTurn.snapshots.first().hold)
        assertFalse("to look back at it", areCovered(aside = false))

        due.removeFirst()()
        val going = onTurn.snapshots.first()
        assertNull(going.hold)
        assertEquals(listOf(1, 2), going.takes)
        clock += 1.minutes
        assertEquals("with the time it had left", 1.minutes, -checkNotNull(going.timer).end.elapsedNow())
        due.removeFirst()()
        assertEquals(2, onTurn.snapshots.first().left)
    }

    @Test
    fun aTableThatNobodyGainsByStudyingIsInViewWhileItHolds() = runBlocking {
        val toy = object : Game<Countdown.State> by onTheClock {
            override fun isStudied(state: Countdown.State) = false
        }
        val held = HostedMatch(Match.start(toy, players = 2, Rules.DEFAULT, seed = 1), away = { setOf(Seat(1)) }).links[0].snapshots.first()

        assertEquals(Hold(setOf(Seat(1))), held.hold)
        assertFalse(held.isCovered(aside = true))
    }

    @Test
    fun aGameThatIsAnotherOnceItHasHeldGoesOnFromThatWithTheTimeItHadLeft() = runBlocking {
        val changing = object : Game<Countdown.State> by onTheClock {
            override fun resumed(state: Countdown.State) = state.copy(left = state.left - 1)
        }
        val clock = TestTimeSource()
        val due = ArrayDeque<() -> Unit>()
        var away = emptySet<Seat>()
        val match = HostedMatch(Match.start(changing, players = 2, Rules.DEFAULT, seed = 0), clock, pace = { _, next -> due += next }, away = { away })

        clock += 1.minutes
        away = setOf(Seat(0))
        match.awayChanged()
        clock += 1.minutes
        away = emptySet()
        match.awayChanged()
        assertEquals(10, match.links[0].snapshots.first().left)

        due.removeLast()()
        val going = match.links[0].snapshots.first()
        assertEquals(9 to null, going.left to going.hold)
        assertEquals(2.minutes, -checkNotNull(going.timer).end.elapsedNow())
    }

    @Test
    fun whatIsStoppedHasRunForNoLongerThanItsTimeButMayComeLateOverASlowLine() = runBlocking {
        val stop = Move.Press(PileId("light"))
        val running = object : Game<Countdown.State> by Countdown {
            override fun choices(state: Countdown.State, seat: Seat) = listOf(stop.then { state.copy(left = it.after) })

            override fun timer(state: Countdown.State) = 1.minutes
        }

        fun stopped(after: Int): Int? {
            val clock = TestTimeSource()
            val match = HostedMatch(Match.start(running, players = 2, Rules.DEFAULT, seed = 0), clock, pace = { _, _ -> })
            clock += 5.seconds
            match.play(Seat(1), stop.copy(after = after), seen = 0, after = null)

            return runBlocking { match.links[1].snapshots.first().left }
        }

        assertEquals(listOf(3_000, 5_000, 5_300), listOf(3_000, 5_000, 29_000).map(::stopped))
    }

    @Test
    fun aGameThatWaitsForItsSeatsAnywayDoesNotHoldForOneThatIsAway() = runBlocking {
        val match = HostedMatch(Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0), away = { setOf(Seat(1)) })

        assertNull(match.links[0].snapshots.first().hold)
    }

    @Test
    fun aGameAgainstTheClockHoldsOnlyOnceItWaitsOnASeatThatIsAway() = runBlocking {
        val match = HostedMatch(Match.start(onTheClock, players = 2, Rules.DEFAULT, seed = 0), pace = { _, _ -> }, away = { setOf(Seat(1)) })
        val first = match.links[0]
        assertNull(first.snapshots.first().hold)

        first.take(1, seen = 0)
        assertEquals(Hold(setOf(Seat(1))), first.snapshots.first().hold)
    }

    @Test
    fun theHostCanGoOnWithoutThoseAwayUntilTheyHaveComeBackAndGoneAgain() = runBlocking {
        val due = ArrayDeque<() -> Unit>()
        var away = setOf(Seat(1))
        val match = HostedMatch(Match.start(onTheClock, players = 2, Rules.DEFAULT, seed = 1), pace = { _, next -> due += next }, away = { away })
        val onTurn = match.links[1]
        assertEquals("from the start, as a game resumed without them", Hold(setOf(Seat(1))), onTurn.snapshots.first().hold)

        match.goOnWithout(setOf(Seat(1)))
        due.removeFirst()()
        match.awayChanged()
        assertNull(onTurn.snapshots.first().hold)

        away = emptySet()
        match.awayChanged()
        away = setOf(Seat(1))
        match.awayChanged()
        assertEquals(Hold(setOf(Seat(1))), onTurn.snapshots.first().hold)
    }

    @Test
    fun theTurnsOfThoseItGoesOnWithoutArePlayedForThemUntilTheyAreBack() = runBlocking {
        // As where only what starts a game is against the clock
        val timedAtFirst = object : Game<Countdown.State> by Countdown {
            override fun timer(state: Countdown.State) = 3.minutes.takeIf { state.left == 10 }

            override fun timeUp(state: Countdown.State) = state.copy(left = 9, turn = Seat(0))
        }
        val due = ArrayDeque<() -> Unit>()
        var away = setOf(Seat(1))
        val match = HostedMatch(Match.start(timedAtFirst, players = 2, Rules.DEFAULT, seed = 1), pace = { _, next -> due += next }, away = { away })
        val here = match.links[0]
        suspend fun now() = here.snapshots.first()

        match.goOnWithout(away)
        due.removeFirst()()
        assertEquals("their time runs out first", Seat(1), now().toAct.single())
        due.removeFirst()()

        here.take(1, seen = now().version)
        assertEquals(Seat(1), now().toAct.single())
        due.removeFirst()()
        assertEquals(Seat(0), now().toAct.single())
        assertTrue("${now().left} left", now().left in 6..7)

        here.take(1, seen = now().version)
        away = emptySet()
        match.awayChanged()
        due.removeFirst()()
        assertEquals("back in time to play it", Seat(1), now().toAct.single())
    }
}
