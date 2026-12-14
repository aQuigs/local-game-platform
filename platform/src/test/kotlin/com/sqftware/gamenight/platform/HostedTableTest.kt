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
import org.junit.Assert.assertFalse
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
        var moves: (Invitation) -> Unit = {}
        val moving = object : Internet by TestInternet() {
            override suspend fun <T> open(sign: Sign, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (String) -> T): T {
                moves = onMoved
                return whileOpen("home")
            }
        }
        open()
        backgroundScope.launch { table.invite(moving) }
        runCurrent()
        assertEquals(Invitation.Open("home"), table.invitation.value)

        moves(Invitation.Opening)
        assertEquals(Invitation.Opening, table.invitation.value)

        moves(Invitation.Open("elsewhere"))
        assertEquals(Invitation.Open("elsewhere"), table.invitation.value)

        moves(Invitation.Failed)
        backgroundScope.launch { table.invite(moving) }
        runCurrent()
        assertEquals("by trying again", Invitation.Open("home"), table.invitation.value)
    }

    @Test
    fun aHostWhoLeavesWhileTheRouterIsBeingAskedAsksItNoMore() = runTest {
        val asking = object : Internet by TestInternet() {
            override suspend fun <T> open(sign: Sign, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (String) -> T): T = awaitCancellation()
        }
        open()
        val inviting = backgroundScope.launch { table.invite(asking) }
        runCurrent()

        table.leave()

        inviting.join()
    }

    @Test
    fun aHostWhoGoesOnWithAGameIsToldWhetherFriendsElsewhereNeedANewInvite() = runTest {
        suspend fun hasMoved(from: String, to: String): Boolean {
            val saved = SavedGame(TestJournal(), listOf(Countdown))
            val room = Room(Countdown, host = "Ann", saved = saved)
            backgroundScope.join(room, "Bea").place()
            room.invited(from)
            room.deal()

            val opening = object : Internet by TestInternet() {
                override suspend fun <T> open(sign: Sign, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (String) -> T): T {
                    assertEquals(from, last)
                    return whileOpen(to)
                }
            }
            val again = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 }, saved = saved, unfinished = saved.unfinished())
            backgroundScope.launch { again.invite(opening) }

            return again.hasMoved()
        }

        assertFalse(hasMoved(from = "home", to = "home"))
        assertTrue(hasMoved(from = "home", to = "elsewhere"))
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
