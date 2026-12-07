package com.sqftware.gamenight.platform

import java.io.IOException
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The stand-in for a network has to behave as one, or what is tested against it is tested against nothing. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestNeighborhoodTest {
    private val wire = Wire(version = 1, Int.serializer(), Int.serializer())
    private val neighborhood = TestNeighborhood()
    private val room = Room(Countdown, wire, host = "Ann")
    private val sign = Sign("Ann", Countdown.name)

    /** Opens Ann's table until the job this answers with is completed, as a host's app keeps one open until it leaves. */
    private fun TestScope.openTable(): CompletableJob {
        val closed = Job()
        backgroundScope.launch { neighborhood.open(sign, room::serve) { closed.join() } }
        runCurrent()

        return closed
    }

    private suspend fun found(): OpenTable = neighborhood.tables.first { it.isNotEmpty() }.single()

    /** A guest on a visit to [table] that is still under way, and the visit itself, to wait for the end of. */
    private fun TestScope.visiting(table: OpenTable, name: String = "Bea"): Pair<Guest<Int, Int>, Job> {
        lateinit var guest: Guest<Int, Int>
        val visit = backgroundScope.launch {
            neighborhood.visit(table) { line ->
                guest = Guest(wire)
                guest.join(line, name)
            }
        }
        runCurrent()

        return guest to visit
    }

    @Test
    fun aTableIsFoundWhileItIsOpenAndNoLonger() = runTest {
        assertEquals(emptyList<OpenTable>(), neighborhood.tables.first())

        val closed = openTable()
        assertEquals(sign, found().sign)

        closed.complete()
        runCurrent()
        assertEquals(emptyList<OpenTable>(), neighborhood.tables.first())
    }

    @Test
    fun aGuestWhoReachesATableIsServedByItsHost() = runTest {
        openTable()

        val (bea) = visiting(found())

        assertEquals(listOf("Ann", "Bea"), bea.visit.first { it.place != null }.place?.players)
        assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)
    }

    @Test
    fun aGuestIsToldWhenItsHostClosesTheTable() = runTest {
        val closed = openTable()
        val (bea, visit) = visiting(found())

        room.close()
        closed.complete()
        visit.join()

        assertEquals(Parting.ENDED, bea.visit.value.parted)
    }

    @Test
    fun aTableThatClosesGivesItsHostAMomentToSayGoodbyeBeforeItsLinesAreDropped() = runTest {
        val closed = Job()
        val slowGoodbye: suspend (Connection) -> Unit = { line ->
            closed.join()
            delay(100)
            line.send("goodbye")
        }
        backgroundScope.launch { neighborhood.open(sign, slowGoodbye) { closed.join() } }
        runCurrent()
        val heard = async { neighborhood.visit(found()) { line -> line.incoming.toList() } }
        runCurrent()

        closed.complete()

        assertEquals(listOf("goodbye"), heard.await())
    }

    @Test
    fun aTableWhoseHostIsCancelledStillHasItsMomentToSayGoodbye() = runTest {
        val leaving = Job()
        val goodbyeOnceLeft: suspend (Connection) -> Unit = { line ->
            leaving.join()
            line.send("goodbye")
        }
        val hosting = backgroundScope.launch {
            neighborhood.open(sign, goodbyeOnceLeft) {
                try {
                    awaitCancellation()
                } finally {
                    leaving.complete()
                }
            }
        }
        runCurrent()
        val heard = async { neighborhood.visit(found()) { line -> line.incoming.toList() } }
        runCurrent()

        hosting.cancel()

        assertEquals(listOf("goodbye"), heard.await())
    }

    @Test
    fun aTableThatClosesWithNothingSaidDropsItsLines() = runTest {
        val closed = openTable()
        val (bea, visit) = visiting(found())

        closed.complete()
        visit.join()

        assertEquals(Parting.LOST, bea.visit.value.parted)
        assertEquals(listOf("Ann"), room.place.first { it.players.size == 1 }.players)
    }

    @Test
    fun aLineThatIsCutLeavesTheTableOpenToComeBackTo() = runTest {
        openTable()
        val table = found()
        val (bea, visit) = visiting(table)

        neighborhood.cutLines()
        visit.join()
        assertEquals(Parting.LOST, bea.visit.value.parted)

        val (again) = visiting(table, "Bea again")
        assertEquals(listOf("Ann", "Bea again"), again.visit.first { it.place != null }.place?.players)
    }

    @Test
    fun aTableIsReachedByTypingWhatItsHostIsTold() = runTest {
        var typed = emptyList<String>()
        backgroundScope.launch {
            neighborhood.open(sign, room::serve) {
                typed = it
                awaitCancellation()
            }
        }
        runCurrent()

        val table = neighborhood.tableAt(" ${typed.single()} ")!!
        val (bea) = visiting(table)

        assertEquals("nothing is known of a table until its host answers", Sign(typed.single(), ""), table.sign)
        assertEquals(listOf("Ann", "Bea"), bea.visit.first { it.place != null }.place?.players)
    }

    @Test
    fun whatIsTypedNamesATableOnlyIfOneCouldBeThereAndReachesOneOnlyIfOneIs() = runTest {
        openTable()

        assertNull(neighborhood.tableAt("Ann's table"))
        assertNull(neighborhood.tableAt(found().id))

        val nobodyThere = runCatching { neighborhood.visit(neighborhood.tableAt("10.0.0.99")!!) {} }
        assertTrue("$nobodyThere", nobodyThere.exceptionOrNull() is IOException)
    }

    @Test
    fun aTableCanBeMadeImpossibleToOpen() = runTest {
        neighborhood.cannotOpen = true

        val opening = runCatching { neighborhood.open(sign, room::serve) {} }

        assertTrue("$opening", opening.exceptionOrNull() is IOException)
        assertEquals(emptyList<OpenTable>(), neighborhood.tables.first())
    }

    @Test
    fun aTableThatHasClosedOrGoneOutOfReachCannotBeVisited() = runTest {
        val closed = openTable()
        val table = found()

        neighborhood.cannotReach = true
        val outOfReach = runCatching { neighborhood.visit(table) {} }
        assertTrue("$outOfReach", outOfReach.exceptionOrNull() is IOException)

        neighborhood.cannotReach = false
        closed.complete()
        runCurrent()
        val closedTable = runCatching { neighborhood.visit(table) {} }
        assertTrue("$closedTable", closedTable.exceptionOrNull() is IOException)
    }
}
