package com.sqftware.gamenight.transport.internet

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.copyAndClose
import io.ktor.utils.io.readByte
import io.ktor.utils.io.writeFully
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ANY_PORT = 0
private const val LONGEST_MESSAGE = 256

// It says something twice a second, if only that it is there
private val SILENT_FOR = 10.seconds
private val CALL_AGAIN = 2.seconds

private val HELLO = Regex("""\{"Hello":([0-9]+)\}""")
private val CONNECTION = Regex("""\{"Connection":"([0-9a-f-]+)"\}""")

/**
 * A server on the internet that hands on to this device whatever comes to a port there, for a device that no router lets
 * anyone reach. It is called as bore has it: https://github.com/ekzhang/bore
 */
class Relay(private val host: String = "bore.pub", private val port: Int = 7835) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = SelectorManager(Dispatchers.IO).use { selector ->
        // An invite has room for no other kind of address
        val address = withContext(Dispatchers.IO) { InetAddress.getAllByName(host).firstNotNullOfOrNull { (it as? Inet4Address)?.hostAddress } }
            ?: throw IOException("$host has no IPv4 address")

        suspend fun call(host: String, port: Int) = aSocket(selector).tcp().connect(InetSocketAddress(host, port))

        coroutineScope {
            val opened = CompletableDeferred<Int>()

            val relaying = launch {
                var outside = ANY_PORT

                while (true) {
                    try {
                        call(address, this@Relay.port).use { line ->
                            follow(line, outside, onOpen = { opened.complete(it); outside = it }) { id ->
                                call(address, this@Relay.port).use { far -> call("127.0.0.1", port).use { near -> join(far, near, id) } }
                            }
                        }
                    } catch (down: IOException) {
                        // One that was open is asked for again, as a phone changes networks and guests wait a while
                        if (opened.completeExceptionally(down)) return@launch
                    }
                    delay(CALL_AGAIN)
                }
            }

            try {
                whileOpen(Door(address, opened.await()))
            } finally {
                relaying.cancel()
            }
        }
    }

    /** Asks over [line] for [port] to be opened at the relay, then has [carry] see to each device that comes there. */
    private suspend fun follow(line: Socket, port: Int, onOpen: (Int) -> Unit, carry: suspend (id: String) -> Unit) = coroutineScope {
        val heard = line.openReadChannel()
        line.openWriteChannel().say("""{"Hello":$port}""")

        val answer = heard.message()
        onOpen(HELLO.matchEntire(answer)?.groupValues?.get(1)?.toInt() ?: throw IOException("The relay answered $answer"))

        try {
            while (true) {
                val id = CONNECTION.matchEntire(heard.message())?.groupValues?.get(1) ?: continue

                launch {
                    try {
                        carry(id)
                    } catch (hungUp: IOException) {
                        // As anyone who comes may
                    }
                }
            }
        } finally {
            coroutineContext.cancelChildren()
        }
    }

    private suspend fun join(far: Socket, near: Socket, id: String) = coroutineScope {
        val out = far.openWriteChannel()
        out.say("""{"Accept":"$id"}""")

        launch { far.openReadChannel().copyAndClose(near.openWriteChannel()) }.invokeOnCompletion { near.close() }
        near.openReadChannel().copyAndClose(out)
        coroutineContext.cancelChildren()
    }
}

/** Each message ends in a zero byte. */
private suspend fun ByteWriteChannel.say(message: String) {
    writeFully(message.toByteArray() + 0)
    flush()
}

private suspend fun ByteReadChannel.message(): String = withTimeoutOrNull(SILENT_FOR) {
    buildString {
        while (length < LONGEST_MESSAGE) {
            val next = readByte().toInt()
            if (next == 0) return@withTimeoutOrNull toString()
            append(next.toChar())
        }
    }
} ?: throw IOException("The relay has gone silent")

/** A [router], or where it lets nobody in, the [relay]. */
class RelayedIfShut(private val router: Router, private val relay: Router) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T {
        var isOpen = false
        val whileEitherOpen: suspend (Door) -> T = { door ->
            isOpen = true
            whileOpen(door)
        }

        return try {
            router.opening(port, whileEitherOpen)
        } catch (shut: IOException) {
            if (isOpen) throw shut

            try {
                relay.opening(port, whileEitherOpen)
            } catch (down: IOException) {
                // What the router's owner can do about it says more
                throw if (isOpen) down else shut
            }
        }
    }
}
