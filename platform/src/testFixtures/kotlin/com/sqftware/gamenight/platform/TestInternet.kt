package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.MutableStateFlow

private const val INVITE = "invite:"
private const val PASS = "&seat="

/** An internet with no network under it, as [TestNeighborhood] is a neighborhood. A table is at a new address each time it is opened. */
class TestInternet : Internet {
    private val tables = TestNeighborhood()

    /** While set, a router that its owner has not seen to lets nobody in. */
    @Volatile
    var shut: Invitation? = null

    override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (invite: String) -> T): T {
        shut?.takeIf { address == null }?.let { throw NoWayInException(it) }

        return tables.open(MutableStateFlow(Sign(host)), serve) { typed -> whileOpen(INVITE + typed.value.single()) }
    }

    override fun tableAt(typed: String): OpenTable? = if (INVITE in typed) tables.tableAt(typed.substringAfter(INVITE).substringBefore(PASS))?.copy(far = true, pass = typed.substringAfter(PASS, "").ifEmpty { null }) else null

    override fun inviteBack(invite: String, player: String, pass: String): String = invite + PASS + pass

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = tables.visit(table, visit)
}
