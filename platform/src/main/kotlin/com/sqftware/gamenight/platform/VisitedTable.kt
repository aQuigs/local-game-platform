package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlinx.coroutines.flow.StateFlow

/** A visit to a table hosted on another device: [asked] for as it was then known, with the [held] key to a seat there if there was one. */
class VisitedTable internal constructor(asked: OpenTable, private val held: String?) {
    @Volatile
    internal var asked = asked
        private set

    private val guest = Guest()

    val visit: StateFlow<Visit> get() = guest.visit

    val chat: Chat get() = guest.chat

    /** The table, under the sign its host has given it since. */
    val table: OpenTable get() = asked.copy(sign = visit.value.sign ?: asked.sign)

    internal val key: String? get() = visit.value.key ?: held

    fun vote(game: String, isFor: Boolean) = guest.vote(game, isFor)

    /** Sits at the table as [name] until parted from it, asking for a seat whose line drops for as long as [patience]. */
    suspend fun stay(name: String, patience: Duration, route: Route, presence: Presence) =
        presence.during(Stay.Visiting(asked)) {
            guest.stay(name, held, patience, follows = { invite -> goTo(route.tableAt(invite)) }) { route.visit(asked, it) }
        }

    /** Answers whether [table] is elsewhere. A host nearby has no business sending this device there. */
    private fun goTo(table: OpenTable?): Boolean {
        if (table == null || table.id == asked.id || !asked.far) return false

        asked = table
        return true
    }
}

/** This device's visits for as long as the app runs, so that however it comes back to a table it asks for the seat it had there. */
class Visits {
    // A key that no longer opens a seat is harmless: a host seats its bearer as a newcomer
    private val last = mutableMapOf<String, VisitedTable>()

    fun to(table: OpenTable): VisitedTable {
        // A table found again may have moved, as when its host changes networks
        val before = last.values.lastOrNull { it.asked.at == table.at || it.asked.id == table.id }
        // And an invite used before leads to wherever it has moved since
        val now = before?.asked?.takeIf { it.far && table.id in last } ?: table

        last -= table.id
        return VisitedTable(now, before?.key).also { last[table.id] = it }
    }
}
