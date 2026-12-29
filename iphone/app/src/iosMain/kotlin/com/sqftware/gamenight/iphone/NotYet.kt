package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Internet
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PublicAddress
import kotlinx.io.IOException

/** Friends elsewhere are to come in a change of their own. */
internal object NoInternet : Internet {
    override fun tableAt(typed: String): OpenTable? = null

    override fun inviteBack(invite: String, player: String, pass: String) = invite

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = throw IOException("Not on an iPhone yet")

    override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (invite: String) -> T): T =
        throw IOException("Not on an iPhone yet")
}
