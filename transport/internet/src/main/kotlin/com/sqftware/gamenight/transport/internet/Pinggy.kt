package com.sqftware.gamenight.transport.internet

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

private val LASTS = 60.minutes
private val ANSWERED_WITHIN = 15.seconds
private val GOODBYE = 1.seconds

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
        val selector = SelectorManager(Dispatchers.IO)
        // Not the caller's, which is over before its guests have heard that
        val meanwhile = CoroutineScope(Dispatchers.IO + CoroutineExceptionHandler { _, _ ->
            // A guest's line may fail as the server hangs up, before [listening] has heard it, which it ends too
        })

        try {
            // The name is looked up on the caller's thread, which may be the main one
            val ssh = saying { withContext(Dispatchers.IO) { withTimeoutOrNull(answeredWithin) { logIn(selector, port, meanwhile) } } ?: throw IOException("no answer") }
            val listening = meanwhile.async { ssh.listen() }

            return coroutineScope {
                val watching = launch { saying { listening.await() } }

                whileOpen(ssh.door()).also { watching.cancel() }
            }
        } finally {
            withContext(NonCancellable) {
                // Guests hear through it that the table has ended
                if (meanwhile.isActive) delay(GOODBYE)
                meanwhile.cancel()
                selector.close()
            }
        }
    }

    private suspend fun logIn(selector: SelectorManager, port: Int, meanwhile: CoroutineScope): Ssh {
        val socket = aSocket(selector).tcp().connect(host, this.port)
        meanwhile.coroutineContext.job.invokeOnCompletion { socket.close() }

        return Ssh(SshLine(socket.openReadChannel(), socket.openWriteChannel()), selector, port, meanwhile).also { it.logIn("tcp") }
    }

    private suspend fun Ssh.door(): Door {
        withTimeoutOrNull(answeredWithin) {
            ask()
            said.first { ADDRESS in it }
        }
        val (name, outside) = ADDRESS.find(said.value)?.destructured ?: throw IOException("$host: no address in “${said.value.trim().take(MOST_SHOWN)}”")

        return Door(ipv4(name), outside.toInt(), lasts)
    }

    /** Has whatever [act] fails by say where, and be of the one kind that is looked for. */
    private suspend fun <T> saying(act: suspend () -> T): T = try {
        act()
    } catch (failure: Exception) {
        // The library fails in ways of its own
        currentCoroutineContext().ensureActive()
        throw IOException("$host: ${failure.message ?: failure}", failure)
    }
}
