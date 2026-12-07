package com.sqftware.gamenight.platform

import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen

private val LOOK_AGAIN = 3.seconds

/** What a host puts up for devices looking for a table: who is hosting, and the game played there. */
data class Sign(val host: String, val game: String)

/**
 * A table open nearby. A table that was typed has no [sign] until its host answers: all it goes by is its [id], which is
 * where it was typed to be.
 */
data class OpenTable(val id: String, val sign: Sign?)

/** How devices near each other open tables and find them. Whatever it cannot do, it fails at with an [IOException]. */
interface Neighborhood {
    /**
     * Opens a table under [sign] for as long as [whileOpen] runs, handing [serve] a line to each device that reaches it.
     * [whileOpen] is told what a guest who does not find the table can type instead: any one of [typed], the best first.
     */
    suspend fun <T> open(sign: Sign, serve: suspend (Connection) -> Unit, whileOpen: suspend (typed: List<String>) -> T): T

    /** Whether this device can reach any nearby right now: over local Wi-Fi, whether it is on a network others can share. */
    val reachable: Flow<Boolean>

    /** The tables open nearby, looked for only while this is collected. */
    val tables: Flow<List<OpenTable>>

    /** The table a guest means by [typed], or null when that could not name one. Only a [visit] learns whether it is there. */
    fun tableAt(typed: String): OpenTable?

    /** Reaches [table] and runs [visit] with the line to it, which is closed when [visit] is done. */
    suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T
}

/** The [Neighborhood.tables], with none found while looking fails, and looked for again a moment later. */
fun Neighborhood.search(): Flow<List<OpenTable>> = tables.retryWhen { failure, _ ->
    if (failure !is IOException) return@retryWhen false

    emit(emptyList())
    delay(LOOK_AGAIN)
    true
}
