package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.transport.socket.UnreachableException
import com.sqftware.gamenight.transport.socket.visitOverSocket
import java.io.IOException
import java.net.Inet4Address
import java.util.logging.Logger
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// On a busy Wi-Fi the first answer about a table can be none, or come before its IPv4 address is known, where the next is good
private const val LOOKUPS = 3
private val LOOKUP_PAUSE = 500.milliseconds

// Android puts what is logged this way in its own log, where scripts/hosted-night.sh looks for the port
private val log = Logger.getLogger("LanNeighborhood")

/**
 * The devices on this one's local network: a shared Wi-Fi, or one phone's hotspot. Tables are announced and found in
 * [directory], and on a network that carries no such announcements, a guest types the host's address instead. A table
 * opened here takes [browsers] too, as [hostOverLan] says.
 */
class LanNeighborhood(
    private val directory: TableDirectory,
    private val network: LocalNetwork,
    private val port: Int = DEFAULT_PORT,
    private val browsers: Browsers? = null,
) : Neighborhood {
    private class Door(val sign: Sign, val address: LanAddress)

    // Every table found and not known to have gone. They stay once nobody is looking: by the time a guest visits a table,
    // its screen has stopped.
    private val doors = MutableStateFlow(emptyMap<String, Door>())

    // The tables the last visit could not reach. A host that went out of range never said goodbye, so its table goes on
    // being found: it is left off the list, and kept as a door for a guest whose line dropped to come back by.
    private val unreached = MutableStateFlow(emptySet<String>())

    override val reachable: Flow<Boolean> = reachable(links = network::links)

    override suspend fun <T> open(sign: StateFlow<Sign>, serve: suspend (Connection) -> Unit, whileOpen: suspend (typed: List<String>) -> T): T {
        var opened = false

        try {
            return hostOverLan(serve, port, browsers) { port ->
                announcing(sign, port) {
                    val typed = network.links().localAddresses().map { LanAddress(it, port).typed }

                    log.info("A table is open on port $port, and reached by typing any of $typed")
                    opened = true
                    whileOpen(typed)
                }
            }
        } catch (failure: Exception) {
            throw if (opened || failure is CancellationException) failure else failure.asIOException("The table could not be opened")
        }
    }

    /** Fails if the table cannot be announced at first. One that cannot be announced under a later sign is only not found. */
    private suspend fun <T> announcing(sign: StateFlow<Sign>, port: Int, whileAnnounced: suspend () -> T): T = coroutineScope {
        val announced = CompletableDeferred<Unit>()
        val announcing = launch {
            sign.collectLatest { latest ->
                try {
                    directory.announcing(latest, port) {
                        announced.complete(Unit)
                        awaitCancellation()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    if (!announced.completeExceptionally(failure)) log.warning("The table is no longer announced: $failure")
                }
            }
        }

        announced.await()
        whileAnnounced().also { announcing.cancel() }
    }

    override val tables: Flow<List<OpenTable>> = channelFlow {
        // What this look has found and not lost: a table found only by an earlier one is still reached, but not listed
        val sighted = MutableStateFlow(emptySet<String>())
        // A table sighted again, as on a second network, is looked up again without giving up the lookup under way
        val lookups = mutableMapOf<String, List<Job>>()

        launch {
            combine(doors, sighted, unreached) { doors, sighted, unreached ->
                doors.filterKeys { it in sighted - unreached }.map { (id, door) -> OpenTable(id, door.sign, at = door.address.typed) }
            }.collect(::send)
        }

        directory.sightings.collect { sighting ->
            // Never an address, which is what a table that was typed goes by
            val id = "found:${sighting.name}"

            when (sighting) {
                is Sighting.Found -> {
                    sighted.update { it + id }
                    lookups[id] = lookups[id].orEmpty().filter { it.isActive } + launch {
                        sighting.door()?.let { door ->
                            doors.update { it + (id to door) }
                            unreached.update { it - id }
                        }
                    }
                }

                is Sighting.Lost -> {
                    lookups.remove(id)?.forEach { it.cancelAndJoin() }
                    sighted.update { it - id }
                    doors.update { it - id }
                }
            }
        }
    }.distinctUntilChanged().catch { throw it.asIOException("Tables could not be looked for") }

    private suspend fun Sighting.Found.door(): Door? {
        repeat(LOOKUPS - 1) {
            lookUp()?.door()?.let { return it }
            delay(LOOKUP_PAUSE)
        }

        return lookUp()?.door()
    }

    // IPv4 only: every home Wi-Fi and phone hotspot gives out such an address, and an IPv6 address on the local link is of
    // no use without naming the interface it is reached through. Any device can announce a table, under any sign it likes.
    private fun Listing.door(): Door? = addresses.firstNotNullOfOrNull { (it as? Inet4Address)?.hostAddress }
        ?.let { Door(Sign(sign.host.shown(), sign.game.shown()), LanAddress(it, port)) }

    override fun tableAt(typed: String): OpenTable? = LanAddress.read(typed)?.let { OpenTable(it.typed, sign = null) }

    override fun pageAt(typed: String): String? = browsers?.let { LanAddress.read(typed)?.page }

    override fun codeAt(typed: String): String? = browsers?.let { LanAddress.read(typed)?.code }

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T {
        // A table found before the app was last closed is no longer among the doors
        val at = LanAddress.read(table.id) ?: doors.value[table.id]?.address ?: LanAddress.read(table.at) ?: throw IOException("No table ${table.id} has been found")

        try {
            return visitOverSocket(at.host, at.port, connecting = { network.reaching(at.host, it) }) { line ->
                unreached.update { it - table.id }
                visit(line)
            }
        } catch (unreachable: UnreachableException) {
            unreached.update { it + table.id }
            throw unreachable
        }
    }
}

private fun Throwable.asIOException(what: String): IOException = this as? IOException ?: IOException(what, this)
