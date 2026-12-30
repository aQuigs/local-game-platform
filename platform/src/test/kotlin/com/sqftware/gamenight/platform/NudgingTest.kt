package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Seat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NudgingTest {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cy = Seat(2)

    /** Where Ann is first to take her turn. */
    private fun TestScope.room() = Room(Countdown, host = "Ann", seeds = { 0 }, pace = paced)

    private suspend fun TestScope.seated(room: Room, name: String) = backgroundScope.join(room, name).also { it.place() }

    private fun TestScope.settle() = advanceTimeBy(1_000)

    private suspend fun SeatLink.nudged() = nudges.first().filterValues { it != null }

    /** Who nudges this seat from now on. */
    private fun TestScope.heardBy(link: SeatLink) = mutableListOf<Seat>().also { heard -> backgroundScope.launch { link.nudgedBy.collect { heard += it } } }

    @Test
    fun whoeverTheGameWaitsOnHearsWhoNudgesThemAndEveryoneIsShownThatTheyWere() = runTest {
        val room = room()
        val guests = listOf("Bea", "Cy").map { seated(room, it) }
        room.deal()
        val links = listOf(room.hostLink()) + guests.map { it.link() }
        settle()
        val heard = links.map { heardBy(it) }
        settle()
        assertEquals(List(3) { mapOf(ann to null, bea to null, cy to null) }, links.map { it.nudges.first() })

        links[1].nudge()
        settle()
        assertEquals(listOf(listOf(bea), emptyList(), emptyList()), heard)
        assertEquals(List(3) { mapOf(ann to bea) }, links.map { it.nudged() })

        links[0].take(1, seen = links[0].snapshots.first().version)
        settle()
        links[0].nudge()
        settle()
        assertEquals("over a line", listOf(listOf(bea), listOf(ann), emptyList()), heard)
    }

    @Test
    fun nobodyIsNudgedAgainForAWhileWhoeverDoes() = runTest {
        val room = room()
        val (bea, cy) = listOf("Bea", "Cy").map { seated(room, it) }
        room.deal()
        val heard = heardBy(room.hostLink())
        settle()

        repeat(5) {
            bea.link().nudge()
            cy.link().nudge()
            settle()
        }
        assertEquals(listOf(this@NudgingTest.bea), heard)

        advanceTimeBy(BETWEEN_NUDGES)
        assertEquals(emptyMap<Seat, Seat?>(), cy.link().nudged())
        cy.link().nudge()
        settle()
        assertEquals(listOf(this@NudgingTest.bea, this@NudgingTest.cy), heard)
    }

    @Test
    fun oneTheGameWaitsOnOrWhoOnlyWatchesNudgesNobody() = runTest {
        val room = room()
        val bea = seated(room, "Bea")
        room.deal()
        val watcher = seated(room, "Dee")
        settle()

        room.hostLink().nudge()
        watcher.link().nudge()
        settle()

        assertEquals(emptyMap<Seat, Seat?>(), bea.link().nudged())
    }

    @Test
    fun aSeatWhoseAppKnowsOfNoNudgesOrWhoseLineIsDownCannotBeNudged() = runTest {
        val room = room()
        val bea = seated(room, "Bea")
        val (hostEnd, guestEnd) = connectedLines()
        backgroundScope.launch { room.serve(hostEnd) }
        guestEnd.send(FromGuest.Join(PROTOCOL, NUDGING - 1, "Cy").written())
        settle()
        room.deal()
        settle()

        assertEquals(setOf(ann, this@NudgingTest.bea), room.hostLink().nudges.first().keys)
        assertFalse(hostEnd.sent.any { "nudges" in it })

        bea.guestEnd.close()
        settle()
        assertEquals(setOf(ann), room.hostLink().nudges.first().keys)
    }
}
