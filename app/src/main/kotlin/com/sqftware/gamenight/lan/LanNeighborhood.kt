package com.sqftware.gamenight.lan

import android.content.Context
import android.net.ConnectivityManager
import android.net.InetAddresses
import android.net.Network
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.transport.lan.LanAddress
import com.sqftware.gamenight.transport.lan.hostOverLan
import com.sqftware.gamenight.transport.lan.visitOverLan
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "LanNeighborhood"
private const val SERVICE_TYPE = "_gamenight._tcp"
private const val HOST = "host"
private const val GAME = "game"

// Android answers in a moment when it answers at all, which it never does for a table that closed while being asked after
private val ANSWER_WAIT = 5.seconds

// On a busy Wi-Fi the first answer about a table can be none, or come before its IPv4 address is known, where the next is good
private const val RESOLVE_ATTEMPTS = 3
private val RESOLVE_PAUSE = 500.milliseconds

/**
 * The devices on this one's local network: a shared Wi-Fi, or one phone's hotspot. A host announces its table to them
 * as a DNS-SD service, which Android looks after, and a guest reaches it over [visitOverLan]'s WebSocket. On a network
 * that carries no such announcements, a guest types the host's address on it instead.
 *
 * From Android 17 the player must first have allowed the app onto the local network. Until then [open] fails, [visit]
 * reaches nothing, and collecting [tables] has Android put its own chooser of devices over the app.
 */
class LanNeighborhood(context: Context) : Neighborhood {
    /** Where a table is reached, the sign it goes under, and at each visit the network to reach it over, where there is one to name. */
    private class Door(val sign: Sign, val address: String, val port: Int, val network: () -> Network?)

    /** A service Android has found, to be asked after for the [attempt]th time, or has [lost]. */
    private class Sighting(val service: NsdServiceInfo, val lost: Boolean = false, val attempt: Int = 1)

    // The application's, which outlives any screen
    private val nsd = context.applicationContext.getSystemService(NsdManager::class.java)
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    // Counts those holding it. Without it the Wi-Fi radio drops the packets tables are announced and asked after in
    // whenever the app is not in front.
    private val multicast = context.applicationContext.getSystemService(WifiManager::class.java)?.createMulticastLock(TAG)

    // Every table found and not known to have gone, whoever was looking. They stay once nobody is: by the time a guest
    // visits a table, its screen has stopped looking.
    private val doors = MutableStateFlow(emptyMap<String, Door>())

    // The tables the last visit could not reach. A host that went out of range never said goodbye, so Android goes on
    // finding its table: it is left off the list, and kept as a door for a guest whose line dropped to come back by.
    private val unreached = MutableStateFlow(emptySet<String>())

    // The resolver some devices still run refuses a second resolution while a first is running
    private val resolving = Mutex()

    // Holding the app to a network is one setting for the whole app, so one visit at a time has it: a visit letting go
    // while another still reaches would leave that one's socket to be made on whichever network Android prefers.
    private val holding = Mutex()

    override suspend fun <T> open(sign: Sign, serve: suspend (Connection) -> Unit, whileOpen: suspend (typed: List<String>) -> T): T {
        var opened = false

        try {
            return hearingMulticast {
                hostOverLan(serve.loggingFailure()) { port ->
                    nsd.announcing(service(sign, port)) {
                        val typed = localAddresses().map { LanAddress(it, port).typed }

                        // The port is what a guest driven from a computer is pointed at, through adb forward
                        Log.i(TAG, "A table is open on port $port, and reached by typing any of $typed")
                        opened = true

                        try {
                            whileOpen(typed)
                        } finally {
                            Log.i(TAG, "The table on port $port has closed")
                        }
                    }
                }
            }
        } catch (failure: Exception) {
            if (opened || failure is CancellationException) {
                throw failure
            }

            // Until the table is open, whatever fails is the table not opening, and Android has ways of its own to
            // say so: from Android 17 a SecurityException for an app its player has not allowed onto the local
            // network, and an IllegalArgumentException for a sign too long to announce.
            throw failure.asIOException("The table could not be opened")
        }
    }

    override val tables: Flow<List<OpenTable>> = callbackFlow {
        // What this look has found and not lost. A table found by an earlier look only is still reached, but not listed.
        val sighted = MutableStateFlow(emptySet<String>())
        val sightings = Channel<Sighting>(Channel.UNLIMITED)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(found: NsdServiceInfo) {
                // A device announced under an address is no table: picked from the list it would be reached at that
                // address, which is somebody else's, and not where it was found
                if (LanAddress.read(found.serviceName) == null) {
                    sightings.trySend(Sighting(found))
                }
            }

            override fun onServiceLost(lost: NsdServiceInfo) {
                sightings.trySend(Sighting(lost, lost = true))
            }

            override fun onStartDiscoveryFailed(type: String, error: Int) {
                close(IOException("Tables could not be looked for: NSD error $error"))
            }

            override fun onStopDiscoveryFailed(type: String, error: Int) = Unit

            override fun onDiscoveryStarted(type: String) = Unit

            override fun onDiscoveryStopped(type: String) = Unit
        }

        hearingMulticast {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)

            // One at a time and in the order Android told of them, so that a table lost is never one still being asked after
            launch {
                for (sighting in sightings) {
                    val id = sighting.service.serviceName

                    if (sighting.lost) {
                        sighted.update { it - id }
                        doors.update { it - id }
                    } else if (sighting.attempt == 1 || id in sighted.value) {
                        sighted.update { it + id }
                        val door = resolved(sighting.service)?.door()

                        if (door != null) {
                            doors.update { it + (id to door) }
                            unreached.update { it - id }
                        } else if (sighting.attempt < RESOLVE_ATTEMPTS) {
                            // Asked again later, with the tables found meanwhile not kept waiting for it
                            launch {
                                delay(RESOLVE_PAUSE)
                                sightings.send(Sighting(sighting.service, attempt = sighting.attempt + 1))
                            }
                        }
                    }
                }
            }

            launch {
                combine(doors, sighted, unreached) { known, seen, hidden ->
                    known.filterKeys { it in seen && it !in hidden }.map { (id, door) -> OpenTable(id, door.sign) }
                }.collect { send(it) }
            }

            awaitClose { unlessForgotten { nsd.stopServiceDiscovery(listener) } }
        }
    }.distinctUntilChanged().catch { failure ->
        // Looking cannot go on, whichever of Android's services refused and in whatever way of its own
        throw failure.asIOException("Tables could not be looked for")
    }

    override fun tableAt(typed: String): OpenTable? = LanAddress.read(typed)?.let { OpenTable(it.typed, Sign(it.typed, "")) }

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T {
        // Only a table that was typed goes by an address: no table found does
        val door = LanAddress.read(table.id)?.let { Door(table.sign, it.host, it.port) { wifiOn(it.host) } }
            ?: doors.value[table.id]
            ?: throw IOException("No table ${table.id} has been found")
        var reached = false

        fun letGo() {
            connectivity.bindProcessToNetwork(null)
            holding.unlock()
        }

        // Outside the try: a wait for it that is given up never ends with it taken
        holding.lock()

        try {
            val network = door.network()
            Log.i(TAG, "Visiting the table at ${door.address}:${door.port} over ${network ?: "whichever network Android prefers"}")

            // A Wi-Fi with no internet, as a hotspot or a router on its own has none, is not the network Android sends
            // by while the phone has mobile data. The WebSocket library offers no say over its socket, so the whole
            // app is held to the table's network while the socket is made. Not when there is none to name: a phone
            // that is the hotspot reaches its guests anyway.
            network?.let(connectivity::bindProcessToNetwork)

            return visitOverLan(door.address, door.port) { line ->
                reached = true
                unreached.update { it - table.id }
                // A socket keeps the network it was made on, and a visit can last for hours: the app is held no longer
                // than the making takes
                letGo()
                visit(line)
            }
        } catch (failure: Exception) {
            if (reached || failure is CancellationException) {
                throw failure
            }

            unreached.update { it + table.id }
            throw failure.asIOException("The table at ${door.address}:${door.port} could not be visited")
        } finally {
            if (!reached) {
                letGo()
            }
        }
    }

    private inline fun <T> hearingMulticast(block: () -> T): T {
        multicast?.acquire()

        try {
            return block()
        } finally {
            multicast?.release()
        }
    }

    /**
     * This device's addresses on the networks it shares with devices nearby, a Wi-Fi's first. They are read off its
     * interfaces, since Android names no network for a hotspot this phone runs, leaving out those of the networks it
     * does name that are no Wi-Fi: mobile data and a VPN have addresses that look as local, and no guest reaches this
     * device by them.
     */
    private fun localAddresses(): List<String> {
        val wifiByInterface = networks().associate { connectivity.getLinkProperties(it)?.interfaceName to isWifi(it) }

        return NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback && wifiByInterface[it.name] != false }
            .sortedByDescending { wifiByInterface[it.name] == true }
            .flatMap { it.inetAddresses.asSequence() }
            .filter { it is Inet4Address && it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
            .toList()
    }

    /**
     * The Wi-Fi that [address] is on, if this device is on it too: the network a table there is reached over. An address on no Wi-Fi of this device's is left to Android, which knows the way to the guests
     * of a hotspot this phone runs.
     */
    internal fun wifiOn(address: String): Network? {
        val there = InetAddresses.parseNumericAddress(address)

        return networks().firstOrNull { network ->
            isWifi(network) && connectivity.getLinkProperties(network)?.routes.orEmpty().any { !it.hasGateway() && it.matches(there) }
        }
    }

    // Asked for once, though Android calls that way out of date: its replacement watches networks come and go for as
    // long as it is left to, which one look has no use for
    @Suppress("DEPRECATION")
    private fun networks(): List<Network> = connectivity.allNetworks.toList()

    // A VPN counts as carried by the Wi-Fi under it too, and reaches no device nearby
    private fun isWifi(network: Network): Boolean = connectivity.getNetworkCapabilities(network)
        ?.let { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) } == true

    /** All that Android can learn of a service it [found], or null if it cannot, as when the service has just gone. */
    private suspend fun resolved(found: NsdServiceInfo): NsdServiceInfo? = resolving.withLock {
        withTimeoutOrNull(ANSWER_WAIT) {
            suspendCancellableCoroutine { waiting ->
                val listener = object : NsdManager.ResolveListener {
                    override fun onServiceResolved(resolved: NsdServiceInfo) = waiting.resume(resolved)

                    override fun onResolveFailed(unresolved: NsdServiceInfo, error: Int) = waiting.resume(null)
                }

                // Asked once, though Android calls that way out of date: its replacement follows a service for as long
                // as it is watched, which a table found and then visited has no use for.
                @Suppress("DEPRECATION")
                nsd.resolveService(found, listener)

                // One never answered would stay in the way of the next. Android 14 is the first that can stop one,
                // which is why the app asks for no less.
                waiting.invokeOnCancellation { unlessForgotten { nsd.stopServiceResolution(listener) } }
            }
        }
    }

    private fun NsdServiceInfo.door(): Door? {
        // Any device on the network can announce a table, under any sign it likes
        val sign = Sign(attributes[HOST]?.decodeToString()?.shown() ?: return null, attributes[GAME]?.decodeToString()?.shown() ?: return null)

        // IPv4 only: every home Wi-Fi and phone hotspot gives out such an address, and an IPv6 address on the local link
        // is of no use without naming the interface it is reached through.
        val address = hostAddresses.firstNotNullOfOrNull { it as? Inet4Address }?.hostAddress ?: return null
        val foundOn = network

        // A Wi-Fi this phone dropped off and came back to is another network to Android than the one the table was found on
        return Door(sign, address, port) { wifiOn(address) ?: foundOn }
    }
}

/** What announces a table under [sign] that devices reach on [port]. */
internal fun service(sign: Sign, port: Int) = NsdServiceInfo().apply {
    serviceType = SERVICE_TYPE
    // Never the host's name: a player types that, and two hosts may type the same
    serviceName = UUID.randomUUID().toString()
    this.port = port
    setAttribute(HOST, sign.host)
    setAttribute(GAME, sign.game)
}

/**
 * Announces [service] to the local network for as long as [whileAnnounced] runs. Fails, in whatever way Android does,
 * if it is not announced.
 */
internal suspend fun <T> NsdManager.announcing(service: NsdServiceInfo, whileAnnounced: suspend () -> T): T {
    val announced = CompletableDeferred<Unit>()
    val listener = object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(registered: NsdServiceInfo) {
            announced.complete(Unit)
        }

        override fun onRegistrationFailed(refused: NsdServiceInfo, error: Int) {
            announced.completeExceptionally(IOException("The table could not be announced: NSD error $error"))
        }

        override fun onServiceUnregistered(unregistered: NsdServiceInfo) = Unit

        override fun onUnregistrationFailed(registered: NsdServiceInfo, error: Int) = Unit
    }

    registerService(service, NsdManager.PROTOCOL_DNS_SD, listener)

    try {
        withTimeoutOrNull(ANSWER_WAIT) { announced.await() } ?: throw IOException("Android never said whether the table was announced")

        return whileAnnounced()
    } finally {
        unlessForgotten { unregisterService(listener) }
    }
}

/**
 * This failure as the one kind a [Neighborhood] fails with, saying [what] did not work: Android's services have kinds
 * of their own.
 */
private fun Throwable.asIOException(what: String): IOException = this as? IOException ?: IOException(what, this)

/**
 * Serving a line as this does, and saying so when that fails: the WebSocket library hands a failure to a logger that
 * goes nowhere on Android, and it would otherwise never be seen.
 */
private fun (suspend (Connection) -> Unit).loggingFailure(): suspend (Connection) -> Unit = { line ->
    try {
        this(line)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Throwable) {
        Log.e(TAG, "Serving a line failed", failure)
        throw failure
    }
}

/**
 * Android forgets a listener the moment its work fails or is done, and throws when asked to stop one it has forgotten.
 * Whether it has is known only on its own thread, so stopping is tried and the refusal let go.
 */
private inline fun unlessForgotten(stop: () -> Unit) {
    try {
        stop()
    } catch (forgotten: IllegalArgumentException) {
        // Nothing left to stop
    }
}
