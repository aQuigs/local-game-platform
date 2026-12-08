package com.sqftware.gamenight.platform

/** An internet with no network under it, as [TestNeighborhood] is a neighborhood. */
class TestInternet : Internet {
    private val tables = TestNeighborhood()

    /** While set, a router that its owner has not seen to lets nobody in. */
    @Volatile
    var shut: Invitation? = null

    override suspend fun <T> open(sign: Sign, address: PublicAddress?, serve: suspend (Connection) -> Unit, whileOpen: suspend (invite: String) -> T): T {
        shut?.takeIf { address == null }?.let { throw NoWayInException(it) }

        return tables.open(sign, serve) { typed -> whileOpen(typed.single()) }
    }

    override fun tableAt(typed: String): OpenTable? = tables.tableAt(typed)?.copy(far = true)

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = tables.visit(table, visit)
}
