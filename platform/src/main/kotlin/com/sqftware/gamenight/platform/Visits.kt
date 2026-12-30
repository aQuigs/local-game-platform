package com.sqftware.gamenight.platform

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val SEAT = "seat"

/**
 * A seat this device had, when last heard of at [heardAt] in milliseconds: the [key] to it, where its [table] then was, and the [ids]
 * that have led there. One whose host [closed] the table in the middle of a game is good again if that game goes on.
 */
@Serializable
private data class LastSeat(val ids: Set<String>, val table: OpenTable, val key: String, val heardAt: Long, val closed: Boolean = false) {
    fun isAt(other: OpenTable) = table.at == other.at || other.id in ids
}

/**
 * This device's visits, so that however it comes back to a table it asks for the seat it had there. The last seat it had in a
 * game is kept in [store], for when the app is closed meanwhile. At a table for a game that this app does not [have] there is nothing for it to show.
 */
class Visits(private val store: KeyValueStore, private val now: () -> Instant = Clock.System::now, private val have: (game: String, players: Int) -> Boolean = { _, _ -> true }) {
    private val inGame = MutableStateFlow(store[SEAT]?.let { runCatching { Json.decodeFromString<LastSeat>(it) }.getOrNull() })

    // One at each table. A key that no longer opens a seat is harmless: a host seats its bearer as a newcomer
    private var seats = listOfNotNull(inGame.value)

    /** The table where a game may be holding a seat for this device's player, until the night is over. */
    val rejoinable: Flow<OpenTable?> = inGame.map { seat -> seat?.takeIf { it.mayBeHeld }?.table }

    private val LastSeat.mayBeHeld get() = !closed && !Instant.fromEpochMilliseconds(heardAt).isAnotherNight(now())

    fun to(table: OpenTable): VisitedTable {
        val last = seats.find { it.isAt(table) }
        // An invite used before leads to wherever it has moved since. A table found again may have moved, as when its host changes networks
        val latest = last?.table?.takeIf { table.far && it.far && table.id in last.ids } ?: table

        // A guest who joins or leaves the Wi-Fi comes back another way, which looks like another table. One only typed may be any host's
        val host = (table.sign ?: last?.table?.sign)?.host
        val current = inGame.value?.takeIf { if (host == null) it.mayBeHeld else it.table.sign?.host == host }
        val key = listOfNotNull(current, last).maxByOrNull { it.heardAt }?.key

        return VisitedTable(latest.copy(pass = table.pass), key, have) { follow(it, table.id) }
    }

    /** Remembers how [visited] stands at its table, which was asked for by [id]. */
    private fun follow(visited: VisitedTable, id: String) {
        val (place, key, parted) = visited.visit.value
        val table = visited.table
        val (before, others) = seats.partition { it.isAt(table) || it.key == key }
        val mayReturn = parted == null || parted == Parting.LOST

        if (place != null && key != null) {
            val seat = LastSeat(before.flatMapTo(mutableSetOf(id, table.id)) { it.ids }, table, key, now().toEpochMilliseconds(), closed = parted == Parting.ENDED)
            seats = others + seat
            if ((mayReturn || seat.closed) && place.match != null) return keep(seat)
        }
        // One who could not reach the table may still have the seat
        if ((place != null || !mayReturn) && inGame.value in before) keep(null)
    }

    private fun keep(seat: LastSeat?) {
        store[SEAT] = seat?.let { Json.encodeToString(it) }
        inGame.value = seat
    }
}
