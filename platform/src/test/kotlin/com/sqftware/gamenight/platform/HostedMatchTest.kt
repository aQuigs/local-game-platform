package com.sqftware.gamenight.platform

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HostedMatchTest {
    // Seed 0 gives seat 0 the first turn, counting down from 10
    private val hosted = HostedMatch(Match.start(Countdown, players = 2, Rules.DEFAULT, seed = 0))
    private val first = hosted.link(Seat(0))
    private val second = hosted.link(Seat(1))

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
            val everyone = HostedMatch(Match.start(AllReady, players = 8, Rules.DEFAULT, seed = 0))
            val go = CountDownLatch(1)
            val refusals = ConcurrentHashMap<Seat, Refusal>()

            val players = everyone.seats.map { seat ->
                thread {
                    go.await()
                    everyone.play(seat, Unit, seen = 0)?.let { refusals[seat] = it }
                }
            }
            go.countDown()
            players.forEach { it.join() }

            assertEquals(emptyMap<Seat, Refusal>(), refusals)
            assertEquals(8, runBlocking { everyone.link(Seat(0)).snapshots.first() }.view)
        }
    }

    @Test
    fun aRefusedMoveChangesNothing() = runBlocking {
        second.play(1, seen = 0)
        first.play(2, seen = 7)

        assertEquals(0, first.snapshots.first().version)
        assertEquals(Refusal.NOT_LEGAL, hosted.play(Seat(1), 1, seen = 0))
        assertEquals(Refusal.STALE, hosted.play(Seat(0), 2, seen = 7))
        assertNull(hosted.play(Seat(0), 2, seen = 0))
    }
}
