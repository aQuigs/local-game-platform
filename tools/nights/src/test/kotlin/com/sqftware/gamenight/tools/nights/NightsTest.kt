package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.transport.lan.thisMachine
import java.util.stream.LongStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whole nights of games between a host and its guests, with everything that can go wrong going wrong by chance. After each
 * thing that happens every phone must come to show what is so, to be told nothing its player may not know, and to have
 * made only the moves it asked for.
 *
 * The same few nights are played each time with the other tests. To play many, on two threads and
 * giving way to everything else: `NIGHTS=500 FIRST_NIGHT=1000 nice -n 19 ./gradlew --no-daemon :tools:nights:testDebugUnitTest`,
 * of which a twentieth as many go over a network. A daemon already running would not be nice. To play one that failed
 * again: `FIRST_NIGHT=<its number> NIGHTS=1 ./gradlew :tools:nights:testDebugUnitTest --tests '*inOneThread'`.
 * Only [inOneThread] does a night play out the same each time; on threads its number gives only the same plans.
 */
class NightsTest {
    private val asked = System.getenv("NIGHTS")?.toInt()
    private val first = System.getenv("FIRST_NIGHT")?.toLong() ?: 1L

    @Test
    fun inOneThread() {
        val tally = nights(asked ?: (2 * Catalog.size)) { seed -> Shuffled(Random(seed)) }

        // Only of the nights played every time, which are known to be calm enough
        if (asked == null) assertTrue("$tally", tally.finished >= Catalog.size)
    }

    @Test
    fun aNightPlaysTheSameEveryTime() {
        // One that is over in a moment, and the first, since which game a later one plays changes as games are added
        val night = 1L

        val (once, again) = List(2) { Night(night, Shuffled(Random(night))).play() }

        assertEquals(once, again)
    }

    @Test
    fun onManyThreads() {
        nights(asked ?: 4) { Threads(TestNeighborhood()) }
    }

    @Test
    fun overANetwork() {
        nights(asked?.let { it / 20 + 1 } ?: 2) { Threads(thisMachine()) }
    }

    private fun nights(count: Int, world: (seed: Long) -> World): Tally {
        val started = System.nanoTime()
        val nights = LongStream.range(first, first + count).parallel().mapToObj { runCatching { Night(it, world(it)).play() } }.toList()
        val tally = nights.mapNotNull { it.getOrNull() }.fold(Tally(), Tally::plus)
        val failed = nights.mapNotNull { it.exceptionOrNull() }

        println("$tally in ${(System.nanoTime() - started) / 1_000_000_000} s, ${failed.size} failed")
        failed.forEach { println(it.message!!.lineSequence().first().take(300)) }
        // The one with least to read through
        failed.minByOrNull { it.message!!.length }?.let { throw it }

        return tally
    }
}
