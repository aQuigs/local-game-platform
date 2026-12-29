package com.sqftware.gamenight.transport.socket

import com.sqftware.gamenight.platform.Connection
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.Route
import io.ktor.server.routing.routing
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.ChannelOverflow
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketChannelsConfig
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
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
import kotlinx.io.IOException

private const val PATH = "/table"

// A device that has gone, out of range or asleep, says nothing: only its silence shows. So each end asks the other this
// often whether it is still there, and takes it for gone after twice as long with no answer. To the host any word is as good
// as an answer, which a browser may be long in giving: the question waits behind all that it is loading.
private val ASK_EVERY = 3.seconds

/** How long a device that has reached the host may take to say anything at all. A browser hears that it has reached it only after all that it is loading. */
val FIRST_WORD_WITHIN = 2.minutes

/** The most a guest takes in one message: far more than a table of cards comes to, and little enough that a stranger on the network cannot fill the host's memory. */
const val LARGEST_MESSAGE = 256 * 1024L

/** The most letters that may be packed in one, which is a third longer once sealed for a friend elsewhere, with room to spare for the few words around them. */
const val MOST_PACKED = LARGEST_MESSAGE / 2

// A guest only asks for a seat, makes moves and chats
private const val LARGEST_FROM_GUEST = 16 * 1024L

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
 * Opens a table to the devices that can reach this one for as long as [whileOpen] runs, handing [serve] a line to each
 * device that connects. It opens on [port], or on any free one when that cannot be had or is 0, and [whileOpen] is
 * told which. When it is done, a line still being served has a moment to be told so before it is cut. [askEvery] sets
 * how soon a device that has gone silent is taken for gone. [alongside] is whatever else is served there.
 */
suspend fun <T> hostOverSocket(
    serve: suspend (Connection) -> Unit,
    port: Int,
    askEvery: Duration = ASK_EVERY,
    alongside: Route.() -> Unit = {},
    whileOpen: suspend (port: Int) -> T,
): T {
    fun listenOn(port: Int): CIOApplicationEngine.Configuration.() -> Unit = {
        // For a table that is opened again at once to have the port it had, which its last guests' lines hold on to for a while
        reuseAddress = true
        connector { this.port = port }
    }

    fun tableOn(port: Int) = embeddedServer(io.ktor.server.cio.CIO, configure = listenOn(port)) {
        install(io.ktor.server.websocket.WebSockets) {
            pingPeriod = askEvery
            timeout = askEvery * 2
            maxFrameSize = LARGEST_FROM_GUEST
            channels { heldInMemory() }
            extensions { deflated(LARGEST_FROM_GUEST) }
        }

        routing {
            webSocket(PATH) {
                try {
                    if (call.isFromAnotherSite) {
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Not from this table's page"))
                    } else {
                        val usual = timeoutMillis
                        timeoutMillis = FIRST_WORD_WITHIN.inWholeMilliseconds
                        // Has the library ask anew, and wait as long from now
                        serve.loggingFailure()(SocketLine(this, onHeard = { timeoutMillis = usual }))
                    }
                } finally {
                    // Left to itself, the library waits for the other end to hang up too, and goes on holding what it sends
                    cancel()
                }
            }
            alongside()
        }
    }

    var server = tableOn(port)

    try {
        try {
            server.startSuspend()
        } catch (taken: Exception) {
            currentCoroutineContext().ensureActive()
            // Put away like any other: all of it but its socket was made ready
            server.stopSuspend(0, 0)
            server = tableOn(0)
            server.startSuspend()
        }

        return whileOpen(server.engine.resolvedConnectors().first().port)
    } finally {
        // Those still being served get the first moment to finish, and the second to stop once they are told to
        withContext(NonCancellable) { server.stopSuspend(GOODBYE_MILLIS, GOODBYE_MILLIS * 2) }
    }
}

/**
 * Any site open in a browser on this network can reach this device through it, and take a seat at the table. Browsers say
 * which site is asking, and the app says nothing.
 */
private val ApplicationCall.isFromAnotherSite: Boolean
    get() = request.headers[HttpHeaders.Origin].let { it != null && it != "http://${request.headers[HttpHeaders.Host]}" }

/** The WebSocket library hands a failure to a logger that goes nowhere on Android, and it would otherwise never be seen. */
private fun (suspend (Connection) -> Unit).loggingFailure(): suspend (Connection) -> Unit = { line ->
    try {
        this(line)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Throwable) {
        log("Sockets", "Serving a line failed: ${failure.stackTraceToString()}")
        throw failure
    }
}

/** No table answered where one was looked for. */
class UnreachableException(where: String, cause: Throwable?) : IOException("No table answers at $where", cause)

/**
 * Reaches the table a device at [host] opened on [port], and runs [visit] with the line to it, which is cut when [visit]
 * is done. The line is made within [connecting]. Fails with an [UnreachableException], and nothing else, if there is none
 * to be had.
 */
suspend fun <T> visitOverSocket(
    host: String,
    port: Int,
    askEvery: Duration = ASK_EVERY,
    connecting: suspend (connect: suspend () -> Unit) -> Unit = { connect -> connect() },
    visit: suspend (Connection) -> T,
): T {
    val client = HttpClient(io.ktor.client.engine.cio.CIO) {
        // Whatever answers could send a guest on to anywhere, from an address it was given as one nearby
        followRedirects = false

        install(io.ktor.client.plugins.websocket.WebSockets) {
            // This end, too, gives up after twice as long with no answer: the library fixes that at twice the interval
            pingIntervalMillis = askEvery.inWholeMilliseconds
            maxFrameSize = LARGEST_MESSAGE
            channels { heldInMemory() }
            extensions { deflated(LARGEST_MESSAGE) }
        }
    }

    try {
        var socket: WebSocketSession? = null

        try {
            connecting {
                // A device can take the call and then never answer it, as an app frozen in the background does, and
                // nothing else gives up on that
                socket = withTimeoutOrNull(askEvery * 2) { client.webSocketSession(host = host, port = port, path = PATH) }
            }
        } catch (failure: Exception) {
            // What answers without being a table, a web server say, fails in ways of the library's own that no caller
            // should have to know. Only this coroutine being cancelled is let through as it is.
            currentCoroutineContext().ensureActive()
            throw UnreachableException("$host:$port", failure)
        }

        return visit(SocketLine(socket ?: throw UnreachableException("$host:$port", cause = null)))
    } finally {
        // Cut, not closed with a goodbye: a goodbye waits for an answer, and a host that has gone silent never gives one
        client.cancel()
        client.close()
    }
}

private class SocketLine(private val socket: WebSocketSession, private val onHeard: () -> Unit = {}) : Connection {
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
                onHeard()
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
