package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Sign
import java.net.InetAddress
import java.net.ServerSocket
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/**
 * A port nothing has on this machine's own address. Binding to any other address does not tell: a Mac lets a table have a
 * port that another program listens on at this one alone, and that program gets the calls.
 */
fun freePort(): Int = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }

/** A neighborhood of this machine alone: real sockets, and a directory that only it can see. */
fun thisMachine(directory: TableDirectory = TestDirectory(), network: LocalNetwork = TestNetwork()) = LanNeighborhood(directory, network, freePort())

/** What this machine has, reached over whichever network it likes. */
open class TestNetwork : LocalNetwork {
    override fun links() = linksUp(over = emptyMap())

    override suspend fun reaching(address: String, connect: suspend () -> Unit) = connect()
}

/** Whatever shares one of these sees the tables announced in it, at this machine's own address. */
class TestDirectory : TableDirectory {
    private val announced = MutableStateFlow(emptyMap<String, Listing>())

    override suspend fun <T> announcing(sign: Sign, port: Int, whileAnnounced: suspend () -> T): T {
        val name = UUID.randomUUID().toString()
        announced.update { it + (name to Listing(sign, listOf(InetAddress.getLoopbackAddress()), port)) }

        try {
            return whileAnnounced()
        } finally {
            announced.update { it - name }
        }
    }

    override val sightings: Flow<Sighting> = flow {
        var seen = emptySet<String>()

        announced.collect { now ->
            (seen - now.keys).forEach { emit(Sighting.Lost(it)) }
            (now.keys - seen).forEach { name -> emit(Sighting.Found(name) { now[name] }) }
            seen = now.keys
        }
    }
}
