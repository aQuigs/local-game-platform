package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A phone that visits Ann's table, on a clock that only a test moves. */
@OptIn(ExperimentalCoroutinesApi::class)
class VisitedTableTest {
    private val neighborhood = TestNeighborhood()
    private val kept = TestPresence()
    private val ann = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 })
    private val visits = Visits()

    private class Visiting(val table: VisitedTable, val job: Job) {
        val now get() = table.visit.value
    }

    private fun atAnnsTable(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch { ann.stay(neighborhood, TestPresence()) }
        runCurrent()

        test()
    }

    private suspend fun found(): OpenTable = neighborhood.tables.first().single()

    private fun typed(): OpenTable = neighborhood.tableAt(ann.typed.value.single())!!

    private suspend fun TestScope.visit(table: OpenTable? = null, over: Neighborhood = neighborhood): Visiting {
        val visited = visits.to(table ?: found())
        val job = backgroundScope.launch { visited.stay("Bea", 30.seconds, over, kept) }
        runCurrent()

        return Visiting(visited, job)
    }

    /** Someone else at the table, so that a game goes on being dealt when Bea is not there. */
    private suspend fun TestScope.seatCy() {
        backgroundScope.visit(neighborhood, found(), "Cy").first.place()
    }

    private suspend fun TestScope.goOutOfRange() {
        neighborhood.goOutOfRange()
        runCurrent()
    }

    @Test
    fun aGuestIsKeptAtTheTableUntilItLeavesAndThenHasNoSeatThere() = atAnnsTable {
        val bea = visit()
        assertEquals(listOf("Ann", "Bea"), bea.now.place?.players)
        assertEquals(listOf(Stay.Visiting(found())), kept.stays)

        bea.job.cancelAndJoin()

        assertEquals(emptyList<Stay>(), kept.stays)
        assertEquals(listOf("Ann"), ann.place.first { it.players.size == 1 }.players)
    }

    @Test
    fun aGuestIsKeptAtTheTableWhileItIsReconnectingAndNoLongerOnceItHasGivenUp() = atAnnsTable {
        val bea = visit()

        goOutOfRange()
        assertTrue(bea.now.returning)
        assertEquals(listOf(Stay.Visiting(found())), kept.stays)

        advanceTimeBy(31.seconds)
        assertEquals(Parting.LOST, bea.now.parted)
        assertEquals(emptyList<Stay>(), kept.stays)
    }

    @Test
    fun aGuestWhoIsTurnedAwayIsKeptAtNothing() = atAnnsTable {
        seatCy()
        ann.deal()

        assertEquals(Parting.UNDER_WAY, visit().now.parted)
        assertEquals(emptyList<Stay>(), kept.stays)
    }

    @Test
    fun aGuestWhoLeftAGameGetsItsSeatBackByVisitingAgain() = comesBack { bea -> bea.job.cancelAndJoin() }

    @Test
    fun aGuestWhoGaveUpReconnectingGetsItsSeatBackByVisitingAgain() = comesBack { bea ->
        goOutOfRange()
        advanceTimeBy(31.seconds)
        assertEquals(Parting.LOST, bea.now.parted)

        assertEquals("a seat is not lost by asking for it too soon", Parting.LOST, visit().now.parted)
        neighborhood.cannotReach = false
    }

    @Test
    fun aGuestWhoCameByTypingGetsItsSeatBackByFindingTheTable() = comesBack(by = ::typed) { losesTheTable() }

    @Test
    fun aGuestWhoCameByFindingTheTableGetsItsSeatBackByTyping() = comesBack(backBy = ::typed) { losesTheTable() }

    @Test
    fun aGuestGetsItsSeatBackAtATableThatHasMoved() = atAnnsTable {
        val key = checkNotNull(visit().now.key)

        assertEquals(key, visits.to(found().copy(at = "10.0.0.9")).key)
    }

    private suspend fun TestScope.losesTheTable() {
        goOutOfRange()
        advanceTimeBy(31.seconds)
        neighborhood.cannotReach = false
    }

    private fun comesBack(by: suspend () -> OpenTable = ::found, backBy: suspend () -> OpenTable = ::found, go: suspend TestScope.(Visiting) -> Unit) = atAnnsTable {
        val bea = visit(by())
        seatCy()
        ann.deal()
        runCurrent()

        go(bea)
        val back = visit(backBy())

        assertEquals(Seat(1), back.now.place?.seat)
        assertNotNull(back.now.place?.link)
    }

    @Test
    fun aHostNearbyCannotSendAGuestElsewhere() = runTest {
        val room = Room(Countdown, host = "Ann")
        backgroundScope.launch { neighborhood.open(MutableStateFlow(Sign("Ann", Countdown.name)), { room.serve(it, flowOf("10.0.0.9")) }) { awaitCancellation() } }
        runCurrent()

        val bea = visit()

        assertNotNull(bea.now.place)
        assertEquals(found(), bea.table.asked)
    }

    @Test
    fun aTableNeverSatAtIsUnreachable() = atAnnsTable {
        neighborhood.cannotReach = true

        assertEquals(Parting.UNREACHABLE, visit().now.parted)
        assertEquals(emptyList<Stay>(), kept.stays)
    }

    @Test
    fun aTableThatWasTypedGoesByItsHostsSignOnceThatIsKnown() = atAnnsTable {
        val typed = typed()
        assertNull(typed.sign)

        val known = visit(typed).table.table

        assertEquals(typed.copy(sign = Sign("Ann", "Countdown")), known)
    }

    @Test
    fun aLineThatFailsOnceTheHostHasSaidWhyLeavesTheReasonStanding() = atAnnsTable {
        val failsAsItCloses = object : Neighborhood by neighborhood {
            override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T {
                neighborhood.visit(table, visit)
                throw IOException("the line failed as it was closed")
            }
        }
        seatCy()
        ann.deal()

        assertEquals(Parting.UNDER_WAY, visit(over = failsAsItCloses).now.parted)
    }
}
