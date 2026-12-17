package com.sqftware.gamenight.platform

import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

// How long a table that is closing waits for the lines it is still serving to be told so
private const val GOODBYE_MILLIS = 1_000L

// A table here is reached by typing this and its number, and nothing else that is typed could name one
private const val TYPED = "10.0.0."

// What is typed, or the code a host's lobby shows for it on a local network
private val PLACE = Regex("""(?:http://)?(${TYPED.replace(".", "\\.")}[0-9]+)(?::[0-9]+/join)?""")

/**
 * A neighborhood with no network under it: whatever shares one instance is nearby. A table opened on it is found and
 * reached by anything else holding it, over lines a test can cut, and a test can have it fail the ways a network does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TestNeighborhood : Neighborhood {
    /** A table, what a guest types to reach it, and the scope whose children are the lines it is [serving]. */
    private class Opened(val id: String, val sign: StateFlow<Sign>, val typed: String, val serve: suspend (Connection) -> Unit, val serving: CoroutineScope) {
        val lines = mutableListOf<TestLine>()
        var closed = false
    }

    private val open = MutableStateFlow(emptyList<Opened>())
    private val opened = AtomicInteger()

    /** While set, no table can be opened, as on a device with no network to open one on. */
    @Volatile
    var cannotOpen = false

    /** While set, a table that is found cannot be reached, as when its host has gone out of range. */
    @Volatile
    var cannotReach = false

    /** A test sets it to false for a device that is on no network. Tables are opened and reached regardless. */
    override val reachable = MutableStateFlow(true)

    override val tables: Flow<List<OpenTable>> = open.flatMapLatest { now ->
        // Over no tables at all, combining them would never answer
        combine(now.map { it.sign } + flowOf(null)) { signs -> now.mapIndexed { index, it -> OpenTable(it.id, signs[index], at = it.typed) } }
    }.distinctUntilChanged()

    override suspend fun <T> open(sign: StateFlow<Sign>, serve: suspend (Connection) -> Unit, whileOpen: suspend (typed: StateFlow<List<String>>) -> T): T {
        // No network opens a table at once, so whoever asks for one can be cancelled before it is open
        yield()

        if (cannotOpen) {
            throw IOException("No table can be opened here")
        }

        // The lines are served beside whoever opened the table, not under it: as on a network, they outlive it by a
        // moment even when it is cancelled. And a line that fails takes only itself down, never the lines beside it.
        val serving = CoroutineScope(currentCoroutineContext().minusKey(Job) + SupervisorJob())
        val number = opened.incrementAndGet()
        val table = Opened("table-$number", sign, "$TYPED$number", serve, serving)
        open.update { it + table }

        try {
            return whileOpen(MutableStateFlow(listOf(table.typed)))
        } finally {
            open.update { it - table }
            val lines = synchronized(table) {
                table.closed = true
                table.lines.toList()
            }
            val served = serving.coroutineContext.job.children.toList()

            // As a table on a network does: a line still being served has a moment to be told the table has
            // closed, and is then dropped whether or not it was
            withContext(NonCancellable) {
                withTimeoutOrNull(GOODBYE_MILLIS) { served.joinAll() }
                lines.forEach { it.close() }
                serving.coroutineContext.job.cancelAndJoin()
            }
        }
    }

    // As on a network: what is typed need only read as a place a table could be, and nothing is known of the table there
    override fun tableAt(typed: String): OpenTable? = PLACE.matchEntire(typed.trim())?.let { OpenTable(it.groupValues[1], sign = null) }

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T {
        // Nor is a table reached at once
        yield()

        val reached = open.value.firstOrNull { it.id == table.id || it.typed == table.id }?.takeUnless { cannotReach }
        // Nothing reads back what these carry, which over a whole night is more than fits
        val (hostEnd, guestEnd) = connectedLines(keep = false)

        // Held against the table closing, so that every line it is handed is one its closing drops
        val served = reached != null && synchronized(reached) {
            if (!reached.closed) {
                reached.lines += hostEnd
                reached.serving.launch {
                    try {
                        reached.serve(hostEnd)
                    } finally {
                        hostEnd.close()
                    }
                }
            }

            !reached.closed
        }

        if (!served) {
            throw IOException("$table cannot be reached")
        }

        try {
            return visit(guestEnd)
        } finally {
            guestEnd.close()
        }
    }

    /** Cuts every line and keeps any more from being had, so that whoever was on one is left to do without. */
    suspend fun goOutOfRange() {
        cannotReach = true
        cutLines()
    }

    /** Cuts every line to every open table with nothing said, as when a device walks out of range. The tables stay open. */
    suspend fun cutLines() {
        open.value.flatMap { table -> synchronized(table) { table.lines.toList() } }.forEach { it.close() }
    }
}
