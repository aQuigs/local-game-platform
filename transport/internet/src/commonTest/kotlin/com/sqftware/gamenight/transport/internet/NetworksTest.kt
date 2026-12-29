package com.sqftware.gamenight.transport.internet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.io.IOException

class NetworksTest {
    @Test
    fun aComputerIsFoundByItsNameAndItsAddress() {
        assertEquals("127.0.0.1", addressOf("localhost"))
        assertEquals("203.0.113.7", addressOf("203.0.113.7"))
        assertFailsWith<IOException> { addressOf("nobody.invalid") }
    }

    @Test
    fun thisDeviceHasAnAddressOnTheWayToAnother() = assertEquals("127.0.0.1", ownAddressTo("127.0.0.1"))
}
