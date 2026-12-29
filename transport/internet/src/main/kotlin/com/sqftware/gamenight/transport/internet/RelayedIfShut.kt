package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import com.sqftware.gamenight.platform.invitation
import kotlinx.io.IOException

/** A [router], or where it lets nobody in, the [relay]. */
class RelayedIfShut(private val router: Router, private val relay: Router) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T {
        var isOpen = false
        val whileEitherOpen: suspend (Door) -> T = { door ->
            isOpen = true
            whileOpen(door)
        }

        return try {
            router.opening(port, whileEitherOpen)
        } catch (shut: IOException) {
            if (isOpen) throw shut

            try {
                relay.opening(port, whileEitherOpen)
            } catch (down: IOException) {
                val why = shut.invitation as? Invitation.RouterShut

                throw if (isOpen || why == null) down else NoWayInException(why.copy(relayDown = down.message))
            }
        }
    }
}
