package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Connection
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.ChannelOverflow
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketChannelsConfig
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val PATH = "/table"

// A device that has gone, out of range or asleep, says nothing: only its silence shows. So each end asks the other this
// often whether it is still there, and takes it for gone after twice as long with no answer.
private val ASK_EVERY = 3.seconds

// Far more than a table of cards comes to, and little enough that a stranger on the network cannot fill the host's memory
private const val LARGEST_MESSAGE = 256 * 1024L

// How long an end that is closing waits for the other to hear of it
private const val GOODBYE_MILLIS = 1_000L

/**
 * Messages wait in memory on their way in and out, and anyone on the network may connect. So an end that sends faster
 * than it is read is made to wait, and one that will not read what it is sent, where waiting would only hold the answers
 * to its own pings, is cut off.
 */
private fun WebSocketChannelsConfig.heldInMemory() {
    incoming = bounded(16)
    outgoing = bounded(64, ChannelOverflow.CLOSE)
}

/**
 * Opens a table to the devices on this one's local network for as long as [whileOpen] runs, handing [serve] a line to
 * each device that connects. [whileOpen] is told the port they reach it on. When it is done, a line still being served
 * has a moment to be told so before it is cut. [askEvery] sets how soon a device that has gone silent is taken for gone.
 */
suspend fun <T> hostOverLan(serve: suspend (Connection) -> Unit, askEvery: Duration = ASK_EVERY, whileOpen: suspend (port: Int) -> T): T {
    val server = embeddedServer(io.ktor.server.cio.CIO, port = 0) {
        install(io.ktor.server.websocket.WebSockets) {
            pingPeriod = askEvery
            timeout = askEvery * 2
            maxFrameSize = LARGEST_MESSAGE
            channels { heldInMemory() }
        }

        routing { webSocket(PATH) { serve(SocketLine(this)) } }
    }

    try {
        server.startSuspend()

        return whileOpen(server.engine.resolvedConnectors().first().port)
    } finally {
        // Those still being served get the first moment to finish, and the second to stop once they are told to
        withContext(NonCancellable) { server.stopSuspend(GOODBYE_MILLIS, GOODBYE_MILLIS * 2) }
    }
}

/**
 * Reaches the table a device at [host] opened on [port], and runs [visit] with the line to it, which is cut when [visit]
 * is done. Fails with an [IOException], and nothing else, if no table answers there.
 */
suspend fun <T> visitOverLan(host: String, port: Int, askEvery: Duration = ASK_EVERY, visit: suspend (Connection) -> T): T {
    val client = HttpClient(io.ktor.client.engine.cio.CIO) {
        install(io.ktor.client.plugins.websocket.WebSockets) {
            // This end, too, gives up after twice as long with no answer: the library fixes that at twice the interval
            pingIntervalMillis = askEvery.inWholeMilliseconds
            maxFrameSize = LARGEST_MESSAGE
            channels { heldInMemory() }
        }
    }

    try {
        val socket = try {
            // A device can take the call and then never answer it, as an app frozen in the background does, and
            // nothing else gives up on that
            withTimeoutOrNull(askEvery * 2) { client.webSocketSession(host = host, port = port, path = PATH) }
        } catch (failure: Exception) {
            // What answers without being a table, a web server say, fails in ways of the library's own that no caller
            // should have to know. Only this coroutine being cancelled is let through as it is.
            currentCoroutineContext().ensureActive()
            throw failure as? IOException ?: IOException("What answered at $host:$port is not a table", failure)
        } ?: throw IOException("Nothing at $host:$port answered")

        return visit(SocketLine(socket))
    } finally {
        // Cut, not closed with a goodbye: a goodbye waits for an answer, and a host that has gone silent never gives one
        client.cancel()
        client.close()
    }
}

private class SocketLine(private val socket: WebSocketSession) : Connection {
    private val closed = CompletableDeferred<Unit>()

    /**
     * Ends when the socket does, however that is, and as soon as this end has closed the line: after its goodbye the
     * library stops asking a silent device whether it is still there, so nothing else would end it.
     */
    override val incoming: Flow<String> = flow {
        while (true) {
            val frame = select<Frame?> {
                socket.incoming.onReceiveCatching { it.getOrNull() }
                closed.onAwait { null }
            } ?: break

            if (frame is Frame.Text) {
                emit(frame.readText())
            }
        }
    }

    override suspend fun send(message: String) {
        try {
            socket.send(Frame.Text(message))
        } catch (down: Exception) {
            // A closed socket refuses a send with the same exception a cancelled coroutine gets, so only this tells them apart
            currentCoroutineContext().ensureActive()
        }
    }

    override suspend fun close() {
        // A goodbye waits for the socket to take it, which one clogged by a device that has stopped reading may never do
        withTimeoutOrNull(GOODBYE_MILLIS) { socket.close() }
        closed.complete(Unit)
    }
}
