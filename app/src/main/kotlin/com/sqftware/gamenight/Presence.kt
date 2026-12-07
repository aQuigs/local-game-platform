package com.sqftware.gamenight

import com.sqftware.gamenight.platform.OpenTable

/**
 * What keeps this phone at a table: hosting a game there, or sitting at one hosted elsewhere, as it
 * was known when it was asked for a seat.
 */
sealed interface Stay {
    data class Hosting(val game: String) : Stay

    data class Visiting(val table: OpenTable) : Stay
}

/**
 * Keeping the app at its table while it is out of sight. Left to itself, a device stops an app once other apps are in
 * front of it, within half a minute on Android 17, which drops every line a table has: a host who answers a text would
 * send everyone home, and a guest who does would lose its seat.
 */
interface Presence {
    /**
     * Keeps the app at its table for as long as [atTheTable] runs, however that ends. [stay] is what the device tells
     * its user the app is still doing.
     */
    suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T
}
