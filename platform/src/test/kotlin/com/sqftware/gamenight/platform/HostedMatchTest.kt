package com.sqftware.gamenight.platform

import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class HostedMatchTest {
    // Seed 0 gives seat 0 the first turn, counting down from 10
    private val links = Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0).hosted()
    private val first = links[0]
    private val second = links[1]

    @Test
    fun eachSeatsLinkShowsThatSeatsOwnSnapshot() = runBlocking {
        assertEquals(listOf(1, 2), first.snapshots.first().moves)
        assertEquals(emptyList<Int>(), second.snapshots.first().moves)
    }

    @Test
    fun aMoveThroughOneLinkReachesEveryLink() = runBlocking {
        val seen = mutableListOf<Int>()
        val watching = launch { second.snapshots.take(2).toList().mapTo(seen) { it.view } }
        yield()

        first.play(2, seen = 0)
        watching.join()

        assertEquals(listOf(10, 8), seen)
        assertEquals(listOf(1, 2), second.snapshots.first().moves)
    }

    @Test
    fun movesArrivingAtTheSameMomentAreAllPlayed() {
        repeat(200) {
            val everyone = Match.start(AllReady, players = 8, Rules.DEFAULT, seed = 0).hosted()
            val go = CountDownLatch(1)

            val players = everyone.map { link ->
                thread {
                    go.await()
                    link.play(Unit, seen = 0)
                }
            }
            go.countDown()
            players.forEach { it.join() }

            assertEquals(8, runBlocking { everyone[0].snapshots.first() }.view)
        }
    }

    @Test
    fun aRefusedMoveChangesNothing() = runBlocking {
        second.play(1, seen = 0)
        first.play(2, seen = 7)

        assertEquals(0, first.snapshots.first().version)
    }

    @Test
    fun theEndOfAMatchIsToldOnceWhateverIsTriedAfterIt() {
        val told = mutableListOf<Outcome>()
        val (first, second) = Match.start(Countdown, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted { told += it }

        first.play(2, seen = 0)
        second.play(2, seen = 1)
        assertEquals(emptyList<Outcome>(), told)

        first.play(1, seen = 2)
        first.play(1, seen = 3)
        second.play(1, seen = 3)
        assertEquals(1, told.size)
    }

    @Test
    fun whatHappensByItselfDoesSoInAMomentAndNobodyMovesUntilThen() = runBlocking {
        // Every even count but the last goes down by one more on its own
        val falling = object : Game<Countdown.State, Int, Int> by Countdown {
            override fun onward(state: Countdown.State) = if (state.left % 2 == 0) state.copy(left = state.left - 1) else null
        }
        val due = ArrayDeque<() -> Unit>()
        val told = mutableListOf<Outcome>()
        val (first, second) = Match.start(falling, players = 2, Rules.DEFAULT.with(Countdown.startOption, 5), seed = 0).hosted({ due += it }) { told += it }

        first.play(1, seen = 0)
        val shown = second.snapshots.first()
        second.play(1, seen = 1)

        assertEquals(4, shown.view)
        assertEquals(emptySet<Seat>(), shown.toAct)
        assertEquals(shown.version, second.snapshots.first().version)

        due.removeFirst()()
        assertEquals(3, second.snapshots.first().view)
        assertEquals(listOf(1, 2), second.snapshots.first().moves)

        second.play(2, seen = 2)
        first.play(1, seen = 3)
        assertEquals(1, told.size)
        assertEquals(0, due.size)
    }
}
