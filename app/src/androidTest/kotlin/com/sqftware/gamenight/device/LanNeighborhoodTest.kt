package com.sqftware.gamenight.device

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.allowTheLocalNetwork
import com.sqftware.gamenight.platform.NeighborhoodContract
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import java.io.IOException
import java.net.Inet4Address
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** On the emulator's own network: Android's real service discovery and real sockets. */
@RunWith(AndroidJUnit4::class)
class LanNeighborhoodTest : NeighborhoodContract() {
    private val phone = InstrumentationRegistry.getInstrumentation().targetContext
    private val connectivity = phone.getSystemService(ConnectivityManager::class.java)
    private val network = DeviceNetwork(phone)
    override val neighborhood = LanNeighborhood(NsdDirectory(phone), network)

    // Where the app's screens call from, and Android throws at any network call made there
    override val callFrom = Dispatchers.Main

    /** The Wi-Fi the emulator is on, which it prefers to its mobile data. */
    private val wifi get() = connectivity.activeNetwork!!.also { assertTrue(connectivity.getNetworkCapabilities(it)!!.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) }

    /** This device's address on its Wi-Fi: the emulator has another like it on its mobile data. */
    private val onWifi get() = connectivity.getLinkProperties(wifi)!!.linkAddresses.firstNotNullOf { (it.address as? Inet4Address)?.hostAddress }

    private val held get() = connectivity.boundNetworkForProcess

    @Before
    fun asAPlayerWhoSaidYes() = allowTheLocalNetwork()

    @Test
    fun aDeviceOnWifiCanReachThoseNearby() = nearby {
        assertTrue("on $wifi", neighborhood.reachable.first())
    }

    @Test
    fun aHostIsToldItsAddressOnTheWifiAndNotTheOneOnItsMobileData() = nearby {
        neighborhood.open(hung, room::serve) { typed -> assertEquals(listOf(onWifi), typed.value) }
    }

    @Test
    fun onlyAnAddressOnThisDevicesWifiIsReachedOverIt() = nearby {
        network.reaching("10.0.2.2") { assertEquals(wifi, held) }
        network.reaching("192.168.43.7") { assertNull("the way to a hotspot this phone runs is Android's to find", held) }
    }

    @Test
    fun theAppIsHeldToANetworkByOneConnectionAtATimeAndOnlyWhileItIsMade() = nearby {
        fun connecting() = launch { network.reaching(onWifi) { awaitCancellation() } }

        val first = connecting()
        yield()
        assertEquals(wifi, held)

        val waiting = connecting()
        yield()
        waiting.cancelAndJoin()
        assertEquals("one given up while it waits its turn lets go of nothing", wifi, held)

        // In one turn of the main thread, as the app does it
        first.cancel()
        val next = connecting()
        first.join()
        assertEquals("one given up hands the network on to the next", wifi, held)

        next.cancelAndJoin()
        assertNull(held)

        runCatching { network.reaching(onWifi) { throw IOException("out of range") } }
        assertNull(held)
    }
}
