package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.taking
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LONG = 41
private val TICK = 66.milliseconds

/** What a guest is shown over a line that cannot carry all that happens, and over one that can but is long. */
@OptIn(ExperimentalCoroutinesApi::class)
class SlowLineTest {
    /** The host adds one, over and over, and everyone sees how many there are. */
    private object Adding : Game<Countdown.State> by Countdown {
        val add = taking(1)

        override fun choices(state: Countdown.State, seat: Seat): List<Choice<Countdown.State>> = if (seat == Seat(0)) listOf(add.then { state.copy(left = state.left + 1) }) else emptyList()
    }

    /** Pushed once, a row grows by itself, a card at a time, until it is [LONG] longer. A nod changes nothing that is seen. */
    private object Sliding : Game<Countdown.State> by Countdown {
        val push = Move.Say("Push")
        val nod = Move.Say("Nod")

        override fun start(players: Int, rules: Rules, seed: Long) = Countdown.State(left = 0, turn = Seat(0), players)
        override fun choices(state: Countdown.State, seat: Seat) = if (state.left % LONG == 0) listOf(push.then { state.copy(left = state.left + 1) }, nod.then { state }) else emptyList()
        override fun onward(state: Countdown.State) = if (state.left % LONG == 0) null else state.copy(left = state.left + 1)
        override fun pause(state: Countdown.State) = TICK
        override fun view(state: Countdown.State, seat: Seat) = TableView(listOf(PileView(PileId("row"), "A row that is a lot to tell of".repeat(100), PileLayout.SPREAD, List(state.left) { null })))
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

    private suspend fun Room.push(move: Move = Sliding.push) = hostLink().run { play(move, snapshots.first().version) }

    private fun TestScope.sliding() = Room(Sliding, host = "Ann", clock = testTimeSource, pace = paced)

    /** How many cards lay there as the last move was played again, each with how long that was shown for, but for the last. */
    private suspend fun TestScope.replayed(link: SeatLink): List<Pair<Int, Long>> {
        val seen = mutableListOf<Pair<Int, Long>>()
        val watching = backgroundScope.launch { link.onTable.collect { if (it.isReplay) seen += it.view.piles.single().pieces.size to currentTime } }

        checkNotNull(link.lastMove).play(link.seat)
        watching.cancel()
        return seen.distinctBy { it.first }.zipWithNext { (cards, at), (_, next) -> cards to next - at }
    }

    /** From just before it was pushed, which is shown for a second, to the end. */
    private val whole = listOf(0 to 1_000L) + (1 until LONG - 1).map { it to TICK.inWholeMilliseconds }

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
    fun aMoveIsPlayedAgainWholeHoweverLittleOfItTheLineBroughtInTime() = runTest {
        for (stuck in listOf(Duration.ZERO, 300.milliseconds, 1.seconds, 2.seconds)) {
            val room = sliding()
            lateinit var line: Faltering
            val bea = backgroundScope.join(room, "Bea", through = { end -> Faltering(FarLine(end, backgroundScope, lag = 60.milliseconds), backgroundScope).also { line = it } }, clock = testTimeSource)
            bea.place()
            room.deal()
            val link = bea.link()
            delay(1.seconds)

            room.push()
            delay(TICK * 10)
            line.isStuck.value = stuck.isPositive()
            delay(stuck)
            line.isStuck.value = false
            delay(TICK * LONG + 1.seconds)

            assertEquals("stuck for $stuck", whole, replayed(link))
            val sent = bea.hostEnd.sent.map(::readFromHost)
            if (stuck <= 300.milliseconds) assertTrue("sent what it had", sent.none { it is FromHost.Missed })
            assertTrue("held up by what it had missed", sent.dropWhile { it !is FromHost.Missed }.none { it is FromHost.Showing })
        }
    }

    @Test
    fun soItIsOnADeviceThatWasNotThereForIt() = runTest {
        val room = sliding()
        val bea = backgroundScope.join(room, "Bea", clock = testTimeSource)
        bea.place()
        room.deal()
        bea.link()

        room.push()
        delay(TICK * 10)
        bea.hostEnd.close()
        delay(TICK * LONG)

        val back = backgroundScope.join(room, "Bea", bea.guest.visit.value.key, clock = testTimeSource)
        val link = back.link()
        delay(1.seconds)

        assertEquals(true, link.onTable.first().hasLastMove)
        assertEquals(whole, replayed(link))
    }

    @Test
    fun aLineThatBroughtAllOfItIsSentNoneOfItAgain() = runTest {
        val room = sliding()
        val bea = backgroundScope.join(room, "Bea", clock = testTimeSource)
        bea.place()
        room.deal()
        bea.link()

        for (move in listOf(Sliding.nod, Sliding.push, Sliding.nod, Sliding.nod, Sliding.push)) {
            room.push(move)
            delay(TICK * LONG + 1.seconds)
        }

        assertTrue(bea.hostEnd.sent.map(::readFromHost).none { it is FromHost.Missed })
    }

    @Test
    fun whatIsNewIsNotHeldUpByWhatAWeakLineMissed() = runTest {
        val room = sliding()
        val bea = backgroundScope.join(room, "Bea", clock = testTimeSource)
        bea.place()
        room.deal()
        room.push()
        delay(TICK * LONG)
        bea.hostEnd.close()

        val back = backgroundScope.join(room, "Bea", bea.guest.visit.value.key, through = { Weak(it, backgroundScope, each = 1.seconds) }, clock = testTimeSource)
        val link = back.link()
        back.hostEnd.run { while (sent.none { readFromHost(it) is FromHost.Missed }) delay(100.milliseconds) }

        val before = link.snapshots.first().version
        room.push()
        delay(3.seconds)
        assertTrue("still at $before", link.snapshots.first().version > before)

        delay(60.seconds)
        assertTrue("it came all at once", back.hostEnd.sent.count { readFromHost(it) is FromHost.Missed } > 2)
        assertEquals(whole.map { (cards, lasted) -> cards + LONG to lasted }, replayed(link))
    }

    @Test
    fun soItIsOnTheHostWhoseScreenShowedNoneOfIt() = runTest {
        val room = sliding()
        backgroundScope.join(room, "Bea", clock = testTimeSource).place()
        room.deal()
        val link = room.hostLink()

        link.onTable.first()
        room.push()
        delay(TICK * LONG)
        link.onTable.first()

        assertEquals(whole, replayed(link))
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
