package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Sign
import java.net.InetAddress
import kotlinx.coroutines.flow.Flow

/** What a table is announced with: its sign, and where on the network it is reached. */
class Listing(val sign: Sign, val addresses: List<InetAddress>, val port: Int)

/** A table that came or went, by the [name] it is announced under. */
sealed interface Sighting {
    val name: String

    /** [lookUp] asks for the table's listing, and answers null if it cannot be had. */
    class Found(override val name: String, val lookUp: suspend () -> Listing?) : Sighting

    class Lost(override val name: String) : Sighting
}

/** Where the devices on a network announce their tables. */
interface TableDirectory {
    /** Announces a table, open on [port], until it is cancelled, on whatever networks there are or come to be. Fails if it cannot. */
    suspend fun announce(sign: Sign, port: Int): Nothing

    /** Each table on the network as it comes and goes, looked for only while this is collected. */
    val sightings: Flow<Sighting>
}
