package com.sqftware.gamenight.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublicAddressTest {
    @Test
    fun anAddressTheWholeInternetCanReachIsRead() {
        for (typed in listOf("203.0.113.7", " 100.63.0.1\n", "172.32.0.1", "100.128.0.1")) {
            assertEquals(typed.trim(), PublicAddress.read(typed)?.text)
        }
    }

    @Test
    fun anAddressThatMeansSomethingOnlyOnANetworkOfItsOwnIsNot() {
        for (typed in listOf("192.168.1.1", "10.0.0.1", "172.16.0.1", "100.64.0.1", "100.127.255.255", "192.0.0.2", "127.0.0.1", "169.254.1.1", "0.0.0.0", "224.0.0.1", "255.255.255.255")) {
            assertNull(typed, PublicAddress.read(typed))
        }
    }

    @Test
    fun whatIsNoAddressIsNotRead() {
        for (typed in listOf("", "home", "203.0.113", "203.0.113.256", "203.0.113.7:80", "2001:db8::1")) {
            assertNull(typed, PublicAddress.read(typed))
        }
    }
}
