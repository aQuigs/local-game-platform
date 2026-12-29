package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.taking
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a guest is shown over a line that cannot carry all that happens, and over one that can but is long. */
class SlowLineTest {
    /** The host adds one, over and over, and everyone sees how many there are. */
    private object Adding : Game<Countdown.State> by Countdown {
        val add = taking(1)

        override fun choices(state: Countdown.State, seat: Seat): List<Choice<Countdown.State>> = if (seat == Seat(0)) listOf(add.then { state.copy(left = state.left + 1) }) else emptyList()
    }

    /** The host's end of a line that brings one message at a time, and takes this long for [each]. */
    private class Weak(private val line: Connection, scope: CoroutineScope, private val each: Duration) : Connection by line {
        private val queue = Channel<String>(Channel.UNLIMITED)
        private var waiting = 0
        var mostWaiting = 0
            private set

        init {
            scope.launch {
                for (message in queue) {
                    delay(each)
                    waiting--
                    line.send(message)
                }
            }
        }

        override suspend fun send(message: String) {
            mostWaiting = maxOf(mostWaiting, ++waiting)
            queue.send(message)
        }
    }

    /** The host's end of a [line] that brings nothing while it [isStuck], and then all of it. */
    private class Faltering(private val line: Connection, scope: CoroutineScope) : Connection by line {
        private val queue = Channel<String>(Channel.UNLIMITED)
        val isStuck = MutableStateFlow(false)

        init {
            scope.launch {
                for (message in queue) {
                    isStuck.first { !it }
                    line.send(message)
                }
            }
        }

        override suspend fun send(message: String) = queue.send(message)
    }

    private val room = { scope: TestScope -> Room(Adding, host = "Ann", clock = scope.testTimeSource) }

    private suspend fun Room.add(times: Int, every: Duration) = repeat(times) {
        hostLink().run { play(Adding.add, snapshots.first().version) }
        delay(every)
    }

    private suspend fun SeatLink.count() = snapshots.first().left

    @Test
    fun aGuestWhoseLineIsTooSlowIsShownHowThingsAreAndNotAllThatHappened() = runTest {
        val room = room(this)
        lateinit var weak: Weak
        val bea = backgroundScope.join(room, "Bea", through = { Weak(it, backgroundScope, each = 400.milliseconds).also { line -> weak = line } }, clock = testTimeSource)
        val cy = backgroundScope.join(room, "Cy", clock = testTimeSource)
        bea.place()
        cy.place()
        room.deal()
        val start = bea.link().count()

        repeat(20) { second ->
            room.add(times = 20, every = 50.milliseconds)
            assertEquals("the others are held up by nothing", room.hostLink().count(), cy.link().count())
            if (second > 5) assertTrue("after $second s, Bea is at ${bea.link().count()} of ${room.hostLink().count()}", room.hostLink().count() - bea.link().count() <= 60)
        }

        assertTrue("${weak.mostWaiting} messages waited", weak.mostWaiting <= 12)

        delay(3.seconds)
        assertEquals(start + 400, bea.link().count())
    }

    @Test
    fun aGuestFarAwayIsShownAllThatHappensAsItComes() = runTest {
        val room = room(this)
        val bea = backgroundScope.join(room, "Bea", through = { FarLine(it, backgroundScope, lag = 200.milliseconds) }, clock = testTimeSource)
        bea.place()
        room.deal()
        val start = bea.link().count()

        room.add(times = 200, every = 50.milliseconds)
        delay(1.seconds)

        assertEquals(start + 200, bea.link().count())
        val shown = bea.hostEnd.sent.count { "\"showing\"" in it }
        assertTrue("only $shown of 201 views were sent", shown > 190)
    }

    @Test
    fun aLineThatFalteredOnceBringsEverythingAsItComesAgain() = runTest {
        val room = room(this)
        lateinit var line: Faltering
        val bea = backgroundScope.join(room, "Bea", through = { end -> Faltering(FarLine(end, backgroundScope, lag = 120.milliseconds), backgroundScope).also { line = it } }, clock = testTimeSource)
        bea.place()
        room.deal()

        line.isStuck.value = true
        room.add(times = 3, every = 500.milliseconds)
        line.isStuck.value = false
        room.add(times = 5, every = 1.seconds)

        room.add(times = 4, every = 20.milliseconds)
        delay(120.milliseconds)

        assertEquals(room.hostLink().count(), bea.link().count())
    }

    @Test
    fun aGuestThatNeverAnswersIsStillShownHowThingsAre() = runTest {
        val room = room(this)
        val bea = backgroundScope.join(room, "Bea", through = { NeverAnswers(it) }, clock = testTimeSource)
        bea.place()
        room.deal()
        val start = bea.link().count()

        room.add(times = 40, every = 1.seconds)
        delay(20.seconds)

        assertEquals(start + 40, bea.link().count())
    }
}
