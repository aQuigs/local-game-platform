package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Rules
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HostedTableTest {
    private val neighborhood = TestNeighborhood()
    private val kept = TestPresence()
    private val table = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 })

    private fun TestScope.open(): Job = backgroundScope.launch { table.stay(neighborhood, kept) }.also { runCurrent() }

    private suspend fun TestScope.seated() =
        backgroundScope.visit(neighborhood, neighborhood.tables.first().single(), "Bea").also { (bea) -> bea.place() }

    @Test
    fun aTableIsOpenAndItsHostKeptAtItUntilTheyLeave() = runTest {
        val hosting = open()
        assertEquals(Sign("Ann", "Countdown"), neighborhood.tables.first().single().sign)
        assertNotNull(neighborhood.tableAt(table.typed.value.single()))
        assertEquals(listOf(Stay.Hosting), kept.stays)

        table.leave()
        hosting.join()
        assertEquals(emptyList<OpenTable>(), neighborhood.tables.first())
        assertEquals(emptyList<Stay>(), kept.stays)
    }

    @Test
    fun guestsAreToldTheTableHasEndedWhenTheirHostLeaves() = guestsAreToldTheTableHasEnded { table.leave() }

    @Test
    fun guestsAreToldTheTableHasEndedWhenTheirHostsAppIsPutAway() = guestsAreToldTheTableHasEnded { hosting -> hosting.cancel() }

    private fun guestsAreToldTheTableHasEnded(go: (hosting: Job) -> Unit) = runTest {
        val hosting = open()
        val (bea) = seated()

        go(hosting)

        assertEquals(Parting.ENDED, bea.parted())
        hosting.join()
        assertEquals(emptyList<Stay>(), kept.stays)
    }

    @Test
    fun aHostWhoseTableCannotBeOpenedIsKeptAtNothing() = runTest {
        neighborhood.cannotOpen = true

        val opening = runCatching { table.stay(neighborhood, kept) }

        assertTrue("$opening", opening.exceptionOrNull() is IOException)
        assertEquals(emptyList<Stay>(), kept.stays)
    }

    @Test
    fun aFriendElsewhereSitsAtTheSameTableUntilItsHostLeaves() = runTest {
        val internet = TestInternet()
        open()
        seated()
        val inviting = backgroundScope.launch { table.invite(internet) }
        val code = table.invitation.filterIsInstance<Invitation.Open>().first().code

        val (cy) = backgroundScope.visit(internet, internet.tableAt(code)!!, "Cy")
        assertEquals(listOf("Ann", "Bea", "Cy"), cy.place().players)

        table.leave()
        assertEquals(Parting.ENDED, cy.parted())
        inviting.join()
    }

    @Test
    fun aHostWhoseRouterIsShutIsToldSoAndCanOpenItByHand() = runTest {
        val shut = Invitation.RouterShut(29453, "192.168.1.23")
        val internet = TestInternet().also { it.shut = shut }
        open()

        table.invite(internet)
        assertEquals(shut, table.invitation.value)

        backgroundScope.launch { table.invite(internet, PublicAddress.read("203.0.113.7")) }
        assertNotNull(table.invitation.filterIsInstance<Invitation.Open>().first())
    }

    @Test
    fun aHostWhoChangesNetworksIsShownNoInviteUntilThereIsANewOne() = runTest {
        val moving = Moving("home")
        open()
        backgroundScope.launch { table.invite(moving) }
        runCurrent()
        assertEquals(Invitation.Open("home"), table.invitation.value)

        moving.move(Invitation.Opening)
        assertEquals(Invitation.Opening, table.invitation.value)

        moving.move(Invitation.Open("elsewhere"))
        assertEquals(Invitation.Open("elsewhere"), table.invitation.value)

        moving.move(Invitation.Failed)
        backgroundScope.launch { table.invite(moving) }
        runCurrent()
        assertEquals("by trying again", Invitation.Open("home"), table.invitation.value)
    }

    @Test
    fun aHostWhoLeavesWhileTheRouterIsBeingAskedAsksItNoMore() = runTest {
        val asking = object : Internet by TestInternet() {
            override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (String) -> T): T = awaitCancellation()
        }
        open()
        val inviting = backgroundScope.launch { table.invite(asking) }
        runCurrent()

        table.leave()

        inviting.join()
    }

    /** An internet where a table is first at [address], and moves when a test says so. */
    private class Moving(private val address: String) : Internet by TestInternet() {
        var move: (Invitation) -> Unit = {}
        var last: String? = null

        override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (String) -> T): T {
            move = onMoved
            this.last = last
            return whileOpen(this.address)
        }
    }

    private fun TestScope.strandings(table: HostedTable): List<Unit> = mutableListOf<Unit>().also { heard -> backgroundScope.launch { table.stranded.collect(heard::add) } }

    @Test
    fun friendsElsewhereAreStrandedByAMoveNobodyCouldTellThemOf() = runTest {
        val internet = Moving("home")
        val strandings = strandings(table)
        fun movedTo(vararg invitations: Invitation): Int {
            invitations.forEach(internet.move)
            runCurrent()
            return strandings.size
        }
        open()
        backgroundScope.launch { table.invite(internet) }
        runCurrent()
        assertEquals("by the first invite", 0, strandings.size)

        assertEquals("by an address that comes back", 0, movedTo(Invitation.Opening, Invitation.Open("home")))
        assertEquals("by a relay's next address, which they are told", 0, movedTo(Invitation.Open("relay")))
        assertEquals("by another network", 1, movedTo(Invitation.Opening, Invitation.Open("elsewhere")))
    }

    @Test
    fun friendsElsewhereAreStrandedIfAGameGoesOnAtAnotherAddress() = runTest {
        suspend fun strandedBy(address: String): Int {
            val saved = SavedGames(TestJournals(), listOf(Countdown))
            val room = Room(Countdown, host = "Ann", saved = saved)
            backgroundScope.join(room, "Bea").place()
            room.invited("home")
            room.deal()

            val again = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 }, saved = saved)
            again.resume(checkNotNull(saved.resume(saved.unfinished().single())))
            val strandings = strandings(again)
            val internet = Moving(address)
            backgroundScope.launch { again.invite(internet) }
            runCurrent()
            assertEquals("home", internet.last)

            return strandings.size
        }

        assertEquals(0, strandedBy("home"))
        assertEquals(1, strandedBy("elsewhere"))
    }

    @Test
    fun aHostWithTooFewLeftToDealToIsBackInTheLobby() = runTest {
        open()
        val (_, visit) = seated()
        table.deal()
        assertNotNull(table.place.first().link)
        visit.cancelAndJoin()
        runCurrent()

        table.deal()

        assertNull(table.place.first().link)
        assertEquals(listOf("Ann"), table.place.first().players)
    }
}
