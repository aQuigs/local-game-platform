package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.CodeScanner
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Internet
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PublicAddress
import kotlinx.io.IOException

// What the app has no iPhone's version of yet, each of which is to come in a change of its own

internal object NoScanner : CodeScanner {
    override suspend fun scan(): String? = null
}

internal object NoInternet : Internet {
    override fun tableAt(typed: String): OpenTable? = null

    override fun inviteBack(invite: String, player: String, pass: String) = invite

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = throw IOException("Not on an iPhone yet")

    override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (invite: String) -> T): T =
        throw IOException("Not on an iPhone yet")
}
