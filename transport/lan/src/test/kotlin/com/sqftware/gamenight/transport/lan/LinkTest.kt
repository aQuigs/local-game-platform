package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.transport.lan.Link.Kind.ELSEWHERE
import com.sqftware.gamenight.transport.lan.Link.Kind.SHARED
import com.sqftware.gamenight.transport.lan.Link.Kind.UNNAMED
import java.net.InetAddress
import java.net.SocketException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkTest {
    private fun link(over: Link.Kind, vararg addresses: String) = Link(over, addresses.map(InetAddress::getByName))

    private val wifi = link(SHARED, "fe80::1", "192.168.1.23")
    private val hotspot = link(UNNAMED, "fe80::2", "192.168.43.1")
    private val mobileData = link(ELSEWHERE, "10.20.30.40")

    @Test
    fun aPhoneOnWifiIsReachedThereAndNotOnItsMobileData() {
        val links = listOf(mobileData, wifi)

        assertTrue(links.reachNearby())
        assertEquals(listOf("192.168.1.23"), links.localAddresses())
    }

    @Test
    fun aPhoneSharingItsMobileDataAsAHotspotIsReachedOnTheHotspot() {
        val links = listOf(mobileData, hotspot)

        assertTrue(links.reachNearby())
        assertEquals(listOf("192.168.43.1"), links.localAddresses())
    }

    @Test
    fun aPhoneOnWifiThatIsAlsoAHotspotGivesItsAddressOnTheWifiFirst() {
        assertEquals(listOf("192.168.1.23", "192.168.43.1"), listOf(hotspot, wifi).localAddresses())
    }

    @Test
    fun mobileDataOrAVpnReachesNobodyNearbyHoweverLocalItsAddress() {
        val links = listOf(mobileData, link(ELSEWHERE, "192.168.200.2"))

        assertFalse(links.reachNearby())
        assertEquals(emptyList<String>(), links.localAddresses())
    }

    @Test
    fun aPhoneWithNoNetworkReachesNobody() {
        assertFalse(emptyList<Link>().reachNearby())
        assertFalse("an idle interface has an address of no use to anyone", listOf(link(UNNAMED, "fe80::3")).reachNearby())
        assertFalse("nor is the address mobile data is translated to a local one", listOf(link(UNNAMED, "192.0.0.4")).reachNearby())
    }

    @Test
    fun aPhoneOnWifiIsNeverToldItIsNotEvenWithNoAddressToType() {
        val links = listOf(link(SHARED, "128.32.1.1"))

        assertTrue(links.reachNearby())
        assertEquals(emptyList<String>(), links.localAddresses())
    }

    @Test
    fun onlyAChangeIsTold() {
        val readings = ArrayDeque(listOf(listOf(wifi), listOf(wifi, mobileData), null, listOf(mobileData), emptyList(), listOf(hotspot)))
        val read = { if (readings.size > 1) readings.removeFirst() ?: throw SocketException("wlan0 has gone") else listOf(hotspot) }
        val told = runBlocking { withTimeout(10_000) { following(read, 1.milliseconds) { it.reachNearby() }.take(3).toList() } }

        assertEquals(listOf(true, false, true), told)
    }
}
