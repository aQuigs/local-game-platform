package com.sqftware.gamenight.platform

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.numbered
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HandledTest {
    private val ann = Seat(0)
    private val bea = Seat(1)

    /** Where both seats handle three cards until 7 are left. Once any have been taken, one has gone from the middle of each hand and another has come. */
    private val handled = object : Game<Countdown.State> by Countdown {
        override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).copy(piles = if (state.left < 8) emptyList() else listOf(ann, bea).map { hand(it, of = seat, if (state.left == 10) "2C 3C 4C" else "2C 4C 5C") })
    }

    private fun hand(seat: Seat, of: Seat, held: String) = PileView(PileId("hand", seat), "Hand", PileLayout.SPREAD, cards(held).map { card -> card.takeIf { seat == of } }, isHandled = true)

    // Counting down from 10, with the first seat to move
    private val start = Match.start(handled, players = 2, Rules.DEFAULT, seed = 0)
    private val untouched = numbered(3, from = 0)

    /** The last card in front and up, in a closed fan. */
    private val moved = Handling(listOf(2, 0, 1), up = setOf(2), isClosed = true)

    private suspend fun SeatLink.sees(seat: Seat, lies: Handling?) = withTimeout(5.seconds) { snapshots.first { it.handled[seat] == lies } }

    @Test
    fun everyoneSeesAHandAsItsPlayerPutsIt() = runBlocking {
        val match = HostedMatch(start)

        match.links[0].handle { moved }

        for (link in match.links + match.watching) assertEquals(mapOf(ann to moved, bea to untouched), link.snapshots.first().handled)
    }

    @Test
    fun aHandIsPutOnlyWithTheCardsItHas() = runBlocking {
        val (first, second) = HostedMatch(start).links

        for (wrong in listOf(numbered(3, from = 1), numbered(4, from = 0), Handling(listOf(0, 0, 1)), Handling(listOf(0, 1, 2), up = setOf(3)))) first.handle { wrong }

        assertEquals(mapOf(ann to untouched, bea to untouched), second.snapshots.first().handled)
    }

    @Test
    fun nothingIsSaidOfAHandWithNoCards() = runBlocking {
        val empty = object : Game<Countdown.State> by Countdown {
            override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).copy(piles = listOf(hand(ann, of = seat, "2C 3C 4C"), hand(bea, of = seat, "")))
        }

        assertEquals(mapOf(ann to untouched), HostedMatch(Match.start(empty, players = 2, Rules.DEFAULT, seed = 0)).links.first().snapshots.first().handled)
    }

    @Test
    fun aHandLiesAsItDidWhenACardGoesAndAnotherComesUntilItIsNoLongerHandled() = runBlocking {
        val (first, second) = HostedMatch(start).links
        first.handle { moved }

        first.take(1, seen = 0)
        assertEquals(Handling(listOf(2, 0, 3), up = setOf(2), isClosed = true), second.snapshots.first().handled[ann])

        second.take(2, seen = 1)
        assertEquals(emptyMap<Seat, Handling>(), second.snapshots.first().handled)
    }

    @Test
    fun theHostAndAGuestSeeWhatEachOtherDo() = runBlocking {
        val room = Room(handled, "Ann", seeds = { 0 })
        val guest = join(room, "Bea")
        guest.place()
        room.deal()

        room.hostLink().handle { moved }
        guest.link().sees(ann, moved)

        guest.link().handle { moved.copy(isClosed = false) }
        room.hostLink().sees(bea, moved.copy(isClosed = false))

        coroutineContext.cancelChildren()
    }

    @Test
    fun handsThatNeverRestSendALineFewMessagesAndHoldBackNoMove() = runTest {
        val room = Room(handled, "Ann", clock = testTimeSource, pace = { pause, next -> backgroundScope.launch { delay(pause); next() } }, seeds = { 0 })
        val heard = mutableListOf<FromHost.Showing>()
        val bea = backgroundScope.join(room, "Bea", clock = testTimeSource, through = { line ->
            object : Connection by line {
                override suspend fun send(message: String) {
                    (readFromHost(message) as? FromHost.Showing)?.let(heard::add)
                    line.send(message)
                }
            }
        })
        bea.place()
        room.deal()
        val link = room.hostLink()
        runCurrent()
        heard.clear()

        repeat(100) {
            link.handle { it.copy(order = it.order.drop(1) + it.order.take(1)) }
            advanceTimeBy(6.milliseconds)
        }
        assertTrue("${heard.size}", heard.size in 5..11)

        link.handle { moved }
        advanceTimeBy(100.milliseconds)
        assertEquals(moved, heard.last().handled[ann])

        for (lies in listOf(untouched, moved)) link.handle { lies }
        link.take(1, seen = 0)
        runCurrent()
        assertEquals(1 to Handling(listOf(2, 0, 3), up = setOf(2), isClosed = true), heard.last().run { version to handled[ann] })
    }

    @Test
    fun theHostSeesHandsMoveNoOftenerThanAGuestDoes() = runTest {
        val room = Room(handled, "Ann", clock = testTimeSource, pace = { pause, next -> backgroundScope.launch { delay(pause); next() } }, seeds = { 0 })
        val bea = backgroundScope.join(room, "Bea", clock = testTimeSource)
        bea.place()
        room.deal()
        val seen = mutableListOf<Handling?>()
        backgroundScope.launch { room.hostLink().snapshots.collect { seen += it.handled[this@HandledTest.bea] } }
        val link = bea.link()
        runCurrent()
        seen.clear()

        repeat(100) {
            link.handle { it.copy(order = it.order.drop(1) + it.order.take(1)) }
            advanceTimeBy(6.milliseconds)
        }

        assertTrue("${seen.size}", seen.size in 5..11)
    }

    private fun showing(version: Int, held: String, lies: Handling?) =
        FromHost.Showing(match = 1, version, offeredSince = version, emptySet(), null, TableView(listOf(hand(bea, bea, held))), emptyList(), handled = listOfNotNull(lies).associateBy { bea }).written()

    private val seated = FromHost.Seated("Countdown", listOf("Ann", "Bea"), bea, key = "k", match = 1).written()

    private suspend fun Connection.handling() = incoming.mapNotNull { readFromGuest(it) as? FromGuest.Handle }.first().handling

    @Test
    fun aHandThatChangesBeforeTheHostHearsHowItLiesStaysAsItsPlayerPutIt() = runTest {
        val guest = Guest()
        val (host, line) = connectedLines()
        backgroundScope.launch { guest.stay("Bea", key = null, patience = 1.minutes) { follow -> follow(line) } }
        for (message in listOf(seated, showing(version = 0, "2C 3C 4C", untouched))) host.send(message)
        runCurrent()
        val link = checkNotNull(guest.visit.value.place?.link)

        link.handle { moved }
        link.sees(bea, moved)
        assertEquals(moved, host.handling())

        host.send(showing(version = 1, "2C 4C 5C", Handling(listOf(0, 2, 3))))
        runCurrent()
        val now = Handling(listOf(2, 0, 3), up = setOf(2), isClosed = true)
        assertEquals(now, link.snapshots.first().handled[bea])
        assertEquals(now, host.handling())
    }

    @Test
    fun aNewCardLiesAsTheHostHasItThoughOneThatHasGoneWentByItsNumber() = runTest {
        val guest = Guest()
        val (host, line) = connectedLines()
        backgroundScope.launch { guest.stay("Bea", key = null, patience = 1.minutes) { follow -> follow(line) } }
        for (message in listOf(seated, showing(version = 0, "2C 3C 4C", untouched))) host.send(message)
        runCurrent()
        val link = checkNotNull(guest.visit.value.place?.link)
        link.handle { moved }

        for (message in listOf(showing(version = 1, "2C 3C", numbered(2, from = 0)), showing(version = 2, "2C 3C 5C", untouched))) {
            host.send(message)
            runCurrent()
        }

        assertEquals(untouched.copy(isClosed = true), link.snapshots.first().handled[bea])
    }

    @Test
    fun howAHandLiesIsKeptWhileItsLineIsDownAndForgottenWithTheHand() = runTest {
        val guest = Guest()
        val (host, first) = connectedLines()
        val (hostAgain, second) = connectedLines()
        val lines = ArrayDeque(listOf(first, second))
        backgroundScope.launch { guest.stay("Bea", key = null, patience = 1.minutes) { follow -> follow(lines.removeFirst()) } }
        for (message in listOf(seated, showing(version = 0, "2C 3C 4C", untouched))) host.send(message)
        runCurrent()
        val link = checkNotNull(guest.visit.value.place?.link)

        host.close()
        runCurrent()
        link.handle { moved }
        advanceTimeBy(3.seconds)
        for (message in listOf(seated, showing(version = 0, "2C 3C 4C", untouched))) hostAgain.send(message)
        assertEquals(moved, hostAgain.handling())

        for (message in listOf(showing(version = 1, "", null), showing(version = 2, "2C 3C 4C", untouched))) hostAgain.send(message)
        runCurrent()
        assertEquals(untouched, link.snapshots.first().handled[bea])
    }

    @Test
    fun aHostIsNotTakenAtItsWordForWhatDoesNotFitTheHand() {
        fun shown(lies: Handling) = checkNotNull(readFromHost(showing(version = 0, "2C 3C 4C", lies)) as? FromHost.Showing).snapshot().handled

        assertEquals(mapOf(bea to moved), shown(moved))
        for (wrong in listOf(numbered(4, from = 0), Handling(listOf(0, 0, 1)))) assertEquals(emptyMap<Seat, Handling>(), shown(wrong))
    }
}
