package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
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
    private val store = TestStore()
    private var now = Instant.EPOCH
    private var visits = Visits(store) { now }

    private class Visiting(val table: VisitedTable, val job: Job) {
        val now get() = table.visit.value
    }

    private fun atAnnsTable(test: suspend TestScope.() -> Unit) = runTest {
        open(ann)

        test()
    }

    private fun TestScope.open(table: HostedTable) {
        backgroundScope.launch { table.stay(neighborhood, TestPresence()) }
        runCurrent()
    }

    private suspend fun found(): OpenTable = neighborhood.tables.first().single()

    private fun typed(): OpenTable = neighborhood.tableAt(ann.typed.value.single())!!

    private suspend fun TestScope.visit(table: OpenTable? = null, over: Route = neighborhood): Visiting {
        val visited = visits.to(table ?: found())
        val job = backgroundScope.launch { visited.stay("Bea", 30.seconds, over, kept) }
        runCurrent()

        return Visiting(visited, job)
    }

    /** Someone else at the table, so that a game goes on being dealt when Bea is not there, and by her name one she is turned away from. */
    private suspend fun TestScope.seatCy(name: String = "Cy") {
        backgroundScope.visit(neighborhood, found(), name).first.place()
    }

    /** Opens a table whose guests are told that it has [moved]. */
    private fun TestScope.open(room: Room, moved: Flow<String?>) {
        backgroundScope.launch { neighborhood.open(MutableStateFlow(Sign("Ann", Countdown.name)), { room.serve(it, moved) }) { awaitCancellation() } }
        runCurrent()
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
        seatCy(name = "Bea")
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

        assertEquals(key, visit(found().copy(at = "10.0.0.9")).now.key)
    }

    @Test
    fun aGuestWhoLeavesTheWifiComesBackByAnInviteAndThenNearbyAgain() = atAnnsTable {
        val internet = TestInternet()
        val bea = visit()
        seatCy()
        ann.deal()
        runCurrent()
        val key = checkNotNull(bea.now.key)
        backgroundScope.launch { ann.invite(internet) }
        runCurrent()
        val invite = (ann.invitation.value as Invitation.Open).code

        losesTheTable()
        val far = visit(internet.tableAt(invite)!!, over = internet)
        assertEquals(key, far.now.key)

        far.job.cancelAndJoin()
        val near = visit()
        assertEquals(key, near.now.key)
        assertEquals(found(), near.table.table)
    }

    /** The pass that led here goes stale once its guest has been seated anew, where the key does not. */
    @Test
    fun aGuestWhoCameByAPassComesBackByItsKey() = atAnnsTable {
        visit(found().copy(pass = "stale"))
        seatCy()
        ann.deal()
        runCurrent()
        losesTheTable()

        assertEquals(Seat(1), visit(visits.rejoinable.first()).now.place?.seat)
    }

    @Test
    fun aSeatIsStillOfferedAfterAnInviteToATableItsHostHasClosed() = atAnnsTable {
        visit()
        ann.deal()
        runCurrent()
        losesTheTable()
        val closed = object : Route by TestInternet() {
            override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = throw OldInviteException()
        }

        assertEquals(Parting.OLD_INVITE, visit(OpenTable("old", Sign("Ann", "Countdown"), far = true, at = "old"), over = closed).now.parted)

        assertEquals("Ann", visits.rejoinable.first()?.sign?.host)
    }

    @Test
    fun anAppThatWasKilledMidGameGetsItsSeatBackByRejoining() = comesBack(backBy = { visits.rejoinable.first()!! }) { bea -> reopens(bea) }

    @Test
    fun aSeatIsOfferedOnlyWhileAGameMayBeHoldingIt() = atAnnsTable {
        suspend fun offered() = visits.rejoinable.first()?.sign?.host

        val bea = visit()
        assertNull("in the lobby", offered())

        ann.deal()
        runCurrent()
        assertEquals("Ann", offered())

        bea.job.cancelAndJoin()
        assertEquals("after leaving a game", "Ann", offered())

        neighborhood.cannotReach = true
        visit()
        assertEquals("out of reach of the table", "Ann", offered())

        now += Duration.ofHours(7)
        assertNull("the next day", offered())
        now = Instant.EPOCH

        neighborhood.cannotReach = false
        visit()
        ann.gather()
        runCurrent()
        assertNull("back in the lobby", offered())
    }

    @Test
    fun aSeatIsNoLongerOfferedToOneWhoDroppedAndCameBackToTheLobby() = atAnnsTable {
        visit()
        ann.deal()
        runCurrent()

        goOutOfRange()
        ann.gather()
        neighborhood.cannotReach = false
        advanceTimeBy(5.seconds)

        assertNull(visits.rejoinable.first())
    }

    /** As through a relay, which gives the table a new address each time. */
    @Test
    fun anyInviteThatLedToATableLeadsToWhereItHasMovedEvenAfterTheAppWasKilled() = runTest {
        val room = Room(Countdown, host = "Ann")
        val moved = MutableStateFlow<String?>(null)
        var address = "first"
        val relay = object : Route {
            override fun tableAt(typed: String) = OpenTable(typed, sign = null, far = true, at = "Ann's secret")

            override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T =
                if (table.id == address) neighborhood.visit(found(), visit) else throw IOException("nothing is at ${table.id}")
        }
        open(room, moved)
        suspend fun seatAfterVisiting(invite: OpenTable) = visit(invite, over = relay).run {
            reopens(this)
            now.place?.seat
        }

        val bea = visit(relay.tableAt("first"), over = relay)
        room.deal()
        address = "second"
        moved.value = "second"
        runCurrent()
        reopens(bea)

        assertEquals("by rejoining", Seat(1), seatAfterVisiting(visits.rejoinable.first()!!))
        assertNull("by one it was never at", seatAfterVisiting(relay.tableAt("other")))
        assertEquals("by rejoining after that", Seat(1), seatAfterVisiting(visits.rejoinable.first()!!))
        assertEquals("by the first", Seat(1), seatAfterVisiting(relay.tableAt("first")))
    }

    @Test
    fun aSeatIsNoLongerOfferedOnceItsTableHasClosed() = atAnnsTable {
        val bea = visit()
        ann.deal()
        runCurrent()

        ann.leave()
        runCurrent()

        assertEquals(Parting.ENDED, bea.now.parted)
        assertNull(visits.rejoinable.first())
    }

    @Test
    fun aSeatAtATableItsHostClosedMidGameIsStillGoodIfThatGameGoesOn() = runTest {
        val saved = SavedGames(TestJournals(), listOf(Countdown))
        val closed = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 }, saved = saved)
        open(closed)
        val bea = visit()
        closed.deal()
        runCurrent()
        closed.leave()
        runCurrent()
        assertEquals(Parting.ENDED, bea.now.parted)
        reopens(bea)

        val again = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 }, saved = saved)
        again.resume(checkNotNull(saved.resume(saved.unfinished().single())))
        open(again)

        val back = visit().now.place
        assertEquals(Seat(1), back?.seat)
        assertNotNull(back?.link)
    }

    /** The app starts again with only what it has stored, which is read before the visit that was killed can tidy up. */
    private suspend fun reopens(bea: Visiting) {
        visits = Visits(store) { now }
        bea.job.cancelAndJoin()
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
        open(room, moved = flowOf("10.0.0.9"))

        val bea = visit()

        assertNotNull(bea.now.place)
        assertEquals(found(), bea.table.table)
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
        seatCy(name = "Bea")
        ann.deal()

        assertEquals(Parting.UNDER_WAY, visit(over = failsAsItCloses).now.parted)
    }
}
