package com.sqftware.gamenight.platform

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A host and its guests, each as it would be on a device of its own, with lines that have no network under them. */
class RoomTest {
    private val wire = Wire(version = 1, Int.serializer(), Int.serializer())

    // Countdown gives the first turn to the seat its seed names, so a test chooses who starts
    private var firstTurn = Seat(0)
    private val room = Room(Countdown, wire, host = "Ann", seeds = { firstTurn.index.toLong() })

    private fun TestScope.join(name: String, key: String? = null, through: (Connection) -> Connection = { it }) =
        backgroundScope.join(room, wire, name, key, through)

    /** A line that never finishes closing, as one to a phone gone out of range may not. */
    private class NeverCloses(line: Connection) : Connection by line {
        override suspend fun close() = awaitCancellation()
    }

    /** A line whose other end goes on being heard after this end closed it. */
    private class StaysOpen(line: Connection) : Connection by line {
        override suspend fun close() = Unit
    }

    /** A line whose other end has stopped listening, so that nothing sent on it gets through. */
    private class NeverSends(line: Connection) : Connection by line {
        override suspend fun send(message: String) = awaitCancellation()
    }

    private suspend fun SeatLink<Int, Int>.showing(view: Int) = snapshots.first { it.view == view }

    @Test
    fun aGuestIsSeatedAfterTheHostAndEveryoneLearnsWhoIsAtTheTable() = runTest {
        val bea = join("Bea")

        assertEquals(Place<Int, Int>(listOf("Ann", "Bea"), Seat(1), link = null), bea.place())
        assertEquals(Place<Int, Int>(listOf("Ann", "Bea"), Seat(0), link = null), room.place.first { it.players.size == 2 })

        val cy = join("  Cy  ")

        assertEquals(Seat(2), cy.place().seat)
        assertEquals(listOf("Ann", "Bea", "Cy"), bea.guest.visit.first { it.place?.players?.size == 3 }.place?.players)
    }

    @Test
    fun aNameIsShownOnOneShortLineHoweverItArrives() = runTest {
        val grin = "\uD83D\uDE00"

        assertEquals("Bea Bee", join("  Bea\n\u2028\u2029 Bee\u0000 ").place().players[1])
        assertEquals("x".repeat(23) + grin, join("x".repeat(23) + grin + grin).place().players[2])

        assertEquals("?", Room(Countdown, wire, host = " \n ").place.first().players.single())
    }

    @Test
    fun aGuestWhoLeavesBeforeTheDealGivesUpItsSeatAndThoseAfterMoveUp() = runTest {
        val bea = join("Bea")
        val cy = join("Cy")
        cy.guest.visit.first { it.place?.seat == Seat(2) }

        bea.guestEnd.close()

        assertEquals(Place<Int, Int>(listOf("Ann", "Cy"), Seat(1), link = null), cy.guest.visit.first { it.place?.seat == Seat(1) }.place)
        assertEquals(Parting.LOST, bea.parted())
    }

    @Test
    fun aFullTableTurnsAGuestAway() = runTest {
        join("Bea").place()
        join("Cy").place()

        assertEquals(Parting.FULL, join("Dee").parted())
        assertEquals(3, room.place.first().players.size)
    }

    @Test
    fun aGuestWhoseAppSpeaksAnotherVersionIsTurnedAway() = runTest {
        val bea = join("Bea").also { it.place() }

        for (join in listOf("""{"type":"join","protocol":0,"wire":1,"name":"Old"}""", """{"type":"join","protocol":1,"wire":2,"name":"New"}""")) {
            val (hostEnd, guestEnd) = connectedLines()
            backgroundScope.launch { room.serve(hostEnd) }

            guestEnd.send(join)

            assertEquals(FromHost.Parted(Parting.OTHER_VERSION), readFromHost(guestEnd.incoming.first()))
        }
        assertEquals(listOf("Ann", "Bea"), bea.place().players)
    }

    @Test
    fun aLineThatWasTurnedAwayIsNotListenedToAgain() = runTest {
        val (hostEnd, guestEnd) = connectedLines()
        val serving = backgroundScope.launch { room.serve(StaysOpen(hostEnd)) }

        guestEnd.send("""{"type":"join","protocol":0,"wire":1,"name":"Old"}""")
        guestEnd.send("""{"type":"join","protocol":1,"wire":1,"name":"Sly"}""")
        serving.join()

        assertEquals(listOf("Ann"), room.place.first().players)
    }

    @Test
    fun aDealNeedsAsManyPlayersAsTheGameTakes() = runTest {
        assertFalse(room.deal(Rules.DEFAULT))

        join("Bea").place()

        assertTrue(room.deal(Rules.DEFAULT))
    }

    @Test
    fun aDealReachesEveryGuestAndAMoveByAnyoneIsSeenByAll() = runTest {
        val bea = join("Bea").also { it.place() }
        room.deal(Rules.DEFAULT)
        val ann = room.hostLink()
        val beas = bea.link()
        assertEquals(emptyList<Int>(), beas.showing(10).moves)

        ann.play(2, seen = 0)
        assertEquals(listOf(1, 2), beas.showing(8).moves)

        beas.play(1, seen = beas.showing(8).version)
        assertEquals(setOf(Seat(0)), ann.showing(7).toAct)
    }

    @Test
    fun onlyALegalMoveInTheGameBeingPlayedChangesAnything() = runTest {
        val bea = join("Bea").also { it.place() }
        firstTurn = Seat(1)
        room.deal(Rules.DEFAULT.with(Countdown.startOption, 5))
        val ann = room.hostLink()
        val beas = bea.link()
        val start = beas.snapshots.first { it.moves.isNotEmpty() }

        bea.guestEnd.send("not a message at all")
        bea.guestEnd.send("""{"type":"play","match":7,"seen":${start.version},"move":1}""")
        bea.guestEnd.send("""{"type":"play","match":1,"seen":${start.version},"move":"two"}""")
        bea.guestEnd.send("""{"type":"play","match":1,"seen":${start.version},"move":3}""")
        beas.play(2, seen = start.version)

        // Messages are read in the order sent, and the count can only have gone from 5 to 3 in one move if the four before
        // the last were turned down
        assertEquals(1, ann.showing(3).version)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aGuestCannotMoveForAnotherSeat() = runTest {
        val bea = join("Bea").also { it.place() }
        room.deal(Rules.DEFAULT)

        // It is the host's turn, and a move the host could make arrives on a guest's line
        bea.link().play(1, seen = 0)
        runCurrent()

        assertEquals(0, room.hostLink().snapshots.first().version)
    }

    @Test
    fun aGuestWhoseLineDropsMidGameKeepsItsSeatAndComesBackToItWithItsKey() = runTest {
        val bea = join("Bea").also { it.place() }
        val key = bea.guest.visit.value.key
        room.deal(Rules.DEFAULT)
        val ann = room.hostLink()
        bea.link()

        bea.guestEnd.close()
        bea.parted()
        ann.play(2, seen = 0)

        assertEquals(Parting.UNDER_WAY, join("Stranger").parted())
        assertEquals(Parting.UNDER_WAY, join("Bea", key = "a guess").parted())

        val back = join("Bea again", key)

        assertEquals(Place(listOf("Ann", "Bea"), Seat(1), back.link()), back.place())
        assertEquals(listOf(1, 2), back.link().showing(8).moves)
    }

    @Test
    fun aGuestComesBackAtOnceThoughItsOldLineNeverFinishesClosing() = runTest {
        val bea = join("Bea", through = ::NeverCloses).also { it.place() }
        val key = bea.guest.visit.value.key
        room.deal(Rules.DEFAULT)
        bea.link()

        val back = join("Bea", key)
        assertEquals(10, back.link().snapshots.first().view)

        // The old line's end, however it comes, takes nothing from the guest who is back
        bea.serving.cancelAndJoin()
        room.hostLink().play(2, seen = 0)
        assertEquals(listOf(1, 2), back.link().showing(8).moves)

        // And the seat is still the guest's to give up, when the line it is on now goes too
        back.guestEnd.close()
        back.serving.join()
        room.gather()
        assertEquals(listOf("Ann"), room.place.first().players)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aLineThatLosesItsSeatToANewOneIsClosedEvenIfTheNewOneGoesDownAtOnce() = runTest {
        val bea = join("Bea").also { it.place() }
        room.deal(Rules.DEFAULT)

        val (hostEnd, guestEnd) = connectedLines()
        guestEnd.send(FromGuest.Join(PROTOCOL, wire.version, "Bea", bea.guest.visit.value.key).written())
        guestEnd.close()
        room.serve(hostEnd)
        runCurrent()

        assertEquals(Parting.LOST, bea.guest.visit.value.parted)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aLineThatHasLostItsSeatToANewOneCannotMoveForIt() = runTest {
        val bea = join("Bea", through = ::StaysOpen).also { it.place() }
        firstTurn = Seat(1)
        room.deal(Rules.DEFAULT)
        val old = bea.link()
        join("Bea", bea.guest.visit.value.key).link()

        old.play(1, seen = 0)
        runCurrent()

        assertEquals(0, room.hostLink().snapshots.first().version)
    }

    @Test
    fun aGuestWhoHasStoppedListeningHoldsNobodyElseUp() = runTest {
        join("Bea", through = ::NeverSends)
        val cy = join("Cy")
        assertEquals(listOf("Ann", "Bea", "Cy"), cy.guest.visit.first { it.place?.players?.size == 3 }.place?.players)

        room.deal(Rules.DEFAULT)
        room.hostLink().play(2, seen = 0)
        assertEquals(setOf(Seat(1)), cy.link().showing(8).toAct)

        room.close()
        assertEquals(Parting.ENDED, cy.parted())
    }

    @Test
    fun aMoveMadeInAGameThatWasPutAwayCannotTouchTheNextOne() = runTest {
        val bea = join("Bea").also { it.place() }
        firstTurn = Seat(1)
        room.deal(Rules.DEFAULT)
        val old = bea.link()

        room.gather()
        room.deal(Rules.DEFAULT)
        val new = bea.link { it !== old }
        old.play(1, seen = 0)
        new.play(2, seen = 0)

        assertEquals(1, room.hostLink().showing(8).version)
    }

    @Test
    fun aGuestMovedUpASeatBetweenGamesPlaysTheNextFromItsNewSeat() = runTest {
        val bea = join("Bea").also { it.place() }
        val cy = join("Cy").also { it.place() }
        room.deal(Rules.DEFAULT)
        val old = cy.link()
        bea.guestEnd.close()
        bea.serving.join()

        // Put away and dealt in one breath, so that a guest hears only of the new game and never of the table between
        room.gather()
        room.deal(Rules.DEFAULT)
        val new = cy.link { it !== old }

        assertEquals(Seat(1), new.seat)
        assertEquals(Place(listOf("Ann", "Cy"), Seat(1), new), cy.guest.visit.value.place)
    }

    @Test
    fun dealingAgainStartsANewGameThatMovesInTheOldOneCannotTouch() = runTest {
        val bea = join("Bea").also { it.place() }
        firstTurn = Seat(1)
        room.deal(Rules.DEFAULT)
        val old = bea.link()

        room.deal(Rules.DEFAULT)
        val new = bea.link { it !== old }
        old.play(1, seen = 0)
        new.play(2, seen = 0)

        // Had the move on the old game's line been played, the count would have passed through 9
        assertEquals(1, room.hostLink().showing(8).version)
    }

    @Test
    fun gatheringPutsTheGameAwayAndLetsTheTableChange() = runTest {
        val bea = join("Bea").also { it.place() }
        room.deal(Rules.DEFAULT)
        bea.link()

        room.gather()

        assertNull(bea.guest.visit.first { it.place?.link == null }.place?.link)
        assertEquals(Seat(2), join("Cy").place().seat)
    }

    @Test
    fun closingTheTableClosesALineThatNeverAskedForASeat() = runTest {
        val (hostEnd, _) = connectedLines()
        val serving = backgroundScope.launch { room.serve(hostEnd) }

        room.close()

        serving.join()
    }

    @Test
    fun closingTheTableSendsEveryoneHomeAndLetsNobodyIn() = runTest {
        val bea = join("Bea").also { it.place() }

        room.close()

        assertEquals(Parting.ENDED, bea.parted())
        assertEquals(Parting.ENDED, join("Cy").parted())
        assertEquals(listOf("Ann"), room.place.first().players)
    }
}
