package com.sqftware.gamenight.device

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.transport.lan.Listing
import com.sqftware.gamenight.transport.lan.Sighting
import com.sqftware.gamenight.transport.lan.TableDirectory
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val SERVICE_TYPE = "_gamenight._tcp"
private const val HOST = "host"
private const val GAME = "game"

// Said where no game is picked yet: an older app lists no table without one, and Android may read an empty one as none
private const val NO_GAME = " "

// Android answers in a moment when it answers at all, which it never does for a table that closed while being asked after
private val ANSWER_WAIT = 5.seconds

/**
 * Tables announced as DNS-SD services, which Android looks after. From Android 17 the player must first have allowed the
 * app onto the local network: until then announcing fails, and so does looking, for which Android would put its own chooser
 * of devices over the app.
 */
class NsdDirectory(context: Context) : TableDirectory {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val access = context.localNetworkAccess()

    // Counts those holding it. Without it the Wi-Fi radio drops the packets tables are announced and asked after in
    // whenever the app is not in front.
    private val multicast = context.getSystemService(WifiManager::class.java)?.createMulticastLock("NsdDirectory")

    // The resolver some devices still run refuses a second resolution while a first is running
    private val resolving = Mutex()

    override suspend fun announce(sign: Sign, port: Int): Nothing {
        val refusal = CompletableDeferred<Nothing>()
        val listener = object : NsdManager.RegistrationListener {
            // Not waited for: Android says so only once a network has it, which on mobile data alone is never
            override fun onServiceRegistered(registered: NsdServiceInfo) = Unit

            override fun onRegistrationFailed(refused: NsdServiceInfo, error: Int) {
                refusal.completeExceptionally(IOException("The table could not be announced: NSD error $error"))
            }

            override fun onServiceUnregistered(unregistered: NsdServiceInfo) = Unit

            override fun onUnregistrationFailed(registered: NsdServiceInfo, error: Int) = Unit
        }
        val service = NsdServiceInfo().apply {
            serviceType = SERVICE_TYPE
            // Never the host's name: a player types that, and two hosts may type the same
            serviceName = UUID.randomUUID().toString()
            this.port = port
            setAttribute(HOST, sign.host)
            setAttribute(GAME, sign.game ?: NO_GAME)
        }

        hearingMulticast {
            nsd.registerService(service, NsdManager.PROTOCOL_DNS_SD, listener)

            try {
                refusal.await()
            } finally {
                unlessForgotten { nsd.unregisterService(listener) }
            }
        }
    }

    override val sightings: Flow<Sighting> = callbackFlow {
        access.missing()?.let { throw IOException("Tables could not be looked for without $it") }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(found: NsdServiceInfo) {
                trySend(Sighting.Found(found.serviceName) { resolved(found)?.listing() })
            }

            override fun onServiceLost(lost: NsdServiceInfo) {
                trySend(Sighting.Lost(lost.serviceName))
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
            awaitClose { unlessForgotten { nsd.stopServiceDiscovery(listener) } }
        }
    }.buffer(Channel.UNLIMITED)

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

    private fun NsdServiceInfo.listing(): Listing? {
        val sign = Sign(attributes[HOST]?.decodeToString() ?: return null, attributes[GAME]?.decodeToString()?.ifBlank { null })

        return Listing(sign, hostAddresses, port)
    }

    private inline fun <T> hearingMulticast(block: () -> T): T {
        multicast?.acquire()

        try {
            return block()
        } finally {
            multicast?.release()
        }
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
