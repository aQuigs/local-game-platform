package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.platform.parted
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.platform.visit
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.transport.socket.freePort
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Against a relay of the test's own on this machine, which answers as bore's server does. */
class RelayTest {
    @get:Rule
    val deadline = hardDeadline()

    private val home = InetAddress.getLoopbackAddress()
    private val server = ServerSocket(0, 50, home)
    private val callers = ConcurrentHashMap<String, Socket>()
    private val asked = mutableListOf<Int>()
    @Volatile private var host: Socket? = null

    private val relay = Relay("127.0.0.1", server.localPort)
    private val room = Room(Countdown, host = "Ann")
    private val internet = DirectInternet(relay, freePort())

    init {
        server.forEachCaller { line ->
            val said = line.getInputStream().message()
            val (kind, what) = Regex("""\{"(\w+)":"?([^"}]*)"?\}""").matchEntire(said)!!.destructured

            if (kind == "Hello") serveHost(line, what.toInt()) else splice(line, callers.remove(what)!!)
        }
    }

    private fun serveHost(line: Socket, port: Int) {
        asked += port
        host = line

        ServerSocket().use { outside ->
            outside.reuseAddress = true
            outside.bind(java.net.InetSocketAddress(home, port))
            outside.forEachCaller { caller ->
                val id = "${UUID.randomUUID()}"
                callers[id] = caller
                line.say("""{"Connection":"$id"}""")
            }

            line.say("""{"Hello":${outside.localPort}}""")
            while (true) {
                line.say("\"Heartbeat\"")
                Thread.sleep(100)
            }
        }
    }

    private fun splice(one: Socket, other: Socket) {
        fun carry(from: Socket, to: Socket) = thread(isDaemon = true) {
            runCatching { from.getInputStream().transferTo(to.getOutputStream()) }
            from.close()
            to.close()
        }

        carry(one, other)
        carry(other, one)
    }

    private fun ServerSocket.forEachCaller(serve: (Socket) -> Unit) = thread(isDaemon = true) {
        while (!isClosed) {
            val caller = runCatching { accept() }.getOrNull() ?: break
            thread(isDaemon = true) { runCatching { serve(caller) } }
        }
    }

    private fun Socket.say(message: String) = synchronized(this) { getOutputStream().write(message.toByteArray() + 0) }

    private fun InputStream.message() = generateSequence { read().takeIf { it > 0 } }.joinToString("") { "${it.toChar()}" }

    @After
    fun unplug() = server.close()

    @Test
    fun aGuestIsSeatedThroughTheRelayAndToldWhenTheTableEnds() = runBlocking(Dispatchers.Default) {
        withTimeout(60_000) {
            internet.open(Sign("Ann", Countdown.name), address = null, room::serve) { invite ->
                val (bea, visiting) = visit(internet, internet.tableAt(invite)!!, "Bea")
                assertEquals(listOf("Ann", "Bea"), bea.place().players)

                room.close()
                visiting.join()
                assertEquals(Parting.ENDED, bea.parted())
            }
        }
    }

    @Test
    fun aDroppedRelayIsAskedForTheSamePortSoThatInvitesStayGood() = runBlocking(Dispatchers.Default) {
        withTimeout(60_000) {
            internet.open(Sign("Ann", Countdown.name), address = null, room::serve) { invite ->
                host!!.close()
                while (asked.size < 2) delay(50)

                val (bea) = visit(internet, internet.tableAt(invite)!!, "Bea").also { delay(200) }
                assertEquals(listOf("Ann", "Bea"), bea.place().players)
                assertEquals(listOf(0, Invite.read(invite)!!.door.port), asked)
            }
        }
    }

    @Test
    fun aRelayThatCannotBeReachedOpensNothing() = runBlocking(Dispatchers.Default) {
        server.close()

        assertTrue(runCatching { relay.opening(freePort()) { } }.exceptionOrNull() is IOException)
    }

    private class Shut(private val why: IOException) : Router {
        override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = throw why
    }

    @Test
    fun theRelayIsOnlyForThoseWhoseRouterIsShut() = runBlocking {
        val open = OpenedByHand("203.0.113.7")
        val shut = NoWayInException(Invitation.RouterShut(29453, "192.168.1.23"))
        val far = OpenedByHand("203.0.113.99")

        suspend fun Router.host() = opening(1) { it.host }

        assertEquals("203.0.113.7", RelayedIfShut(open, far).host())
        assertEquals("203.0.113.99", RelayedIfShut(Shut(shut), far).host())
        assertSame("the router's owner may yet open it", shut, runCatching { RelayedIfShut(Shut(shut), Shut(IOException())).host() }.exceptionOrNull())

        val ended = IOException("the table failed")
        val failure = runCatching { RelayedIfShut(open, far).opening(1) { throw ended } }.exceptionOrNull()
        assertSame("a table that was open is not opened again", ended, failure)
    }
}
