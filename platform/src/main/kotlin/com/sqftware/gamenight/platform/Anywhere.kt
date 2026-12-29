package com.sqftware.gamenight.platform

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException

private val TRY_AGAIN = 1.seconds

// Longer than a guest waits between tries, so that a search too slow for one is over by the next
private val LOOKS_ON_FOR = 3.seconds

// Sooner than that, for one search to serve every check
private val CHECK_AGAIN = 2.seconds

/**
 * The ways to a [table] elsewhere: over the [internet], or in the [neighborhood], where it may be found once this device has joined its host's
 * network, whose router may not let it in by an invite. It is looked for in [scope], while there is no line to it.
 */
internal class Anywhere(private val table: () -> OpenTable, private val internet: Route, private val neighborhood: Neighborhood, scope: CoroutineScope) {
    private val nearby: SharedFlow<OpenTable> = neighborhood.search()
        .mapNotNull { found -> found.firstOrNull { table().isAlso(it) } }
        .shareIn(scope, SharingStarted.WhileSubscribed(LOOKS_ON_FOR.inWholeMilliseconds, replayExpirationMillis = 0), replay = 1)

    /** As [Route.visit], over whichever line is had first. The table nearby is tried for again until the invite has come to nothing. */
    suspend fun visit(visit: suspend (Connection) -> Unit) = coroutineScope {
        val isReached = MutableStateFlow(false)
        // Held while a line nearby is made, which is let finish though the invite has come to nothing
        val making = Mutex()
        lateinit var here: Job

        suspend fun Route.tryFor(table: OpenTable, other: Job) = visit(table) { line ->
            if (isReached.compareAndSet(false, true)) {
                other.cancel()
                visit(line)
            }
        }

        val elsewhere = launch(start = CoroutineStart.LAZY) {
            try {
                internet.tryFor(table(), other = here)
            } catch (unreachable: IOException) {
                making.withLock { here.cancel() }
                if (!isReached.value) throw unreachable
            }
        }
        // At once, so that a table already found is tried before the invite can come to nothing, as it does in no time without internet
        here = launch(start = CoroutineStart.UNDISPATCHED) {
            while (!isReached.value) {
                val found = nearby.first()

                try {
                    making.withLock { neighborhood.tryFor(found, other = elsewhere) }
                } catch (unreachable: IOException) {
                    delay(TRY_AGAIN)
                }
            }
        }
        elsewhere.start()
    }
}

/** Whether a guest who comes back to this table would reach it, by the ways that [VisitedTable.stay] has, tried again and again while this is collected. */
fun OpenTable.isLive(internet: Route, neighborhood: Neighborhood): Flow<Boolean> = channelFlow {
    val anywhere = Anywhere({ this@isLive }, internet, neighborhood, scope = this)

    while (true) {
        val isReached = try {
            if (far) anywhere.visit {} else neighborhood.visit(this@isLive) {}
            true
        } catch (unreachable: IOException) {
            false
        }

        send(isReached)
        delay(CHECK_AGAIN)
    }
}
