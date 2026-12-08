package com.sqftware.gamenight.device

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.allowTheLocalNetwork
import com.sqftware.gamenight.platform.Countdown
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.platform.visit
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.Door
import com.sqftware.gamenight.transport.internet.Router
import com.sqftware.gamenight.transport.internet.UpnpRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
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

    private val room = Room(Countdown, Countdown.wire, host = "Ann")
    private val sign = Sign("Ann", Countdown.name)

    private val toThisDevice = object : Router {
        override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = whileOpen(Door("127.0.0.1", port))
    }

    @Before
    fun asAPlayerWhoSaidYes() = allowTheLocalNetwork()

    @Test
    fun aGuestWithAnInviteIsSeated() = runBlocking(Dispatchers.Main) {
        val internet = DirectInternet(toThisDevice)

        internet.open(sign, address = null, room::serve) { invite ->
            val (bea) = visit(internet, internet.tableAt(invite)!!, Countdown.wire, "Bea")

            assertEquals(listOf("Ann", "Bea"), bea.place().players)
            coroutineContext.cancelChildren()
        }
    }

    @Test
    fun theEmulatorsRouterLetsNobodyIn() = runBlocking(Dispatchers.Main) {
        val opening = runCatching { DirectInternet(UpnpRouter()).open(sign, address = null, room::serve) { } }

        assertTrue("$opening", (opening.exceptionOrNull() as? NoWayInException)?.why is Invitation.RouterShut)
    }
}
