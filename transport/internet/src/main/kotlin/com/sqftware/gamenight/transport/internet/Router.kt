package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.invitation
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException

// How long before a door shuts the next is opened: time for a relay that is down to come back, and for guests to follow
private val AHEAD = 10.minutes
private val TRY_EVERY = 30.seconds

// Soon at first where there is no door at all, as a network just joined may not be ready
private val REOPEN_AFTER = 5.seconds
private val REOPEN_EVERY = 1.minutes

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

/** Keeps a door open, however long each lasts: another is opened before it shuts. [onOpen] is told of each. Fails once none is open. */
@OptIn(ExperimentalAtomicApi::class)
internal suspend fun Router.keepOpen(port: Int, onOpen: (Door) -> Unit): Unit = coroutineScope {
    val doors = AtomicInt(0)

    fun openDoor(): Job = launch {
        try {
            opening(port) { door ->
                doors.incrementAndFetch()
                onOpen(door)

                try {
                    delay(door.lasts - AHEAD)
                    withTimeoutOrNull(AHEAD) {
                        while (true) {
                            openDoor().join()
                            delay(TRY_EVERY)
                        }
                    }
                } finally {
                    doors.decrementAndFetch()
                }
            }
            throw IOException("The way in has shut, and there was no other")
        } catch (shut: IOException) {
            if (doors.load() == 0) throw shut
        }
    }

    openDoor()
}

/**
 * As [Router.opening], through the latest of these: each is the way in from a network this device has joined, where the doors of the last
 * lead nowhere. [onMoved] is told of every door after the first. Fails only if the first lets nobody in: after that another is tried for
 * until one is open, and meanwhile [onShut] is told why none is.
 */
internal suspend fun <T> Flow<Router>.keepingOpen(port: Int, onMoved: (Door) -> Unit, onShut: (Invitation) -> Unit, whileOpen: suspend (Door) -> T): T = coroutineScope {
    val first = CompletableDeferred<Door>()

    launch {
        // Told at once, as closing the last door can take a while
        onEach { if (first.isCompleted) onShut(Invitation.Opening) }.collectLatest { router ->
            var pause = REOPEN_AFTER

            while (true) {
                try {
                    router.keepOpen(port) { door ->
                        pause = REOPEN_AFTER
                        if (!first.complete(door)) onMoved(door)
                    }
                } catch (shut: IOException) {
                    if (!first.isCompleted) throw shut
                    onShut(shut.invitation)
                }

                delay(pause)
                pause = minOf(pause * 2, REOPEN_EVERY)
            }
        }
    }

    whileOpen(first.await()).also { coroutineContext.cancelChildren() }
}
