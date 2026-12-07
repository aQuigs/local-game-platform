package com.sqftware.gamenight.lan

import android.Manifest
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.shown
import java.io.IOException
import java.net.ConnectException
import java.net.ServerSocket
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A host and a guest on the emulator's own network: Android's real service discovery and real sockets, with the one device as both. */
@RunWith(AndroidJUnit4::class)
class LanNeighborhoodTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val neighborhood = LanNeighborhood(context)
    private val room = Room(War, CardWire, host = "Ann")

    @Before
    fun allowTheLocalNetwork() {
        // What a player is asked for from Android 17, which is the first to know of it
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    // On the main thread, where the app's screens will call from and Android throws at any network call made there
    private fun onTheMainThread(test: suspend CoroutineScope.() -> Unit) = runBlocking(Dispatchers.Main) { withTimeout(60_000, test) }

    // No two tables share a sign: Android can go on finding one for a moment after it has closed, an earlier run's among them
    private fun unique() = UUID.randomUUID().toString().take(8)

    private fun sign(host: String) = Sign("$host ${unique()}", War.name)

    private suspend fun found(sign: Sign): OpenTable = neighborhood.tables.mapNotNull { tables -> tables.find { it.sign == sign } }.first()

    private fun CoroutineScope.visiting(table: OpenTable, name: String): Job =
        launch { neighborhood.visit(table) { line -> Guest(line, CardWire).join(name) } }

    @Test
    fun aGuestFindsATableOpenOnTheNetworkAndIsDealtIn() = onTheMainThread {
        val sign = sign("Ann")

        neighborhood.open(sign, room::serve) {
            val table = found(sign)
            val guest = CompletableDeferred<Guest<CardMove, TableView>>()
            val visiting = launch { neighborhood.visit(table) { line -> Guest(line, CardWire).also(guest::complete).join("Bea") } }

            assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)
            // The game below is then played on a line made while the app was held to its table's network, and since let go
            assertNull("the app is held to a network only until the line is made", connectivity.boundNetworkForProcess)

            assertTrue(room.deal(Rules.DEFAULT))
            val link = guest.await().visit.first { it.place?.link != null }.place!!.link!!

            assertEquals(listOf(CardMove.Flip(War.deck(Seat(1)), War.faceUp(Seat(1)))), link.snapshots.first().moves)

            room.close()
            visiting.join()
            assertEquals(Parting.ENDED, guest.await().visit.value.parted)
        }
    }

    @Test
    fun aVisitBegunAsAnotherIsGivenUpIsSeated() = onTheMainThread {
        val sign = sign("Ann")

        neighborhood.open(sign, room::serve) {
            val table = found(sign)
            val first = visiting(table, "Bea")
            room.place.first { it.players == listOf("Ann", "Bea") }

            // In one turn of the main thread, as the app does it
            first.cancel()
            val second = visiting(table, "Cy")

            room.place.first { it.players == listOf("Ann", "Cy") }

            room.close()
            second.join()
            assertNull(connectivity.boundNetworkForProcess)
        }
    }

    @Test
    fun oneVisitAtATimeHoldsTheAppToItsTablesNetwork() = onTheMainThread {
        val sign = sign("Dee")

        // A device that takes every call and never answers one, so that a visit to it stays reaching
        withContext(Dispatchers.IO) { ServerSocket(0) }.use { silent ->
            nsd.announcing(service(sign, silent.localPort)) {
                val table = found(sign)
                val first = visiting(table, "Bea")
                yield()
                assertNotNull("a visit holds the app to its table's network while it reaches for it", connectivity.boundNetworkForProcess)

                val waiting = visiting(table, "Cy")
                yield()
                waiting.cancelAndJoin()
                assertNotNull("a visit given up while it waits its turn lets go of nothing", connectivity.boundNetworkForProcess)

                // In one turn of the main thread, as the app does it
                first.cancel()
                val next = visiting(table, "Di")
                first.join()
                assertNotNull("a visit given up while it reaches hands the network on to the next", connectivity.boundNetworkForProcess)

                next.cancelAndJoin()
                assertNull(connectivity.boundNetworkForProcess)
            }
        }
    }

    @Test
    fun aTableThatClosesIsNoLongerFoundOrReached() = onTheMainThread {
        val sign = sign("Cy 🂡")
        val tables = MutableStateFlow(emptyList<OpenTable>())
        val looking = launch { neighborhood.tables.collect { tables.value = it } }

        val table = neighborhood.open(sign, room::serve) { tables.mapNotNull { open -> open.find { it.sign == sign } }.first() }
        tables.first { open -> open.none { it.sign == sign } }

        val reached = runCatching { neighborhood.visit(table) { } }
        assertTrue("$reached", reached.exceptionOrNull() is IOException)

        looking.cancel()
    }

    @Test
    fun aSignFromAnotherDeviceIsMadeFitForAScreen() = onTheMainThread {
        val mark = unique()
        val announced = Sign("$mark\nAnn " + "x".repeat(200), War.name)

        neighborhood.open(announced, room::serve) {
            val found = neighborhood.tables.mapNotNull { tables -> tables.find { it.sign.host.startsWith(mark) } }.first()

            assertEquals(Sign(announced.host.shown(), War.name), found.sign)
        }
    }

    @Test
    fun aTableNoVisitCanReachLeavesTheListAndIsStillThereToComeBackTo() = onTheMainThread {
        val sign = sign("Dee")
        val nothingListens = withContext(Dispatchers.IO) { ServerSocket(0).use { it.localPort } }
        val tables = MutableStateFlow(emptyList<OpenTable>())
        val looking = launch { neighborhood.tables.collect { tables.value = it } }

        // What a host that has gone out of range leaves behind: its sign goes on being found, and nothing answers there
        nsd.announcing(service(sign, nothingListens)) {
            val table = tables.mapNotNull { open -> open.find { it.sign == sign } }.first()

            val reached = runCatching { neighborhood.visit(table) { } }
            assertTrue("$reached", reached.exceptionOrNull() is ConnectException)
            assertNull("a visit that fails holds the app to no network either", connectivity.boundNetworkForProcess)
            tables.first { open -> open.none { it.sign == sign } }

            // A guest whose line dropped comes back by the table it was at, with nobody looking for tables by then
            looking.cancel()
            val again = runCatching { neighborhood.visit(table) { } }
            assertTrue("it is tried again, not given up as never found: $again", again.exceptionOrNull() is ConnectException)

            assertEquals("a table found afresh is listed again", table, found(sign))
        }
    }

    @Test
    fun aTableNeverFoundIsNotReached() = onTheMainThread {
        val reached = runCatching { neighborhood.visit(OpenTable("no such table", Sign("Ann", War.name))) { } }

        assertTrue("$reached", reached.exceptionOrNull() is IOException)
    }
}
