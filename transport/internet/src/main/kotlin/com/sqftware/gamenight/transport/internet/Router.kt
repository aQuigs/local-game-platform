package com.sqftware.gamenight.transport.internet

import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// How long before a door shuts the next is opened: time for a relay that is down to come back, and for guests to follow
private val AHEAD = 10.minutes
private val TRY_EVERY = 30.seconds

/** What stands between this device and the internet. */
interface Router {
    /**
     * Lets devices anywhere reach this one's [port] for as long as [whileOpen] runs, which is told where they find it. Fails
     * with a [com.sqftware.gamenight.platform.NoWayInException] if they cannot be let in.
     */
    suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T
}

/** A router whose owner has it send the port on, and says its [address]. */
class OpenedByHand(private val address: String) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = whileOpen(Door(address, port))
}

/** As [Router.opening], however long a door lasts: another is opened before it shuts, which [onMoved] is told of. Fails once none is open. */
internal suspend fun <T> Router.keepingOpen(port: Int, onMoved: (Door) -> Unit, whileOpen: suspend (Door) -> T): T = coroutineScope {
    val first = CompletableDeferred<Door>()
    val doors = AtomicInteger()

    fun openDoor(): Job = launch {
        try {
            opening(port) { door ->
                doors.incrementAndGet()
                if (!first.complete(door)) onMoved(door)

                try {
                    delay(door.lasts - AHEAD)
                    withTimeoutOrNull(AHEAD) {
                        while (true) {
                            openDoor().join()
                            delay(TRY_EVERY)
                        }
                    }
                } finally {
                    doors.decrementAndGet()
                }
            }
            throw IOException("The way in has shut, and there was no other")
        } catch (shut: IOException) {
            if (doors.get() == 0) throw shut
        }
    }

    openDoor()
    whileOpen(first.await()).also { coroutineContext.cancelChildren() }
}
