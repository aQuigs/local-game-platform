package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RelayedIfShutTest {
    private class Shut(private val why: IOException) : Router {
        override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = throw why
    }

    private val open = OpenedByHand("203.0.113.7")
    private val far = OpenedByHand("203.0.113.99")
    private val shut = Shut(NoWayInException(Invitation.RouterShut(29453, "192.168.1.23")))

    private suspend fun Router.host() = opening(1) { it.host }

    @Test
    fun theRelayIsOnlyForThoseWhoseRouterIsShut() = runBlocking {
        assertEquals("203.0.113.7", RelayedIfShut(open, far).host())
        assertEquals("203.0.113.99", RelayedIfShut(shut, far).host())
    }

    @Test
    fun aHostWithNeitherIsToldOfBoth() = runBlocking {
        val failure = runCatching { RelayedIfShut(shut, Shut(IOException("busy"))).host() }.exceptionOrNull()

        assertEquals(Invitation.RouterShut(29453, "192.168.1.23", relayDown = "busy"), (failure as NoWayInException).why)
    }

    @Test
    fun aTableThatWasOpenIsNotOpenedAgain() = runBlocking {
        val ended = IOException("the table failed")

        for (way in listOf(RelayedIfShut(open, far), RelayedIfShut(shut, far))) {
            assertSame(ended, runCatching { way.opening(1) { throw ended } }.exceptionOrNull())
        }
    }
}
