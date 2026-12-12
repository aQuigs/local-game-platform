package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.MutableStateFlow

private const val INVITE = "invite:"

/** An internet with no network under it, as [TestNeighborhood] is a neighborhood. */
class TestInternet : Internet {
    private val tables = TestNeighborhood()

    /** While set, a router that its owner has not seen to lets nobody in. */
    @Volatile
    var shut: Invitation? = null

    override suspend fun <T> open(sign: Sign, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (invite: String) -> Unit, whileOpen: suspend (invite: String) -> T): T {
        shut?.takeIf { address == null }?.let { throw NoWayInException(it) }

        return tables.open(MutableStateFlow(sign), serve) { typed -> whileOpen(INVITE + typed.value.single()) }
    }

    override fun tableAt(typed: String): OpenTable? = if (INVITE in typed) tables.tableAt(typed.substringAfter(INVITE))?.copy(far = true) else null

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = tables.visit(table, visit)
}
