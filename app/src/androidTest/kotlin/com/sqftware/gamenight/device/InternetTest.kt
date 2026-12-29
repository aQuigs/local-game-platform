package com.sqftware.gamenight.device

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.allowTheLocalNetwork
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.platform.visit
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.OpenedByHand
import com.sqftware.gamenight.transport.internet.Pinggy
import com.sqftware.gamenight.transport.internet.UpnpRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Android's own ciphers and sockets, called from where the app's screens call, where Android throws at any network call. */
@RunWith(AndroidJUnit4::class)
class InternetTest {
    @get:Rule
    val deadline = hardDeadline()

    private val room = Room(Countdown, host = "Ann")

    @Before
    fun asAPlayerWhoSaidYes() = allowTheLocalNetwork()

    @Test
    fun aGuestWithAnInviteIsSeated() = runBlocking(Dispatchers.Main) {
        val internet = DirectInternet(OpenedByHand("127.0.0.1"))

        internet.open("Ann", address = null, room::serve) { invite ->
            val (bea, visiting) = visit(internet, internet.tableAt(invite)!!, "Bea")

            assertEquals(listOf("Ann", "Bea"), bea.place().players)
            visiting.cancel()
        }
    }

    @Test
    fun theEmulatorsRouterLetsNobodyIn() = runBlocking(Dispatchers.Main) {
        val opening = runCatching { DirectInternet(UpnpRouter({ null })).open("Ann", address = null, room::serve) { } }

        assertTrue("$opening", (opening.exceptionOrNull() as? NoWayInException)?.why is Invitation.RouterShut)
    }

    @Test
    fun aRelayIsLookedForWithoutHoldingUpTheScreen() = runBlocking(Dispatchers.Main) {
        val failure = runCatching { Pinggy("localhost", port = 9).opening(port = 9) { } }.exceptionOrNull()

        assertTrue("$failure", "refused" in "$failure")
    }
}
