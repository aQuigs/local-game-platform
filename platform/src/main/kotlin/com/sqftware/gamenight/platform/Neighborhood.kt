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
     * [whileOpen] is told what a guest can type to reach the table when it is not among those found: each of [typed] on
     * its own is enough, the best first, and there are none where a table is reached only by being found. Fails with an
     * [java.io.IOException] if the table cannot be opened.
     */
    suspend fun <T> open(sign: Sign, serve: suspend (Connection) -> Unit, whileOpen: suspend (typed: List<String>) -> T): T

    /**
     * Whether this device can reach devices nearby at all right now, afresh each time that changes, for as long as this
     * is collected. Over local Wi-Fi, that is being on a network other devices can share: a Wi-Fi, or its own hotspot.
     */
    val reachable: Flow<Boolean>

    /**
     * The tables open nearby, afresh each time one opens or closes, for as long as this is collected. Fails with an
     * [java.io.IOException] if looking cannot start.
     */
    val tables: Flow<List<OpenTable>>

    /**
     * The table a guest reaches by typing [typed], as its host's screen shows it, or null when that could not name one.
     * Nothing is asked of anyone: whether a table is open there is learned by a [visit], which reaches it as it does a
     * table found. Nor is its sign known before its host answers, so it holds what was typed for the host, and no game.
     */
    fun tableAt(typed: String): OpenTable?

    /**
     * Reaches [table] and runs [visit] with the line to it, which is closed when [visit] is done. Fails with an
     * [java.io.IOException] if the table cannot be reached.
     */
    suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T
}
