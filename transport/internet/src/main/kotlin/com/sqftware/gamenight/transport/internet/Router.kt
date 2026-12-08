package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.PublicAddress

/** What stands between this device and the internet. */
interface Router {
    /**
     * Lets devices anywhere reach this one's [port] for as long as [whileOpen] runs, which is told where they find it. Fails
     * with a [com.sqftware.gamenight.platform.NoWayInException] if they cannot be let in.
     */
    suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T
}

/** A router whose owner has it send the port on, and says its [address]. */
internal class OpenedByHand(private val address: PublicAddress) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = whileOpen(Door(address.text, port))
}
