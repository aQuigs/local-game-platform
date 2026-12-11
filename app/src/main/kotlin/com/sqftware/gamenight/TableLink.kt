package com.sqftware.gamenight

import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.cutToShow

/** What a link that opens the app starts with, as the manifest has it too. */
const val LINK_SCHEME = "gamenight"

/**
 * What a player sets out to do who opens [link]: what a guest types or pastes, after "gamenight://" where it is an address.
 * Any website can make one, so by itself it leads only to a table nearby, and the player is asked about any other.
 */
fun errandOf(link: String, tableAt: (String) -> OpenTable?): Errand {
    val typed = link.removePrefix("$LINK_SCHEME://")
    val table = tableAt(typed)

    return when {
        // A link can be of any length, and the device keeps what is filled in while the app is out of sight: too much crashes the app
        table == null -> Errand.Join(typed.cutToShow())
        table.far -> Errand.Consider(table)
        else -> Errand.Accept(table)
    }
}
