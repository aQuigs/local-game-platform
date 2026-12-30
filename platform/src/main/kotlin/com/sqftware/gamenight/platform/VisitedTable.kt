package com.sqftware.gamenight.platform

import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * A visit to a table hosted on another device: [asked] for as it was then known, with the [held] key to a seat there if there
 * was one. It is left once its game is none that this app does [have]. [onChange] is told whenever how it stands there has changed, or where the table is.
 */
class VisitedTable internal constructor(asked: OpenTable, private val held: String?, have: (game: String, players: Int) -> Boolean, private val onChange: (VisitedTable) -> Unit) {
    @Volatile
    private var asked = asked

    private val guest = Guest(pass = asked.pass, have = have)

    val visit: StateFlow<Visit> get() = guest.visit

    val chat: Chat get() = guest.chat

    /** The table, under the sign its host has given it since. */
    val table: OpenTable get() = asked.copy(sign = visit.value.sign ?: asked.sign)

    fun vote(game: String, isFor: Boolean) = guest.vote(game, isFor)

    fun pick(game: String, pick: Pick) = guest.pick(game, pick)

    /** As [Guest.example]. */
    suspend fun example(): Example? = guest.example()

    /**
     * Sits at the table as [name] until parted from it, asking for a seat whose line drops for as long as [patience]. One elsewhere
     * is reached over the [internet], and its seat got back in the [neighborhood] too, as this device may since have joined its host's network.
     */
    suspend fun stay(name: String, patience: Duration, internet: Route, neighborhood: Neighborhood, presence: Presence) =
        presence.during(Stay.Visiting(asked)) {
            coroutineScope {
                launch { visit.collect { onChange(this@VisitedTable) } }
                val route = if (asked.far) internet else neighborhood
                val anywhere = Anywhere(::table, internet, neighborhood, scope = this)

                try {
                    guest.stay(name, held, patience, follows = { invite -> goTo(route.tableAt(invite)) }) {
                        // One with no seat to get back could be led to another host of that name
                        val isComingBack = visit.value.run { if (place == null) held != null else returning }

                        if (asked.far && isComingBack) anywhere.visit(it) else route.visit(asked, it)
                    }
                } finally {
                    coroutineContext.cancelChildren()
                    onChange(this@VisitedTable)
                }
            }
        }

    /** Answers whether [table] is elsewhere. A host nearby has no business sending this device there. */
    private fun goTo(table: OpenTable?): Boolean {
        if (table == null || table.id == asked.id || !asked.far) return false

        asked = table
        onChange(this)
        return true
    }
}
