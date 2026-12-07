package com.sqftware.gamenight.platform

import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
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
    private val table = HostedTable(Countdown, Countdown.wire, "Ann", Rules.DEFAULT, seeds = { 0 })

    private fun TestScope.open(): Job = backgroundScope.launch { table.stay(neighborhood, kept) }.also { runCurrent() }

    private suspend fun TestScope.seated() =
        backgroundScope.visit(neighborhood, neighborhood.tables.first().single(), Countdown.wire, "Bea").also { (bea) -> bea.place() }

    @Test
    fun aTableIsOpenAndItsHostKeptAtItUntilTheyLeave() = runTest {
        val hosting = open()
        assertEquals(Sign("Ann", "Countdown"), neighborhood.tables.first().single().sign)
        assertNotNull(neighborhood.tableAt(table.typed.value.single()))
        assertEquals(listOf(Stay.Hosting("Countdown")), kept.stays)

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
