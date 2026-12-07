package com.sqftware.gamenight.transport.lan

/** This device's place on its local networks. */
interface LocalNetwork {
    /** The network interfaces that are up now. Fails with a [java.net.SocketException] when one goes as it is read. */
    fun links(): List<Link>

    /** Runs [connect] so that the sockets it makes go over the network [address] is on. */
    suspend fun reaching(address: String, connect: suspend () -> Unit)
}
