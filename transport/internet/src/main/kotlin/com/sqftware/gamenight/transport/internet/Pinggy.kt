package com.sqftware.gamenight.transport.internet

import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import java.io.IOException
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val LASTS = 60.minutes
private val ANSWERED_WITHIN = 15.seconds
private val GOODBYE = 1.seconds
private val LOOK_EVERY = 200.milliseconds

// Patient, as guests cannot be told of a new address once the old one is gone, and a phone on mobile data is at times silent and has gone nowhere
private val ASK_EVERY = 15.seconds
private const val UNANSWERED = 4

private const val MOST_HEARD = 4096
private const val MOST_SHOWN = 200

// Something follows its last digit, or there may be more of them on their way
private val ADDRESS = Regex("""tcp://([A-Za-z0-9.-]+):([0-9]+)[^0-9]""")

/**
 * A server on the internet that hands on to this device whatever comes to an address there, for a device that no router
 * lets anyone reach. It is asked over SSH, as https://pinggy.io/docs/tcp_tunnels has it, and gives a new address each time,
 * for an hour. Its key is not checked, as it is trusted with nothing: the lines through it are sealed.
 */
class Pinggy(
    private val host: String = "free.pinggy.io",
    private val port: Int = 443,
    private val answeredWithin: Duration = ANSWERED_WITHIN,
    private val lasts: Duration = LASTS,
) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T {
        val session = session()

        try {
            val door = try {
                withContext(Dispatchers.IO) { session.open(port) }
            } catch (failure: Exception) {
                // The library fails in ways of its own
                currentCoroutineContext().ensureActive()
                throw IOException("$host: ${failure.message ?: failure}", failure)
            }

            return coroutineScope {
                val watching = launch {
                    while (session.isConnected) delay(LOOK_EVERY)
                    throw IOException("$host hung up")
                }

                whileOpen(door).also { watching.cancel() }
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                // Guests hear through it that the table has ended
                if (session.isConnected) delay(GOODBYE)
                session.disconnect()
            }
        }
    }

    private fun session() = JSch().getSession("tcp", host, port).apply {
        setPassword(ByteArray(0))
        setConfig("StrictHostKeyChecking", "no")
        setConfig("PreferredAuthentications", "password,keyboard-interactive")
        serverAliveInterval = ASK_EVERY.inWholeMilliseconds.toInt()
        serverAliveCountMax = UNANSWERED
        setDaemonThread(true)
    }

    private suspend fun Session.open(port: Int): Door {
        val heard = Heard()

        connect(answeredWithin.inWholeMilliseconds.toInt())
        setPortForwardingR(null, 0, "127.0.0.1", port)

        // Where the address is said, and left open for as long as it is to last
        (openChannel("shell") as ChannelShell).run {
            setPty(false)
            setOutputStream(heard, true)
            setExtOutputStream(heard, true)
            // Within the library's own 20 seconds. Given a deadline it waits only once, and the port's answer can come late and interrupt that
            connect()
        }

        withTimeoutOrNull(answeredWithin) {
            while (isConnected && ADDRESS !in heard.text) delay(LOOK_EVERY)
        }
        val (name, outside) = ADDRESS.find(heard.text)?.destructured ?: throw IOException("no address in “${heard.text.trim().take(MOST_SHOWN)}”")

        // An invite has room for no other kind of address
        val address = InetAddress.getAllByName(name).firstNotNullOfOrNull { (it as? Inet4Address)?.hostAddress }
            ?: throw IOException("$name has no IPv4 address")

        return Door(address, outside.toInt(), lasts)
    }
}

/** Takes in whatever it is sent at once: the library hears nothing else meanwhile. */
private class Heard : OutputStream() {
    private val soFar = StringBuffer()

    val text get() = soFar.toString()

    override fun write(byte: Int) {
        if (soFar.length < MOST_HEARD) soFar.append(byte.toChar())
    }
}
