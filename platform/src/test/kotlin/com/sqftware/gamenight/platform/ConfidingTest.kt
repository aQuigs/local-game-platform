package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConfidingTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val toAnn = setOf(ann)
    private val toBea = setOf(bea)

    /** Counting down from 10, where the first two confide in each other while what is left is even. */
    private val whispering = object : Game<Countdown.State> by Countdown {
        override fun view(state: Countdown.State, seat: Seat) =
            Countdown.view(state, seat).copy(confides = (setOf(ann, bea) - seat).takeIf { state.left % 2 == 0 && it.size == 1 }.orEmpty())
    }
    private val room = Room(whispering, host = "Ann", seeds = { 0 })

    private suspend fun TestScope.seated(name: String, key: String? = null) = backgroundScope.join(room, name, key).also { it.place() }

    /** Longer than any line is kept waiting for more. */
    private fun TestScope.settle() = advanceTimeBy(1_000)

    private suspend fun SeatLink.said() = confidences.first()?.map { it.by to it.text }

    private suspend fun SeatLink.take(count: Int) = take(count, seen = snapshots.first().version)

    @Test
    fun whatASeatSaysInPrivateIsHeardByThoseItConfidesInAlone() = runTest {
        val guests = listOf("Bea", "Cy").map { seated(it) }
        room.deal()
        val (bea, cy) = guests.map { it.link() }
        val watcher = seated("Dee")
        val host = room.hostLink()

        host.confide("Psst", toBea)
        bea.confide("  What?\n", toAnn)
        cy.confide("Me too", toAnn)
        watcher.link().confide("And me", toAnn)
        settle()

        val heard = listOf(ann to "Psst", this@ConfidingTest.bea to "What?")
        assertEquals(listOf(heard, heard, null, null), listOf(host, bea, cy, watcher.link()).map { it.said() })
        assertEquals(emptyList<Remark>(), room.chat.remarks.value)
        for (other in listOf(guests[1], watcher)) assertFalse(other.hostEnd.sent.any { "Psst" in it || "confided" in it })
        assertFalse(host.log!!.any { "Psst" in it })
    }

    @Test
    fun whatComesOnceItHasClosedOrForAnotherGameOrForOthersIsHeardByNobody() = runTest {
        val bea = seated("Bea")
        room.deal()
        val (host, link) = room.hostLink() to bea.link()
        host.confide("Psst", toBea)
        settle()

        host.take(1)
        settle()
        assertEquals(listOf(null, null), listOf(host, link).map { it.said() })
        link.confide("Too late", toAnn)
        host.confide("Me too", toBea)
        settle()

        link.take(1)
        settle()
        val dealt = bea.hostEnd.sent.firstNotNullOf { (readFromHost(it) as? FromHost.Showing)?.match }
        host.confide("Nor this", setOf(Seat(2)))
        for ((match, to) in listOf(dealt + 1 to toAnn, dealt to setOf(Seat(2)), dealt to setOf(ann, Seat(2)))) bea.guestEnd.send(FromGuest.Confide(match, "Not this one", to).written())
        settle()
        assertEquals(8, link.snapshots.first().left)
        assertEquals("as they had it before", List(2) { listOf(ann to "Psst") }, listOf(host, link).map { it.said() })
        assertEquals(emptyList<Remark>(), room.chat.remarks.value)
    }

    @Test
    fun aGuestThatComesBackHearsWhatItMissed() = runTest {
        val bea = seated("Bea")
        room.deal()
        room.hostLink().confide("Psst", toBea)
        bea.link().confidences.first { it?.size == 1 }

        bea.guestEnd.close()
        room.place.first { it.away == setOf(this@ConfidingTest.bea) }
        room.hostLink().confide("Still there?", toBea)

        val again = seated("Bea", bea.guest.visit.value.key).link()
        assertEquals(listOf(1, 2), again.confidences.first { !it.isNullOrEmpty() }?.map { it.number })
    }

    @Test
    fun theNextGameStartsWithNothingSaid() = runTest {
        val bea = seated("Bea")
        room.deal()
        val first = bea.link()
        room.hostLink().confide("Psst", toBea)
        settle()

        room.deal()
        val next = bea.link { it !== first }
        assertNull(next.said())
        settle()
        assertEquals(emptyList<Confidence>(), next.confidences.first())
    }
}
