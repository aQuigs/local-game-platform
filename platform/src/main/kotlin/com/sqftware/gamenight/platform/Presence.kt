package com.sqftware.gamenight.platform

/** What keeps this device at a table: hosting a game, or sitting at a table hosted elsewhere. */
sealed interface Stay {
    data class Hosting(val game: String) : Stay

    data class Visiting(val table: OpenTable) : Stay
}

/** Keeps the app at its table while it is out of sight, where a device would stop it and so drop every line it has. */
interface Presence {
    /** Keeps the app running for as long as [atTheTable] does. [stay] is what the device tells its user it is still doing. */
    suspend fun <T> during(stay: Stay, atTheTable: suspend () -> T): T
}
