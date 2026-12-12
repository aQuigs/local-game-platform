package com.sqftware.gamenight.platform

import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val SEAT = "seat"

/** A seat this device had, when last heard of at [heardAt] in milliseconds: the [key] to it, where its [table] then was, and the [ids] that have led there. */
@Serializable
private data class LastSeat(val ids: Set<String>, val table: OpenTable, val key: String, val heardAt: Long) {
    fun isAt(other: OpenTable) = table.at == other.at || other.id in ids
}

/**
 * This device's visits, so that however it comes back to a table it asks for the seat it had there. The last seat it had in a
 * game is kept in [store], for when the app is closed meanwhile.
 */
class Visits(private val store: KeyValueStore, private val now: () -> Instant = Instant::now) {
    private val inGame = MutableStateFlow(store[SEAT]?.let { runCatching { Json.decodeFromString<LastSeat>(it) }.getOrNull() })

    // One at each table. A key that no longer opens a seat is harmless: a host seats its bearer as a newcomer
    private var seats = listOfNotNull(inGame.value)

    /** The table where a game may be holding a seat for this device's player, until the night is over. */
    val rejoinable: Flow<OpenTable?> = inGame.map { seat -> seat?.takeUnless { Instant.ofEpochMilli(it.heardAt).isAnotherNight(now()) }?.table }

    fun to(table: OpenTable): VisitedTable {
        val last = seats.find { it.isAt(table) }
        // An invite used before leads to wherever it has moved since. A table found again may have moved, as when its host changes networks
        val latest = last?.table?.takeIf { it.far && table.id in last.ids } ?: table

        return VisitedTable(latest, last?.key) { follow(it, table.id) }
    }

    /** Remembers how [visited] stands at its table, which was asked for by [id]. */
    private fun follow(visited: VisitedTable, id: String) {
        val (place, key, parted) = visited.visit.value
        val table = visited.table
        val last = seats.find { it.isAt(table) }
        val mayReturn = parted == null || parted == Parting.LOST

        if (place != null && key != null) {
            val seat = LastSeat(last?.ids.orEmpty() + id + table.id, table, key, now().toEpochMilli())
            seats = seats.filter { it != last } + seat
            if (mayReturn && place.match != null) return keep(seat)
        }
        // One who could not reach the table may still have the seat
        if ((place != null || !mayReturn) && inGame.value?.isAt(table) == true) keep(null)
    }

    private fun keep(seat: LastSeat?) {
        store[SEAT] = seat?.let { Json.encodeToString(it) }
        inGame.value = seat
    }
}
