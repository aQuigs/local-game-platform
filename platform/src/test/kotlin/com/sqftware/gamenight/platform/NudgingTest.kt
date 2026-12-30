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

    /** Whose host is Ann, and where the seat numbered [first] is to act first. */
    private fun TestScope.room(first: Seat = ann) = Room(Countdown, host = "Ann", seeds = { first.index.toLong() }, pace = paced)

    private suspend fun TestScope.seated(room: Room, name: String, key: String? = null) = backgroundScope.join(room, name, key).also { it.place() }

    private fun TestScope.settle() = advanceTimeBy(1_000)

    private suspend fun SeatLink.nudged() = nudges.first().filterValues { it != null }

    private suspend fun SeatLink.take() = take(1, seen = snapshots.first().version)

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

        links[0].take()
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
    fun oneWhoHasActedSinceIsNoLongerSaidToBeNudgedNorNudgedAgainUntilTheWhileIsUp() = runTest {
        val room = room()
        val guest = seated(room, "Bea")
        room.deal()
        val (host, bea) = room.hostLink() to guest.link()
        val heard = heardBy(host)
        settle()

        bea.nudge()
        settle()
        for (link in listOf(host, bea)) {
            link.take()
            settle()
        }
        bea.nudge()
        settle()
        assertEquals("with the game waiting on them again", setOf(this@NudgingTest.bea), bea.nudges.first().keys)
        assertEquals(listOf(this@NudgingTest.bea), heard)

        advanceTimeBy(BETWEEN_NUDGES)
        assertEquals(mapOf(ann to null, this@NudgingTest.bea to null), bea.nudges.first())
    }

    @Test
    fun oneWhoDropsAndComesBackIsNotNudgedAgainAnySooner() = runTest {
        val room = room(first = bea)
        val guest = seated(room, "Bea")
        room.deal()
        val host = room.hostLink()
        settle()
        host.nudge()
        settle()

        guest.guestEnd.close()
        settle()
        val again = seated(room, "Bea", guest.guest.visit.value.key).link()
        val heard = heardBy(again)
        settle()
        host.nudge()
        settle()
        assertEquals("nor hears it anew", emptyList<Seat>(), heard)
        assertEquals(mapOf(bea to ann), host.nudged())

        advanceTimeBy(BETWEEN_NUDGES)
        host.nudge()
        settle()
        assertEquals(listOf(ann), heard)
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
