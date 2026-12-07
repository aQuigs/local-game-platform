package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlinx.coroutines.flow.StateFlow

/** A visit to a table hosted on another device: [asked] for as it was then known, with the [held] key to a seat there if there was one. */
class VisitedTable<M, V> internal constructor(private val asked: OpenTable, wire: Wire<M, V>, private val held: String?) {
    private val guest = Guest(wire)

    val visit: StateFlow<Visit<M, V>> get() = guest.visit

    /** The table, under the sign its host has given it since. */
    val table: OpenTable get() = asked.copy(sign = visit.value.sign ?: asked.sign)

    internal val key: String? get() = visit.value.key ?: held

    /** Sits at the table as [name] until parted from it, asking for a seat whose line drops for as long as [patience]. */
    suspend fun stay(name: String, patience: Duration, neighborhood: Neighborhood, presence: Presence) =
        presence.during(Stay.Visiting(asked)) { guest.stay(name, held, patience) { neighborhood.visit(asked, it) } }
}

/** This device's visits for as long as the app runs, so that however it comes back to a table it asks for the seat it had there. */
class Visits<M, V>(private val wire: Wire<M, V>) {
    // A key that no longer opens a seat is harmless: a host seats its bearer as a newcomer
    private val last = mutableMapOf<String, VisitedTable<M, V>>()

    fun to(table: OpenTable): VisitedTable<M, V> = VisitedTable(table, wire, last[table.id]?.key).also { last[table.id] = it }
}
