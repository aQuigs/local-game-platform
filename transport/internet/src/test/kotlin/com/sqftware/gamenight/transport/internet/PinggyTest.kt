package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.platform.place
import com.sqftware.gamenight.platform.visit
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.transport.socket.freePort
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CompletableFuture
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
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

/** Against a server of the test's own on this machine, which answers as Pinggy's is said to. */
class PinggyTest {
    @get:Rule
    val deadline = hardDeadline()

    private val opened = CompletableFuture<Int>()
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
                bound?.let { opened.complete(it.port) }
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
            opened.thenAccept {
                out.write(says(it).toByteArray())
                out.flush()
            }
        }

        override fun setInputStream(input: InputStream) = Unit

        override fun setErrorStream(error: OutputStream) = Unit

        override fun setExitCallback(callback: ExitCallback) = Unit

        override fun destroy(channel: ChannelSession) = Unit
    }

    private val pinggy = Pinggy("127.0.0.1", server.port)
    private val room = Room(Countdown, host = "Ann")
    private val internet = DirectInternet(pinggy, freePort())

    private suspend fun <T> open(whileOpen: suspend (String) -> T) = internet.open(Sign("Ann", Countdown.name), address = null, room::serve, whileOpen)

    @After
    fun unplug() = server.stop(true)

    @Test
    fun aGuestIsSeatedThroughIt() = runBlocking(Dispatchers.Default) {
        open { invite ->
            assertEquals(Door("127.0.0.1", opened.get()), Invite.read(invite)!!.door)

            val (bea, visiting) = visit(internet, internet.tableAt(invite)!!, "Bea")
            assertEquals(listOf("Ann", "Bea"), bea.place().players)
            visiting.cancel()
        }

        while (server.activeSessions.isNotEmpty()) delay(50)
    }

    @Test
    fun theHostLearnsThatItHungUp() = runBlocking(Dispatchers.Default) {
        var isOpen = false

        val failure = runCatching {
            open<Unit> {
                isOpen = true
                server.stop(true)
                awaitCancellation()
            }
        }.exceptionOrNull()

        assertTrue("$failure", isOpen && failure is IOException)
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
