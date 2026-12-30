package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private var now = Instant.fromEpochSeconds(0)
    private var visits = Visits(store, { now })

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
        val job = backgroundScope.launch { visited.stay("Bea", 30.seconds, over, over as? Neighborhood ?: neighborhood, kept) }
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
    fun aGuestLeavesATableForAGameThatItsAppHasNot() = atAnnsTable {
        visits = Visits(store, { now }, have = { game, _ -> game != Countdown.name })

        val bea = visit()

        assertEquals(Parting.OTHER_VERSION, bea.now.parted)
        assertEquals("so that the app can say which it lacks", Countdown.name, bea.now.lacks)
        assertEquals(emptyList<Stay>(), kept.stays)
        assertEquals(listOf("Ann"), ann.place.first { it.players.size == 1 }.players)
    }

    @Test
    fun aGuestWhoLeftAGameGetsItsSeatBackByVisitingAgain() = comesBack { bea -> bea.job.cancelAndJoin() }

    @Test
    fun aGuestWhoGaveUpReconnectingGetsItsSeatBackByVisitingAgain() = comesBack { bea ->
        goOutOfRange()
        advanceTimeBy(31.seconds)
        assertEquals(Parting.LOST, bea.now.parted)

        val tooSoon = visit()
        advanceTimeBy(7.seconds)
        assertEquals("a seat is not lost by asking for it too soon", Parting.LOST, tooSoon.now.parted)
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

        losesTheTable()
        val far = visitByInvite(ann, internet)
        assertEquals(key, far.now.key)

        far.job.cancelAndJoin()
        val near = visit()
        assertEquals(key, near.now.key)
        assertEquals(found(), near.table.table)
    }

    private suspend fun TestScope.visitByInvite(table: HostedTable, internet: TestInternet): Visiting {
        backgroundScope.launch { table.invite(internet) }
        runCurrent()

        return visit(internet.tableAt((table.invitation.value as Invitation.Open).code)!!, over = internet)
    }

    /** Bea plays by an invite, which no longer leads to the table once she is on its host's own Wi-Fi, and comes [back]. */
    private fun joinsTheHostsWifi(back: suspend TestScope.(Visiting, TestInternet) -> Visiting) = atAnnsTable {
        val internet = TestInternet()
        val bea = visitByInvite(ann, internet)
        seatCy()
        ann.deal()
        runCurrent()
        val key = bea.now.key
        internet.goOutOfRange()
        runCurrent()

        val seated = back(bea, internet).now

        assertEquals(listOf(key, Seat(1), false), seated.run { listOf(this.key, place?.seat, returning) })
    }

    private fun neverAnswered(internet: TestInternet) = object : Route by internet {
        override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = awaitCancellation()
    }

    @Test
    fun aGuestFromElsewhereWhoJoinsTheHostsWifiIsBackByItself() = joinsTheHostsWifi { bea, _ ->
        advanceTimeBy(5.seconds)
        bea
    }

    @Test
    fun aGuestFromElsewhereWhoJoinsTheHostsWifiGetsItsSeatBackByRejoining() = joinsTheHostsWifi { bea, internet ->
        reopens(bea)
        visit(visits.rejoinable.first(), over = internet).also { advanceTimeBy(3.seconds) }
    }

    /** Whether the table that may hold Bea's seat was live at each look, from the first on. */
    private suspend fun TestScope.looks(internet: Route): List<Boolean> {
        val looks = mutableListOf<Boolean>()
        val held = checkNotNull(visits.rejoinable.first())
        backgroundScope.launch { held.isLive(internet, neighborhood).toList(looks) }
        runCurrent()

        return looks
    }

    @Test
    fun aTableIsLiveForAsLongAsItCanBeReachedAndLookingTakesNoSeat() = atAnnsTable {
        val bea = visit()
        seatCy()
        ann.deal()
        runCurrent()
        bea.job.cancelAndJoin()
        runCurrent()

        val looks = looks(TestInternet())
        assertEquals(setOf(Seat(1)), ann.place.first().away)

        goOutOfRange()
        advanceTimeBy(3.seconds)
        neighborhood.cannotReach = false
        advanceTimeBy(2.seconds)

        assertEquals(listOf(true, false, true), looks)
    }

    @Test
    fun aTableIsLiveOnItsHostsWifiThoughItsInviteLeadsNowhere() = atAnnsTable {
        val internet = TestInternet()
        val bea = visitByInvite(ann, internet)
        seatCy()
        ann.deal()
        runCurrent()
        bea.job.cancelAndJoin()
        internet.goOutOfRange()

        val looks = looks(internet)
        advanceTimeBy(3.seconds)
        assertTrue(looks.last())

        goOutOfRange()
        advanceTimeBy(3.seconds)
        assertFalse(looks.last())
    }

    @Test
    fun aTableFoundNearbyIsLiveHoweverSoonItsInviteFails() = atAnnsTable {
        val bea = visitByInvite(ann, TestInternet())
        seatCy()
        ann.deal()
        runCurrent()
        bea.job.cancelAndJoin()
        val offline = object : Route by TestInternet() {
            override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = throw IOException("No internet")
        }

        val looks = looks(offline)
        advanceTimeBy(3.seconds)

        assertTrue(looks.last())
    }

    @Test
    fun aGuestIsBackNearbyAtOnceWhereItsInviteIsNeverAnswered() = joinsTheHostsWifi { bea, internet ->
        bea.job.cancelAndJoin()
        visit(visits.rejoinable.first(), over = neverAnswered(internet))
    }

    @Test
    fun aGuestIsBackNearbyByItsSecondTryThereWhileItsInviteIsNeverAnswered() = joinsTheHostsWifi { bea, internet ->
        bea.job.cancelAndJoin()
        neighborhood.cannotReach = true
        visit(visits.rejoinable.first(), over = neverAnswered(internet)).also {
            neighborhood.cannotReach = false
            advanceTimeBy(2.seconds)
        }
    }

    @Test
    fun aGuestWithASeatAtOneTableGetsBackTheOneItHasAtAnotherByTypingItsAddress() = atAnnsTable {
        val bob = HostedTable(Countdown, "Bob", Rules.DEFAULT, seeds = { 0 })
        val bea = visit(typed())
        seatCy()
        ann.deal()
        runCurrent()
        bea.job.cancelAndJoin()
        open(bob)
        visit(neighborhood.tables.first().last())
        bob.deal()
        runCurrent()

        assertEquals(bea.now.key, visit(typed()).now.key)
    }

    @Test
    fun aGuestWithNoSeatIsNotLedByAnInviteToAnotherTableOfThatHostsName() = atAnnsTable {
        val invite = OpenTable("invite", Sign("Ann"), far = true)

        val bea = visit(invite, over = TestInternet())
        advanceTimeBy(7.seconds)

        assertEquals(Parting.UNREACHABLE, bea.now.parted)
    }

    @Test
    fun aGuestFromElsewhereWhoJoinsTheHostsWifiGetsItsSeatBackByFindingTheTable() = joinsTheHostsWifi { bea, _ ->
        bea.job.cancelAndJoin()
        visit()
    }

    @Test
    fun aGuestFromElsewhereWhoJoinsTheHostsWifiGetsItsSeatBackByTyping() = joinsTheHostsWifi { bea, _ ->
        bea.job.cancelAndJoin()
        visit(typed())
    }

    @Test
    fun aGuestIsKnownNearbyByTheLastSeatItsHostGaveItNotAnEarlierOneAtThatAddress() = atAnnsTable {
        val address = found().at
        visit()
        ann.leave()
        runCurrent()

        val again = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 })
        open(again)
        val bea = visitByInvite(again, TestInternet())
        seatCy()
        again.deal()
        runCurrent()
        bea.job.cancelAndJoin()

        now += 1.minutes

        assertEquals(bea.now.key, visit(found().copy(at = address)).now.key)

        now += 1.minutes
        again.gather()
        runCurrent()
        assertNull("back in the lobby", visits.rejoinable.first())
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

        now += 7.hours
        assertNull("the next day", offered())
        now = Instant.fromEpochSeconds(0)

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
        visits = Visits(store, { now })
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

        val bea = visit()
        advanceTimeBy(7.seconds)

        assertEquals(Parting.UNREACHABLE, bea.now.parted)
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
