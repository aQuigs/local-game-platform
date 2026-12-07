package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow

/** What a host puts up for devices looking for a table: who is hosting, and the game played there. */
data class Sign(val host: String, val game: String)

/** A table open nearby, as a device looking for one finds it. [id] tells it from the others for as long as it is open. */
data class OpenTable(val id: String, val sign: Sign)

/**
 * How devices near each other open tables and find them: the port a way of reaching nearby devices implements. Local
 * Wi-Fi is the first, and one that needs no network at all can be another.
 */
interface Neighborhood {
    /**
     * Opens a table under [sign] for as long as [whileOpen] runs, handing [serve] a line to each device that reaches it.
     * Fails with an [java.io.IOException] if the table cannot be opened.
     */
    suspend fun <T> open(sign: Sign, serve: suspend (Connection) -> Unit, whileOpen: suspend () -> T): T

    /**
     * The tables open nearby, afresh each time one opens or closes, for as long as this is collected. Fails with an
     * [java.io.IOException] if looking cannot start.
     */
    val tables: Flow<List<OpenTable>>

    /**
     * Reaches [table] and runs [visit] with the line to it, which is closed when [visit] is done. Fails with an
     * [java.io.IOException] if the table cannot be reached.
     */
    suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T
}
