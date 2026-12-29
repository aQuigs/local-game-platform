package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.TestNeighborhood
import java.util.concurrent.ThreadLocalRandom
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.yield

/** What a night is played in: how its phones reach each other, and how time passes for them between one thing and the next. */
internal interface World {
    val neighborhood: Neighborhood

    /** What everything on every phone runs in. */
    val context: CoroutineContext

    /** What every phone times a race by. */
    val clock: TimeSource.WithComparableMarks

    /** Lets the phones get on with at most [most] things, which may not be all they have to do. */
    fun pass(most: Int)

    /** Lets the phones finish what they are doing, and answers the [complaint] there still is when they have, if any. */
    fun settle(complaint: () -> String?): String?

    /** Where a line may be held up for a moment. */
    suspend fun hiccup()
}

/**
 * One thread, with no network and no clock, where whatever is ready to run next is picked by chance: the same seed plays
 * the same night every time, and each seed interleaves the phones differently.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class Shuffled(private val random: Random) : World {
    // Only the waiting is left to the test dispatcher, whose clock moves when it is told to
    @OptIn(InternalCoroutinesApi::class)
    private inner class Dispatcher(clock: TestDispatcher) : CoroutineDispatcher(), Delay by clock {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            ready += block
        }
    }

    private val ready = ArrayList<Runnable>()
    private val scheduler = TestCoroutineScheduler()

    override val neighborhood = TestNeighborhood()
    override val context = Dispatcher(StandardTestDispatcher(scheduler)) + scheduler
    override val clock = scheduler.timeSource

    override fun pass(most: Int) {
        var left = most

        while (left-- > 0 && ready.isNotEmpty()) {
            val next = random.nextInt(ready.size)
            val block = ready[next]
            ready[next] = ready.last()
            ready.removeAt(ready.lastIndex)
            block.run()
        }
    }

    override fun settle(complaint: () -> String?): String? {
        pass(BUSY)
        if (ready.isNotEmpty()) {
            return "still busy after $BUSY things"
        }
        if (complaint() == null) {
            return null
        }

        // A table that is closing gives its lines a moment, and a complaint may have to be heard for what is behind it to be done
        repeat(5) {
            scheduler.advanceTimeBy(1_000)
            pass(BUSY)
            if (complaint() == null) {
                return null
            }
        }

        return complaint()
    }

    override suspend fun hiccup() {
        if (random.nextInt(4) == 0) yield()
    }

    private companion object {
        const val BUSY = 1_000_000
    }
}

/** Real threads, over lines with no network under them or over this machine's own network. */
internal class Threads(override val neighborhood: Neighborhood) : World {
    override val context: CoroutineContext = Dispatchers.Default
    override val clock = TimeSource.Monotonic

    override fun pass(most: Int) {
        if (most % 3 == 0) Thread.sleep(0, most * 10_000 % 1_000_000) else Thread.yield()
    }

    override fun settle(complaint: () -> String?): String? {
        val deadline = System.nanoTime() + 20_000_000_000

        while (true) {
            val still = complaint() ?: return null
            if (System.nanoTime() > deadline) {
                return still
            }
            Thread.sleep(0, 200_000)
        }
    }

    override suspend fun hiccup() {
        if (ThreadLocalRandom.current().nextInt(4) == 0) yield()
    }
}
