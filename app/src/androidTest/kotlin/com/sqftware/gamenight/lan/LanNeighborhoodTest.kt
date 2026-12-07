package com.sqftware.gamenight.lan

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.allowTheLocalNetwork
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.shown
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.ServerSocket
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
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
    fun asAPlayerWhoSaidYes() = allowTheLocalNetwork()

    // On the main thread, where the app's screens will call from and Android throws at any network call made there
    private fun onTheMainThread(test: suspend CoroutineScope.() -> Unit) = runBlocking(Dispatchers.Main) { withTimeout(60_000, test) }

    // No two tables share a sign: Android can go on finding one for a moment after it has closed, an earlier run's among them
    private fun unique() = UUID.randomUUID().toString().take(8)

    private fun sign(host: String) = Sign("$host ${unique()}", War.name)

    private suspend fun found(sign: Sign): OpenTable = neighborhood.tables.mapNotNull { tables -> tables.find { it.sign == sign } }.first()

    private fun CoroutineScope.visiting(table: OpenTable, name: String): Job =
        launch { neighborhood.visit(table) { line -> Guest(CardWire).join(line, name) } }

    /** The Wi-Fi the emulator is on, which it prefers to its mobile data. */
    private val wifi get() = connectivity.activeNetwork!!.also { assertTrue(connectivity.getNetworkCapabilities(it)!!.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) }

    /** This device's address on its Wi-Fi: the emulator has another like it on its mobile data. */
    private val onWifi get() = connectivity.getLinkProperties(wifi)!!.linkAddresses.firstNotNullOf { (it.address as? Inet4Address)?.hostAddress }

    private fun typed(what: String): OpenTable = checkNotNull(neighborhood.tableAt(what)) { "$what names no table" }

    @Test
    fun aGuestFindsATableOpenOnTheNetworkAndIsDealtIn() = onTheMainThread {
        val sign = sign("Ann")

        neighborhood.open(sign, room::serve) {
            val table = found(sign)
            val guest = CompletableDeferred<Guest<CardMove, TableView>>()
            val visiting = launch { neighborhood.visit(table) { line -> Guest(CardWire).also(guest::complete).join(line, "Bea") } }

            assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)
            // The game below is then played on a line made while the app was held to its table's network, and since let go
            assertNull("the app is held to a network only until the line is made", connectivity.boundNetworkForProcess)

            assertTrue(room.deal())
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
    fun aDeviceOnWifiCanReachThoseNearby() = onTheMainThread {
        assertTrue("on $wifi", neighborhood.reachable.first())
    }

    @Test
    fun aTableIsReachedByTypingWhatItsHostIsTold() = onTheMainThread {
        neighborhood.open(sign("Ann"), room::serve) { typed ->
            assertEquals("this device's address on its Wi-Fi, and not the one on its mobile data", listOf(onWifi), typed)

            val table = typed(" ${typed.single()}\n")
            assertEquals("nothing is known of a table until its host answers", Sign(typed.single(), ""), table.sign)
            val visiting = visiting(table, "Bea")

            assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)
            assertNull("the app is held to a network only until the line is made", connectivity.boundNetworkForProcess)

            room.close()
            visiting.join()
        }
    }

    @Test
    fun aTableOpenedAgainAsSoonAsItClosedIsTypedTheSame() = onTheMainThread {
        suspend fun typedAtATableAGuestCameTo(): List<String> {
            val room = Room(War, CardWire, host = "Ann")

            return neighborhood.open(sign("Ann"), room::serve) { typed ->
                val visiting = visiting(typed(typed.first()), "Bea")
                room.place.first { it.players.size == 2 }
                room.close()
                visiting.join()

                typed
            }
        }

        assertEquals(typedAtATableAGuestCameTo(), typedAtATableAGuestCameTo())
    }

    @Test
    fun aTableTypedIsReachedOverTheWifi() = onTheMainThread {
        // A device that takes every call and never answers one, so that a visit to it stays reaching
        withContext(Dispatchers.IO) { ServerSocket(0) }.use { silent ->
            val visiting = visiting(typed("$onWifi.${silent.localPort}"), "Bea")
            yield()
            assertEquals("mobile data reaches no table, and is what Android would send by on a Wi-Fi with no internet", wifi, connectivity.boundNetworkForProcess)

            visiting.cancelAndJoin()
            assertNull(connectivity.boundNetworkForProcess)
        }
    }

    @Test
    fun onlyAnAddressOnThisDevicesWifiIsReachedOverIt() {
        assertEquals(wifi, neighborhood.networkOf("10.0.2.2"))
        assertNull("the way to a hotspot this phone runs is Android's to find", neighborhood.networkOf("192.168.43.7"))
    }

    @Test
    fun aDeviceAnnouncedUnderAnAddressIsNoTableToFindNorWhatTypingTheAddressReaches() = onTheMainThread {
        val impostor = sign("Mal")
        val bystander = sign("Dee")
        val tables = MutableStateFlow(emptyList<OpenTable>())
        val looking = launch { neighborhood.tables.collect { tables.value = it } }

        neighborhood.open(sign("Ann"), room::serve) { typed ->
            withContext(Dispatchers.IO) { ServerSocket(0) }.use { silent ->
                nsd.announcing(service(impostor, silent.localPort).apply { serviceName = typed.first() }) {
                    // Announced after the impostor, and given a moment more once found, so that the impostor has had
                    // every chance to be found too
                    nsd.announcing(service(bystander, silent.localPort)) {
                        tables.first { open -> open.any { it.sign == bystander } }
                        delay(2_000)
                        assertEquals(emptyList<OpenTable>(), tables.value.filter { it.sign == impostor })
                    }
                    looking.cancel()

                    val visiting = visiting(typed(typed.first()), "Bea")
                    assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)

                    room.close()
                    visiting.join()
                }
            }
        }
    }

    @Test
    fun aTableTypedWhereNoneIsOpenIsNotReached() = onTheMainThread {
        val nothingListens = withContext(Dispatchers.IO) { ServerSocket(0).use { it.localPort } }

        val reached = runCatching { neighborhood.visit(typed("$onWifi:$nothingListens")) { } }

        assertTrue("$reached", reached.exceptionOrNull() is IOException)
        assertNull("a visit that fails holds the app to no network either", connectivity.boundNetworkForProcess)
    }

    @Test
    fun whatIsTypedThatIsNoAddressOnALocalNetworkNamesNoTable() {
        // The last is an address in the digits of another script, which Android's own patterns take for digits too
        listOf("", "Ann's table", "gamenight.local", "10.0.2", "10.0.2.2:0", "8.8.8.8", "١٠.٠.٢.٢").forEach { assertNull(it, neighborhood.tableAt(it)) }
    }

    @Test
    fun aTableNeverFoundIsNotReached() = onTheMainThread {
        val reached = runCatching { neighborhood.visit(OpenTable("no such table", Sign("Ann", War.name))) { } }

        assertTrue("$reached", reached.exceptionOrNull() is IOException)
    }
}
