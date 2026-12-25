package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/** What every [Neighborhood] promises, whatever is under it. One device is both host and guest. */
abstract class NeighborhoodContract {
    @get:Rule
    val deadline = hardDeadline()

    protected abstract val neighborhood: Neighborhood

    protected open val callFrom: CoroutineContext = Dispatchers.Default

    protected val room = Room(Countdown, host = "Ann")

    // Shared with no other table: a network can go on finding one for a moment after it has closed, an earlier run's among them
    protected val sign = Sign("Ann 🂡 ${UUID.randomUUID().toString().take(8)}", Countdown.name)

    /** The sign that is up at Ann's table. */
    protected val hung = MutableStateFlow(sign)

    protected fun nearby(test: suspend CoroutineScope.() -> Unit) = runBlocking(callFrom) {
        withTimeout(60_000) {
            test()
            coroutineContext.cancelChildren()
        }
    }

    /** Opens Ann's table until the job this answers with is done. */
    protected fun CoroutineScope.openTable(serve: suspend (Connection) -> Unit = room::serve): CompletableJob {
        val left = Job()
        launch { neighborhood.open(hung, serve) { left.join() } }

        return left
    }

    protected suspend fun found(): OpenTable = neighborhood.tables.first { tables -> tables.any { it.sign == sign } }.first { it.sign == sign }

    protected fun CoroutineScope.visiting(table: OpenTable, name: String = "Bea") = visit(neighborhood, table, name)

    protected suspend fun assertUnreachable(table: OpenTable) {
        val reached = runCatching { neighborhood.visit(table) { } }

        assertTrue("$reached", reached.exceptionOrNull() is IOException)
    }

    @Test
    fun aTableIsFoundWhileItIsOpenAndNoLonger() = nearby {
        val tables = neighborhood.tables.stateIn(this)
        val left = openTable()

        tables.first { open -> open.any { it.sign == sign } }
        left.complete()
        tables.first { open -> open.none { it.sign == sign } }
    }

    @Test
    fun aTableWhoseSignChangesIsFoundUnderTheNewOneAndKeepsItsGuests() = nearby {
        val tables = neighborhood.tables.stateIn(this)
        val next = sign.copy(game = "Countup")
        openTable()
        val (bea) = visiting(found())
        bea.place()

        hung.value = next
        tables.first { open -> open.any { it.sign == next } && open.none { it.sign == sign } }

        val (cy) = visiting(tables.value.first { it.sign == next }, "Cy")
        assertEquals(listOf("Ann", "Bea", "Cy"), cy.place().players)
        assertNull(bea.visit.value.parted)
    }

    @Test
    fun aTableIsFoundBeforeItsGameIsPickedAndUnderThatOnceItIs() = nearby {
        val tables = neighborhood.tables.stateIn(this)
        val yetToPick = sign.copy(game = null)
        hung.value = yetToPick
        openTable()
        tables.first { open -> open.any { it.sign == yetToPick } }

        hung.value = sign
        tables.first { open -> open.any { it.sign == sign } && open.none { it.sign == yetToPick } }
    }

    @Test
    fun aGuestIsServedUntilItsHostClosesTheTable() = nearby {
        val left = openTable()
        val (bea, visit) = visiting(found())

        assertEquals(listOf("Ann", "Bea"), bea.place().players)

        room.close()
        left.complete()
        visit.join()
        assertEquals(Parting.ENDED, bea.parted())
    }

    @Test
    fun aTableThatClosesWithNothingSaidDropsItsLines() = nearby {
        val left = openTable()
        val (bea, visit) = visiting(found())
        bea.place()

        left.complete()
        visit.join()

        assertEquals(Parting.LOST, bea.parted())
        assertEquals(listOf("Ann"), room.place.first { it.players.size == 1 }.players)
    }

    @Test
    fun aTableThatClosesHasAMomentToSayGoodbye() = saysGoodbye { _, left -> left.complete() }

    @Test
    fun aTableWhoseHostIsCancelledHasItsMomentToo() = saysGoodbye { hosting, _ -> hosting.cancel() }

    private fun saysGoodbye(close: (hosting: Job, left: CompletableJob) -> Unit) = nearby {
        val left = Job()
        val closing = Job()
        val hosting = launch {
            neighborhood.open(hung, serve = { line ->
                line.send("hello")
                closing.join()
                delay(100)
                line.send("goodbye")
            }) {
                try {
                    left.join()
                } finally {
                    closing.complete()
                }
            }
        }

        val heard = neighborhood.visit(found()) { line -> line.incoming.onEach { if (it == "hello") close(hosting, left) }.toList() }

        assertEquals(listOf("hello", "goodbye"), heard)
    }

    @Test
    fun aTableIsReachedByTypingWhatItsHostIsTold() = nearby {
        neighborhood.open(hung, room::serve) { typed ->
            assumeTrue("a table here is reached only by being found", typed.value.isNotEmpty())
            val table = neighborhood.tableAt(" ${typed.value.first()}\n")!!
            val (bea) = visiting(table)

            assertNull("nothing is known of a table until its host answers", table.sign)
            assertEquals(listOf("Ann", "Bea"), bea.place().players)
        }
    }

    @Test
    fun neitherWordsNorTheIdOfATableFoundNameOneToType() = nearby {
        openTable()

        assertNull(neighborhood.tableAt("Ann's table"))
        assertNull(neighborhood.tableAt(found().id))
    }

    @Test
    fun aTableThatHasClosedOrNeverWasIsNotReached() = nearby {
        val table = neighborhood.open(hung, room::serve) { found() }

        assertUnreachable(table)
        assertUnreachable(OpenTable("no such table", sign))
    }

    @Test
    fun whatGoesWrongAtATableIsNotTakenForTheTableGoingWrong() = nearby {
        val mishap = IllegalStateException("dropped the cards")

        // As it reads: what goes wrong in one coroutine may be thrown on as a copy, with the trace of another
        assertEquals("$mishap", "${runCatching { neighborhood.open(hung, room::serve) { throw mishap } }.exceptionOrNull()}")

        openTable()
        assertSame(mishap, runCatching { neighborhood.visit(found()) { throw mishap } }.exceptionOrNull())
    }
}
