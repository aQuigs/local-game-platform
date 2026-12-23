package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Filings
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.TableView
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where every seat draws at once, on the same sheet all along. */
internal val combed = object : Game<Countdown.State> by Countdown {
    override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).run {
        copy(piles = piles + PileView(PileId("card"), "Card", PileLayout.STACK, listOf(Filings(1)), kind = PieceKind.FILINGS), draws = 1)
    }
}

class DrawingsTest {
    /** Where the first seat draws, on another sheet with every move. */
    private val drawn = object : Game<Countdown.State> by Countdown {
        override fun view(state: Countdown.State, seat: Seat) = Countdown.view(state, seat).run {
            copy(piles = piles + PileView(PileId("pad"), "Pad", PileLayout.STACK, listOf(Sketch(state.left)), kind = PieceKind.PAD), draws = state.left.takeIf { seat == Seat(0) })
        }
    }

    // Counting down from 10, with the first seat to move
    private fun links() = Match.start(drawn, players = 2, Rules.DEFAULT, seed = 0).hosted()

    private suspend fun SeatLink.sees(sketch: Int, vararg done: Int) = withTimeout(5.seconds) { drawings.first { it[sketch] == Drawing(done.toList()) } }

    @Test
    fun whatOneSeatDrawsEverySeatSees() = runBlocking {
        val (first, second) = links()

        first.draw(10, listOf(1, 2))
        first.draw(10, listOf(3, Drawing.LIFT))

        for (link in listOf(first, second)) link.sees(10, 1, 2, 3, Drawing.LIFT)
    }

    @Test
    fun nobodyDrawsWhereItIsNotTheirsTo() = runBlocking {
        val (first, second) = links()

        second.draw(10, listOf(1))
        first.draw(9, listOf(1))

        assertEquals(emptyMap<Int, Drawing>(), first.drawings.first())
    }

    @Test
    fun whereEveryoneDrawsAtOnceItIsAllOneDrawingInTheOrderItCame() = runBlocking {
        val (first, second) = Match.start(combed, players = 2, Rules.DEFAULT, seed = 0).hosted()

        first.draw(1, listOf(5, 6))
        second.draw(1, listOf(7))
        first.draw(1, listOf(Drawing.LIFT))

        for (link in listOf(first, second)) link.sees(1, Drawing.byHand(0, 5), Drawing.byHand(0, 6), Drawing.byHand(1, 7), Drawing.byHand(0, Drawing.LIFT))
    }

    @Test
    fun aGuestDrawsAlongWithTheHostAndGoesOnFromWhereItWasOnceItIsBack() = runBlocking {
        val room = Room(combed, "Ann", seeds = { 0 })
        val bea = join(room, "Bea")
        bea.place()
        room.deal()

        val ann = room.hostLink()
        bea.link().draw(1, listOf(7, 8))
        ann.sees(1, Drawing.byHand(1, 7), Drawing.byHand(1, 8))
        ann.draw(1, listOf(5))
        val all = intArrayOf(Drawing.byHand(1, 7), Drawing.byHand(1, 8), Drawing.byHand(0, 5))
        bea.link().sees(1, *all)

        val key = bea.guest.visit.value.key
        bea.guestEnd.close()
        bea.serving.join()
        val back = join(room, "Bea", key)
        back.link().sees(1, *all)
        back.link().draw(1, listOf(9))
        for (link in listOf(ann, back.link())) link.sees(1, *all, Drawing.byHand(1, 9))

        coroutineContext.cancelChildren()
    }

    @Test
    fun aLongDrawingComesInParts() = runBlocking {
        val room = Room(combed, "Ann", seeds = { 0 })
        val bea = join(room, "Bea")
        bea.place()
        room.deal()

        val long = List(45_000) { it }
        room.hostLink().draw(1, long)
        bea.link().sees(1, *long.map { Drawing.byHand(0, it) }.toIntArray())

        coroutineContext.cancelChildren()
    }

    @Test
    fun nobodySeesADrawingWhoseSheetTheyDoNot() = runBlocking {
        val (first, second) = links()

        first.draw(10, listOf(1))
        first.take(1, seen = 0)
        first.draw(10, listOf(2))

        assertEquals(emptyMap<Int, Drawing>(), second.drawings.first())
    }

    @Test
    fun aGuestSeesWhatTheHostDrawsAndAllOfItOnceItComesBack() = runBlocking {
        val room = Room(drawn, "Ann", seeds = { 0 })
        val bea = join(room, "Bea")
        bea.place()
        room.deal()

        val ann = room.hostLink()
        ann.draw(10, listOf(1, 2))
        bea.link().sees(10, 1, 2)

        val key = bea.guest.visit.value.key
        bea.guestEnd.close()
        bea.serving.join()
        ann.draw(10, listOf(3))
        join(room, "Bea", key).link().sees(10, 1, 2, 3)

        coroutineContext.cancelChildren()
    }

    @Test
    fun theHostSeesWhatAGuestDraws() = runBlocking {
        val guestDraws = object : Game<Countdown.State> by drawn {
            override fun view(state: Countdown.State, seat: Seat) = drawn.view(state, seat).copy(draws = state.left.takeIf { seat == Seat(1) })
        }
        val room = Room(guestDraws, "Ann", seeds = { 0 })
        val bea = join(room, "Bea")
        bea.place()
        room.deal()

        bea.link().draw(10, listOf(1, 2))
        room.hostLink().sees(10, 1, 2)
        bea.link().sees(10, 1, 2)

        coroutineContext.cancelChildren()
    }

    @Test
    fun whatAGuestDrawsWhileItsLineIsDownTheHostSeesOnceItIsBack() = runTest {
        val guest = Guest()
        val (host, first) = connectedLines()
        val (hostAgain, second) = connectedLines()
        val lines = ArrayDeque(listOf(first, second))
        val seated = FromHost.Seated("Countdown", listOf("Ann", "Bea"), Seat(1), key = "k", match = 1)
        val showing = FromHost.Showing(match = 1, version = 0, offeredSince = 0, emptySet(), null, TableView(emptyList(), draws = 5), emptyList())
        backgroundScope.launch { guest.stay("Bea", key = null, patience = 1.minutes) { follow -> follow(lines.removeFirst()) } }

        suspend fun Connection.sent() = incoming.mapNotNull { readFromGuest(it) as? FromGuest.Draw }.first()

        for (message in listOf(seated, showing)) host.send(message.written())
        runCurrent()
        val link = checkNotNull(guest.visit.value.place?.link)
        link.draw(5, listOf(1, 2))
        assertEquals(FromGuest.Draw(1, 5, from = 0, listOf(1, 2)), host.sent())

        host.close()
        runCurrent()
        link.draw(5, listOf(3))
        link.sees(5, 1, 2, 3)

        advanceTimeBy(3.seconds)
        for (message in listOf(seated, showing)) hostAgain.send(message.written())
        assertEquals(FromGuest.Draw(1, 5, from = 0, listOf(1, 2, 3)), hostAgain.sent())
    }

    @Test
    fun whatAGuestDrewTooLateIsSentAgainOnceTheSheetIsTheirsAgain() = runTest {
        val guest = Guest()
        val (host, line) = connectedLines()
        backgroundScope.launch { guest.stay("Bea", key = null, patience = 1.minutes) { follow -> follow(line) } }

        suspend fun show(version: Int, draws: Int?) {
            host.send(FromHost.Showing(match = 1, version, offeredSince = version, emptySet(), null, TableView(emptyList(), draws = draws), emptyList()).written())
            runCurrent()
        }

        host.send(FromHost.Seated("Countdown", listOf("Ann", "Bea"), Seat(1), key = "k", match = 1).written())
        show(version = 0, draws = 5)
        val link = checkNotNull(guest.visit.value.place?.link)
        link.draw(5, listOf(1, 2))
        show(version = 1, draws = null)
        show(version = 2, draws = 5)

        val sent = host.incoming.mapNotNull { readFromGuest(it) as? FromGuest.Draw }.take(2).toList()
        assertEquals(List(2) { FromGuest.Draw(1, 5, from = 0, listOf(1, 2)) }, sent)
    }
}
