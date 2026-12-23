package com.sqftware.gamenight.platform

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow

private const val INVITE = "invite:"
private const val PASS = "&seat="

/** An internet with no network under it, as [TestNeighborhood] is a neighborhood. A table is at a new address each time it is opened. */
class TestInternet : Internet {
    private val tables = TestNeighborhood()
    private val hosts = ConcurrentHashMap<String, String>()

    /** While set, a router that its owner has not seen to lets nobody in. */
    @Volatile
    var shut: Invitation? = null

    override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (invite: String) -> T): T {
        shut?.takeIf { address == null }?.let { throw NoWayInException(it) }

        return tables.open(MutableStateFlow(Sign(host)), serve) { typed ->
            val invite = INVITE + typed.value.single()
            hosts[invite] = host
            whileOpen(invite)
        }
    }

    // Nothing but its host's name says that it is a table found nearby too
    override fun tableAt(typed: String): OpenTable? {
        val invite = typed.takeIf { INVITE in it }?.substringAfter(INVITE)?.substringBefore(PASS)?.takeIf { tables.tableAt(it) != null }?.let { INVITE + it } ?: return null

        return OpenTable(invite, hosts[invite]?.let(::Sign), far = true, pass = typed.substringAfter(PASS, "").ifEmpty { null })
    }

    override fun inviteBack(invite: String, player: String, pass: String): String = invite + PASS + pass

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = tables.visit(table.copy(id = table.id.removePrefix(INVITE)), visit)

    /** As [TestNeighborhood.goOutOfRange]. */
    suspend fun goOutOfRange() = tables.goOutOfRange()
}
