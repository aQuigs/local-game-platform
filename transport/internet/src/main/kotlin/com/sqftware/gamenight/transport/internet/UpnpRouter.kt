package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import com.sqftware.gamenight.platform.PublicAddress
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.withCharset
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URI
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val SEARCH_FOR = 3.seconds
private val ANSWERED_WITHIN = 5.seconds

// A router forgets a port it was asked to open once the lease is up, should the app die without closing it
private const val LEASE_SECONDS = 3600
private val RENEW_EVERY = 30.minutes

// Some routers open a port only until they are told otherwise
private const val NO_LEASE = 0

private const val OTHER_PORTS = 2

// The second is how a router of version 2 is found that does not also answer to version 1, as it should
private val KINDS = listOf("urn:schemas-upnp-org:device:InternetGatewayDevice:1", "urn:schemas-upnp-org:device:InternetGatewayDevice:2")
private val LOCATION = Regex("^location:\\s*(\\S+)", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
private val SERVICE = Regex("<service>.*?</service>", RegexOption.DOT_MATCHES_ALL)
private val CONNECTION = Regex("urn:schemas-upnp-org:service:WAN(IP|PPP)Connection:[0-9]+")

/**
 * A router that opens a port when a device at home asks, as UPnP has it. Routers are looked for by asking at [search]. One
 * seen at another address in the [mirror] is behind a router of its internet provider's, which lets nobody in.
 */
class UpnpRouter(private val mirror: Mirror, private val search: InetSocketAddress = InetSocketAddress("239.255.255.250", 1900)) : Router {
    override suspend fun <T> opening(port: Int, whileOpen: suspend (Door) -> T): T = HttpClient(CIO).use { client ->
        suspend fun shut(noAddress: Boolean) = NoWayInException(Invitation.RouterShut(port, addressTowards(search.hostString), noAddress))

        val connections = client.connections(locations()).map { it to it.address() }
        val public = connections.mapNotNull { (found, address) -> address?.let(PublicAddress::read)?.let { found to it } }
        val seen = if (public.isEmpty()) null else mirror.address()
        val (connection, address) = public.firstOrNull { (_, address) -> seen == null || address.text == seen }
            ?: throw shut(noAddress = connections.any { (_, address) -> address != null })
        // Not given up part way, when the router might have opened the port and not yet said so
        val opened = withContext(NonCancellable) { connection.open(port) } ?: throw shut(noAddress = false)

        coroutineScope {
            val renewing = launch {
                while (true) {
                    delay(RENEW_EVERY)
                    connection.ask(opened)
                }
            }

            try {
                whileOpen(Door(address.text, opened.outside))
            } finally {
                renewing.cancel()
                withContext(NonCancellable) { connection.close(opened) }
            }
        }
    }

    /** Where each router that answers says it is described. */
    private suspend fun locations(): Set<String> = withContext(Dispatchers.IO) {
        val found = linkedSetOf<String>()

        try {
            DatagramSocket().use { socket ->
                for (kind in KINDS) {
                    val question = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $kind\r\n\r\n".toByteArray()
                    socket.send(DatagramPacket(question, question.size, search))
                }

                val asked = TimeSource.Monotonic.markNow()
                val answer = DatagramPacket(ByteArray(2048), 2048)
                socket.soTimeout = 250

                while (isActive && asked.elapsedNow() < SEARCH_FOR) {
                    try {
                        socket.receive(answer)
                        LOCATION.find(String(answer.data, 0, answer.length))?.let { found += it.groupValues[1] }
                    } catch (nothingYet: SocketTimeoutException) {
                        continue
                    }
                }
            }
        } catch (noNetwork: IOException) {
            // Then no router answers either
        }

        found
    }
}

/** This device's own address on the way to [host]. Nothing is sent. */
private suspend fun addressTowards(host: String): String = withContext(Dispatchers.IO) {
    DatagramSocket().use {
        it.connect(InetSocketAddress(host, 1900))
        it.localAddress.hostAddress.orEmpty()
    }
}

private suspend fun HttpClient.connections(locations: Set<String>): List<RouterConnection> = locations.flatMap { location ->
    val description = text { get(location) }.orEmpty()

    SERVICE.findAll(description).map { it.value }.mapNotNull { service ->
        val kind = service.tag("serviceType")?.takeIf(CONNECTION::matches)
        val control = service.tag("controlURL")?.let { runCatching { URI(location).resolve(it) }.getOrNull() }

        if (kind == null || control?.host == null) null else RouterConnection(this, control, kind)
    }
}

private fun String.tag(name: String): String? = Regex("<$name(?:\\s[^>]*)?>([^<]*)</").find(this)?.groupValues?.get(1)?.trim()

/** What a router answers, or null if it does not. */
private suspend fun HttpClient.text(request: suspend HttpClient.() -> HttpResponse): String? = try {
    withTimeoutOrNull(ANSWERED_WITHIN) { request().bodyAsText() }
} catch (failure: Exception) {
    // The library fails in ways of its own at a device that answers wrongly
    currentCoroutineContext().ensureActive()
    null
}

/** The port [inside] on the device at [device], reached at the router's port [outside]. */
private class Opened(val outside: Int, val inside: Int, val device: String, val lease: Int)

/** A router's connection to the internet, of UPnP's [kind], which is asked things at [control]. */
private class RouterConnection(private val client: HttpClient, private val control: URI, private val kind: String) {
    private suspend fun ask(action: String, vararg arguments: Pair<String, Any>): String? {
        val said = arguments.joinToString("") { (name, value) -> "<$name>$value</$name>" }
        val envelope = """<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" """ +
            """s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$action xmlns:u="$kind">$said</u:$action></s:Body></s:Envelope>"""

        return client.text {
            post("$control") {
                header("SOAPAction", "\"$kind#$action\"")
                setBody(TextContent(envelope, ContentType.Text.Xml.withCharset(Charsets.UTF_8)))
            }
        }?.takeIf { "${action}Response" in it }
    }

    /** Its own address, as far as the router knows. */
    suspend fun address(): String? = ask("GetExternalIPAddress")?.tag("NewExternalIPAddress")

    /** Opens [port] at the router too, or another there if something else has it. */
    suspend fun open(port: Int): Opened? {
        val device = addressTowards(control.host)
        val ports = listOf(port) + List(OTHER_PORTS) { Random.nextInt(20_000, 30_000) }

        return ports.flatMap { outside -> listOf(LEASE_SECONDS, NO_LEASE).map { Opened(outside, port, device, it) } }.firstOrNull { ask(it) }
    }

    suspend fun ask(opened: Opened): Boolean = ask(
        "AddPortMapping",
        "NewRemoteHost" to "",
        "NewExternalPort" to opened.outside,
        "NewProtocol" to "TCP",
        "NewInternalPort" to opened.inside,
        "NewInternalClient" to opened.device,
        "NewEnabled" to 1,
        "NewPortMappingDescription" to "Game Night",
        "NewLeaseDuration" to opened.lease,
    ) != null

    suspend fun close(opened: Opened) {
        ask("DeletePortMapping", "NewRemoteHost" to "", "NewExternalPort" to opened.outside, "NewProtocol" to "TCP")
    }
}
