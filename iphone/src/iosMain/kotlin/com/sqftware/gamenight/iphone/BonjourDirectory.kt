package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.transport.lan.Listing
import com.sqftware.gamenight.transport.lan.SERVICE_TYPE
import com.sqftware.gamenight.transport.lan.Sighting
import com.sqftware.gamenight.transport.lan.TableDirectory
import com.sqftware.gamenight.transport.lan.announced
import com.sqftware.gamenight.transport.lan.signIn
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.alloc
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.refTo
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import platform.darwin.DNSServiceBrowse
import platform.darwin.DNSServiceErrorType
import platform.darwin.DNSServiceGetAddrInfo
import platform.darwin.DNSServiceRefDeallocate
import platform.darwin.DNSServiceRefVar
import platform.darwin.DNSServiceRegister
import platform.darwin.DNSServiceResolve
import platform.darwin.DNSServiceSetDispatchQueue
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create
import platform.darwin.kDNSServiceErr_NoError
import platform.darwin.kDNSServiceFlagsAdd
import platform.darwin.kDNSServiceProtocol_IPv4

private val ANSWER_WAIT = 5.seconds

/**
 * Tables announced as DNS-SD services, which iOS calls Bonjour and looks after, alike to those of Android. The player is
 * asked once whether the app may find devices on their network, and without that both announcing and looking fail.
 */
@OptIn(ExperimentalForeignApi::class)
class BonjourDirectory : TableDirectory {
    override suspend fun announce(sign: Sign, port: Int): Nothing {
        val words = sign.announced().map { (key, value) -> "$key=$value".encodeToByteArray() }.fold(byteArrayOf()) { all, word -> all + word.size.toByte() + word }

        answers<Unit> { service, asked ->
            // Never the host's name: a player types that, and two hosts may type the same
            DNSServiceRegister(service, 0u, 0u, Uuid.random().toString(), SERVICE_TYPE, null, null, port.toUShort().swapped, words.size.toUShort(), words.refTo(0), staticCFunction { _, _, error, _, _, _, asked -> asked.hears(error) {} }, asked)
        }.collect()

        throw IOException("The table is no longer announced")
    }

    override val sightings: Flow<Sighting> = flow {
        // A table is found on each network that it is on, and has gone once it is on none
        val networks = mutableMapOf<String, Set<UInt>>()

        browsed().collect { seen ->
            val on = networks[seen.name].orEmpty()
            networks[seen.name] = if (seen.isThere) on + seen.network else on - seen.network

            if (seen.isThere) emit(Sighting.Found(seen.name) { lookUp(seen) }) else if (networks.getValue(seen.name).isEmpty()) emit(Sighting.Lost(seen.name))
        }
    }

    private fun browsed() = answers<Seen> { service, asked ->
        DNSServiceBrowse(service, 0u, 0u, SERVICE_TYPE, null, staticCFunction { _, flags, network, error, name, _, domain, asked ->
            asked.hears(error) { Seen(checkNotNull(name).toKString(), checkNotNull(domain).toKString(), network, isThere = flags and kDNSServiceFlagsAdd != 0u) }
        }, asked)
    }

    private suspend fun lookUp(seen: Seen): Listing? = withTimeoutOrNull(ANSWER_WAIT) {
        try {
            val found = answers<Resolved> { service, asked ->
                DNSServiceResolve(service, 0u, seen.network, seen.name, SERVICE_TYPE, seen.domain, staticCFunction { _, _, _, error, _, host, port, length, words, asked ->
                    asked.hears(error) { Resolved(checkNotNull(host).toKString(), port.swapped.toInt(), words?.readBytes(length.toInt()) ?: byteArrayOf()) }
                }, asked)
            }.first()
            val address = answers<String> { service, asked ->
                DNSServiceGetAddrInfo(service, 0u, seen.network, kDNSServiceProtocol_IPv4, found.host, staticCFunction { _, _, _, error, _, address, _, asked ->
                    asked.hears(error) { address?.pointed?.ipv4() }
                }, asked)
            }.first()

            signIn(found.words())?.let { Listing(it, listOf(address), found.port) }
        } catch (gone: IOException) {
            null
        }
    }
}

private class Seen(val name: String, val domain: String, val network: UInt, val isThere: Boolean)

/** A table's [host] as the network knows it, and what it is announced with, each word after a byte that says how long it is. */
private class Resolved(val host: String, val port: Int, private val text: ByteArray) {
    fun words(): Map<String, String> = buildMap {
        var at = 0

        while (at < text.size) {
            val from = at + 1
            at = minOf(from + text[at].toUByte().toInt(), text.size)
            val word = text.decodeToString(from, at)
            put(word.substringBefore('='), word.substringAfter('=', ""))
        }
    }
}

/** Whoever asked iOS something, which answers on a thread of its own. */
private class Asked<A : Any>(val hear: (A) -> Unit, val fail: (IOException) -> Unit)

// What is asked and answered in turn, so that nobody is answered who no longer listens
@OptIn(ExperimentalForeignApi::class)
private val queue = dispatch_queue_create("BonjourDirectory", null)

/** What iOS answers to what is [ask]ed, until nobody listens. */
@OptIn(ExperimentalForeignApi::class)
private fun <A : Any> answers(ask: (service: CPointer<DNSServiceRefVar>, asked: COpaquePointer) -> DNSServiceErrorType): Flow<A> = callbackFlow {
    val asked = StableRef.create(Asked<A>({ trySend(it) }, { close(it) }))
    val service = memScoped {
        val service = alloc<DNSServiceRefVar>()
        val error = ask(service.ptr, asked.asCPointer())

        if (error == kDNSServiceErr_NoError) service.value else null.also {
            asked.dispose()
            close(IOException("DNS-SD error $error"))
        }
    }
    DNSServiceSetDispatchQueue(service, queue)

    awaitClose {
        if (service != null) dispatch_async(queue) {
            DNSServiceRefDeallocate(service)
            asked.dispose()
        }
    }
}.buffer(Channel.UNLIMITED)

/** Hands on an [answer], if there is one, or its [error]. */
@OptIn(ExperimentalForeignApi::class)
private inline fun COpaquePointer?.hears(error: DNSServiceErrorType, answer: () -> Any?) {
    val asked = checkNotNull(this).asStableRef<Asked<Any>>().get()

    if (error == kDNSServiceErr_NoError) answer()?.let(asked.hear) else asked.fail(IOException("DNS-SD error $error"))
}

// A port is sent with its higher byte first
private val UShort.swapped: UShort get() = (toInt() shl 8 or (toInt() shr 8)).toUShort()
