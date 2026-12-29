package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.HostedTable
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.platform.TestPresence
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.platform.visit
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.transport.socket.freePort
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.apache.sshd.common.forward.PortForwardingEventListener
import org.apache.sshd.common.session.Session
import org.apache.sshd.common.util.net.SshdSocketAddress
import org.apache.sshd.server.Environment
import org.apache.sshd.server.ExitCallback
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.channel.ChannelSession
import org.apache.sshd.server.command.Command
import org.apache.sshd.server.forward.AcceptAllForwardingFilter
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider
import org.apache.sshd.server.shell.ShellFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val MUCH = 20 * 1024 * 1024

/** Against a server of the test's own on this machine, which answers as Pinggy's is said to. */
class PinggyTest {
    @get:Rule
    val deadline = hardDeadline()

    private val opened = ConcurrentHashMap<Session, CompletableFuture<Int>>()
    private var says: (port: Int) -> String = { "You are not authenticated.\r\n\r\ntcp://localhost:$it\r\n" }

    private val server = SshServer.setUpDefaultServer().apply {
        host = "127.0.0.1"
        keyPairProvider = SimpleGeneratorHostKeyProvider()
        setPasswordAuthenticator { name, password, _ -> name == "tcp" && password.isEmpty() }
        forwardingFilter = AcceptAllForwardingFilter.INSTANCE
        shellFactory = ShellFactory { Shell() }
        addPortForwardingEventListener(object : PortForwardingEventListener {
            override fun establishedExplicitTunnel(
                session: Session?,
                local: SshdSocketAddress?,
                remote: SshdSocketAddress?,
                localForwarding: Boolean,
                bound: SshdSocketAddress?,
                reason: Throwable?,
            ) {
                bound?.let { portOf(session!!).complete(it.port) }
            }
        })
        start()
    }

    private inner class Shell : Command {
        private lateinit var out: OutputStream

        override fun setOutputStream(output: OutputStream) {
            out = output
        }

        override fun start(channel: ChannelSession, environment: Environment) {
            portOf(channel.session).thenAccept {
                out.write(says(it).toByteArray())
                out.flush()
            }
        }

        override fun setInputStream(input: InputStream) = Unit

        override fun setErrorStream(error: OutputStream) = Unit

        override fun setExitCallback(callback: ExitCallback) = Unit

        override fun destroy(channel: ChannelSession) = Unit
    }

    private fun portOf(session: Session) = opened.computeIfAbsent(session) { CompletableFuture() }

    private val pinggy = Pinggy("127.0.0.1", server.port)
    private val room = Room(Countdown, host = "Ann")
    private val internet = DirectInternet(pinggy, freePort())

    private suspend fun <T> open(whileOpen: suspend (String) -> T) = internet.open("Ann", address = null, room::serve, whileOpen = whileOpen)

    @After
    fun unplug() {
        server.stop(true)
        talker.close()
    }

    @Test
    fun aGuestIsSeatedThroughIt() = runBlocking(Dispatchers.Default) {
        open { invite ->
            assertEquals(Door("127.0.0.1", opened.values.single().get()), Invite.read(invite)!!.door)

            val (bea, visiting) = visit(internet, internet.tableAt(invite)!!, "Bea")
            assertEquals(listOf("Ann", "Bea"), bea.place().players)
            visiting.cancel()
        }

        while (server.activeSessions.isNotEmpty()) delay(50)
    }

    @Test
    fun aGuestPlaysOnPastTheTimeItsAddressLasts() = runBlocking(Dispatchers.Default) {
        val ann = HostedTable(Countdown, "Ann", Rules.DEFAULT, seeds = { 0 })
        // So the next is opened after a second
        val internet = DirectInternet(Pinggy("127.0.0.1", server.port, lasts = 10.minutes + 1.seconds), freePort())
        val hosting = launch { ann.invite(internet) }
        val invites = ann.invitation.filterIsInstance<Invitation.Open>()
        val invite = invites.first().code

        val visits = Visits(TestStore())
        val bea = visits.to(internet.tableAt(invite)!!)
        val visiting = launch { bea.stay("Bea", Duration.ZERO, internet, TestNeighborhood(), TestPresence()) }
        val key = bea.visit.first { it.place != null }.key
        ann.deal()

        val moved = invites.first { it.code != invite }.code
        while (bea.table.id != internet.tableAt(moved)!!.id) delay(50)
        delay(1.seconds)
        opened.entries.single { it.value.get() == Invite.read(invite)!!.door.port }.key.close(true)
        delay(1.seconds)

        bea.visit.value.run { assertEquals(listOf(key, null, false), listOf(this.key, parted, returning)) }
        assertEquals(emptySet<Seat>(), ann.place.first().away)
        assertEquals("the old invite leads there too", bea.table.id, visits.to(internet.tableAt(invite)!!).table.id)

        ann.leave()
        visiting.cancel()
        hosting.join()
    }

    @Test
    fun theHostLearnsThatItHungUp() = runBlocking(Dispatchers.Default) {
        val invites = Channel<Invitation>(Channel.UNLIMITED)

        internet.open("Ann", address = null, room::serve, onMoved = invites::trySend) {
            server.stop(true)
            assertEquals(Invitation.Failed, invites.receive())
        }
    }

    /** Says [MUCH] to whoever comes. */
    private val talker = ServerSocket(0).also { all ->
        thread(isDaemon = true) {
            runCatching {
                while (true) {
                    val line = all.accept()
                    thread(isDaemon = true) { runCatching { line.use { it.getOutputStream().write(ByteArray(MUCH)) } } }
                }
            }
        }
    }

    private fun load(door: Door) = Socket("127.0.0.1", door.port).use { it.getInputStream().transferTo(OutputStream.nullOutputStream()) }

    @Test
    fun guestsLoadMuchAtOnce() = runBlocking(Dispatchers.Default) {
        repeat(3) {
            pinggy.opening(talker.localPort) { door ->
                assertEquals(List(4) { MUCH.toLong() }, List(4) { async(Dispatchers.IO) { load(door) } }.awaitAll())
            }
        }
    }

    // What nobody catches closes the app on a phone
    @Test
    fun itsHangingUpWhileGuestsLoadIsCaught() = runBlocking(Dispatchers.Default) {
        val uncaught = ConcurrentLinkedQueue<Throwable>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, failure -> uncaught += failure }

        try {
            // It takes some luck to fail
            repeat(25) {
                val failure = runCatching {
                    pinggy.opening(talker.localPort) { door ->
                        repeat(12) { launch(Dispatchers.IO) { runCatching { load(door) } } }
                        delay(100)
                        server.activeSessions.forEach { it.close(true) }
                        awaitCancellation()
                    }
                }.exceptionOrNull()
                assertTrue("$failure", failure is IOException)
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
        assertEquals(emptyList<Throwable>(), uncaught.toList())
    }

    @Test
    fun whatItSaysInsteadOfAnAddressIsPassedOn() = runBlocking(Dispatchers.Default) {
        says = { "Too many tunnels\r\n" }

        val failure = runCatching { Pinggy("127.0.0.1", server.port, answeredWithin = 3.seconds).opening(freePort()) { } }.exceptionOrNull()
        assertTrue("$failure", failure is IOException && "Too many tunnels" in failure.message!!)
    }

    @Test
    fun oneThatCannotBeReachedOpensNothing() = runBlocking(Dispatchers.Default) {
        server.stop(true)

        assertTrue(runCatching { pinggy.opening(freePort()) { } }.exceptionOrNull() is IOException)
    }
}
