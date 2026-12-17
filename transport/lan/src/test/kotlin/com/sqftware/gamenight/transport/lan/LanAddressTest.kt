package com.sqftware.gamenight.transport.lan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanAddressTest {
    @Test
    fun anAddressIsTypedWithItsPortOnlyWhenThatIsNotTheUsualOne() {
        assertEquals("192.168.1.20", LanAddress("192.168.1.20").typed)
        assertEquals("all of it digits and dots", "192.168.1.20.4000", LanAddress("192.168.1.20", 4000).typed)
    }

    @Test
    fun whatAHostShowsIsReadBackAsWhereItsTableIs() {
        listOf(LanAddress("192.168.1.20"), LanAddress("10.0.2.2", 4000), LanAddress("172.20.10.1", 65535)).forEach {
            assertEquals(it, LanAddress.read(it.typed))
            assertEquals("its code, as the app scans it", it, LanAddress.read(it.code))
        }
    }

    @Test
    fun whatIsTypedIsReadHoweverItIsSpacedOrPadded() {
        assertEquals(LanAddress("10.0.2.2"), LanAddress.read("  10.0.2.2\n"))
        assertEquals(LanAddress("10.0.2.2"), LanAddress.read("010.000.02.2"))
        assertEquals("the usual port, said anyway", LanAddress("10.0.2.2"), LanAddress.read("10.0.2.2.$DEFAULT_PORT"))
    }

    @Test
    fun aPortIsReadAfterAColonTooAsItIsWrittenElsewhere() {
        assertEquals(LanAddress("10.0.2.2", 4000), LanAddress.read("10.0.2.2:4000"))
        assertEquals("the usual port, said anyway", LanAddress("10.0.2.2"), LanAddress.read("10.0.2.2:$DEFAULT_PORT"))
    }

    @Test
    fun aCommaIsReadAsTheDotItWasTypedFor() {
        assertEquals(LanAddress("10.0.2.2", 4000), LanAddress.read("10,0,2,2,4000"))
    }

    @Test
    fun anythingElseSaysNoWhere() {
        val notAddresses = listOf(
            "", "Ann's table", "example.com", "localhost", "10.0.2", "10.0.2.256", "10.0.2.2:", "10.0.2.2:0", "10.0.2.2:65536", "10.0.2.2:port",
            "10.0.2.2.", "10.0.2.2.0", "10.0.2.2.65536", "10.0.2.2.port", "10.0.2.2.4000.1", "10.0.2.2.4000:4000", "10.0.2.2:4000.1",
            "10.0 .2.2", "10.0.2.2/table", "http://10.0.2.2", "-10.0.2.2", "1000.0.2.2", "fe80::1", "١٠.٠.٢.٢",
        )

        notAddresses.forEach { assertNull(it, LanAddress.read(it)) }
    }

    @Test
    fun anAddressOutOnTheInternetOrOnThisDeviceIsNoPlaceForATable() {
        listOf("8.8.8.8", "172.32.0.1", "192.169.1.1", "100.64.0.1", "169.254.1.1", "127.0.0.1", "0.0.0.0", "255.255.255.255").forEach {
            assertNull(it, LanAddress.read(it))
        }

        listOf("10.255.255.254", "172.16.0.1", "172.31.255.1", "192.168.0.1").forEach { assertEquals(LanAddress(it), LanAddress.read(it)) }
    }
}
