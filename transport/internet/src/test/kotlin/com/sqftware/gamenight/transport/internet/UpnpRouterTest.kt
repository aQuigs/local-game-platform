package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.NoWayInException
import com.sqftware.gamenight.platform.hardDeadline
import com.sun.net.httpserver.HttpServer
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketException
import kotlin.concurrent.thread
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

private const val SERVICE = "urn:schemas-upnp-org:service:WANIPConnection:1"

/** Against a router of the test's own on this machine, which answers as the UPnP standard has a router answer. */
class UpnpRouterTest {
    @get:Rule
    val deadline = hardDeadline()

    private val home = InetAddress.getLoopbackAddress()
    private val door = DatagramSocket(InetSocketAddress(home, 0))
    private val web = HttpServer.create(InetSocketAddress(home, 0), 0)
    private val router = UpnpRouter({ seen }, InetSocketAddress(home, door.localPort))

    private val ports = mutableMapOf<String, String>()
    private var address = "203.0.113.7"
    private var seen: String? = "203.0.113.7"
    private var taken = emptySet<String>()
    private var leases = true

    private fun plugIn(description: String = described("/control")) {
        thread(isDaemon = true) {
            val question = DatagramPacket(ByteArray(2048), 2048)

            try {
                while (true) {
                    door.receive(question)
                    val answer = "HTTP/1.1 200 OK\r\nST: upnp:rootdevice\r\nLocation: http://127.0.0.1:${web.address.port}/root.xml\r\n\r\n".toByteArray()
                    if ("InternetGatewayDevice:1" in String(question.data, 0, question.length)) door.send(DatagramPacket(answer, answer.size, question.socketAddress))
                }
            } catch (unplugged: SocketException) {
                return@thread
            }
        }

        fun serve(path: String, answer: (String, String) -> Pair<Int, String>) = web.createContext(path) { exchange ->
            val (status, body) = answer(exchange.requestHeaders.getFirst("SOAPAction").orEmpty(), exchange.requestBody.readBytes().decodeToString())
            exchange.sendResponseHeaders(status, body.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(body.toByteArray()) }
        }

        serve("/root.xml") { _, _ -> 200 to description }
        serve("/control", ::control)
        web.start()
    }

    /** How a router describes itself that is spoken to at [control]. */
    private fun described(control: String) = """<root><device><serviceList>
        <service><serviceType>urn:schemas-upnp-org:service:Layer3Forwarding:1</serviceType><controlURL>/elsewhere</controlURL></service>
        <service>
            <serviceType>$SERVICE</serviceType>
            <controlURL>$control</controlURL>
        </service></serviceList></device></root>"""

    private fun control(action: String, body: String): Pair<Int, String> {
        fun argument(name: String) = Regex("<$name>(.*?)</$name>").find(body)!!.groupValues[1]
        fun done(name: String, said: String = "") = 200 to "<s:Envelope><s:Body><u:${name}Response xmlns:u=\"$SERVICE\">$said</u:${name}Response></s:Body></s:Envelope>"
        fun refused(code: Int) = 500 to "<s:Envelope><s:Body><s:Fault><detail><UPnPError><errorCode>$code</errorCode></UPnPError></detail></s:Fault></s:Body></s:Envelope>"

        return when (action) {
            "\"$SERVICE#GetExternalIPAddress\"" -> done("GetExternalIPAddress", "<NewExternalIPAddress xmlns:dt=\"urn:schemas-microsoft-com:datatypes\" dt:dt=\"string\">$address</NewExternalIPAddress>")

            "\"$SERVICE#AddPortMapping\"" -> when {
                argument("NewExternalPort") in taken -> refused(718)
                !leases && argument("NewLeaseDuration") != "0" -> refused(725)
                else -> done("AddPortMapping").also {
                    ports[argument("NewExternalPort")] = "${argument("NewProtocol")} ${argument("NewInternalClient")}:${argument("NewInternalPort")}"
                }
            }

            "\"$SERVICE#DeletePortMapping\"" -> done("DeletePortMapping").also { ports -= argument("NewExternalPort") }

            else -> refused(401)
        }
    }

    @After
    fun unplug() {
        door.close()
        web.stop(0)
    }

    private fun whyNot() = runBlocking { runCatching { router.opening(4000) { } } }.exceptionOrNull().let { (it as NoWayInException).why }

    @Test
    fun aPortIsOpenForAsLongAsItIsNeeded() = runBlocking {
        plugIn()

        router.opening(4000) { at ->
            assertEquals(Door("203.0.113.7", 4000), at)
            assertEquals(mapOf("4000" to "TCP 127.0.0.1:4000"), ports)
        }

        assertEquals(emptyMap<String, String>(), ports)
    }

    @Test
    fun aPortIsClosedWhenItsTableIsPutAway() = runBlocking {
        plugIn()
        val open = CompletableDeferred<Unit>()
        val opening = launch {
            router.opening(4000) {
                open.complete(Unit)
                CompletableDeferred<Unit>().await()
            }
        }

        open.await()
        opening.cancelAndJoin()

        assertEquals(emptyMap<String, String>(), ports)
    }

    @Test
    fun aRouterWhosePortIsTakenOpensAnother() = runBlocking {
        taken = setOf("4000")
        plugIn()

        router.opening(4000) { at ->
            assertNotEquals(4000, at.port)
            assertEquals(mapOf("${at.port}" to "TCP 127.0.0.1:4000"), ports)
        }
    }

    @Test
    fun aRouterThatGivesNoLeasesOpensAPortWithoutOne() = runBlocking {
        leases = false
        plugIn()

        router.opening(4000) { at -> assertEquals(4000, at.port) }
    }

    @Test
    fun aRouterDescribedByWholeAddressesIsFollowedToThem() = runBlocking {
        plugIn(described("http://127.0.0.1:${web.address.port}/control"))

        router.opening(4000) { at -> assertEquals(4000, at.port) }
    }

    @Test
    fun aRouterThatKnowsOfNoPublicAddressIsShut() {
        address = "100.64.3.4"
        plugIn()

        assertEquals(Invitation.RouterShut(4000, "127.0.0.1", noAddress = true), whyNot())
        assertEquals(emptyMap<String, String>(), ports)
    }

    @Test
    fun aRouterSeenAtAnotherAddressThanItsOwnIsShut() {
        seen = "198.51.100.9"
        plugIn()

        assertEquals(Invitation.RouterShut(4000, "127.0.0.1", noAddress = true), whyNot())
        assertEquals(emptyMap<String, String>(), ports)
    }

    @Test
    fun aRouterIsBelievedWhenNothingSaysWhereItIsSeen() = runBlocking {
        seen = null
        plugIn()

        router.opening(4000) { at -> assertEquals(Door("203.0.113.7", 4000), at) }
    }

    @Test
    fun aRouterThatDoesNotAnswerIsShut() {
        assertEquals(Invitation.RouterShut(4000, "127.0.0.1"), whyNot())
    }

    @Test
    fun aDeviceThatAnswersAndIsNoRouterIsShut() {
        plugIn("<html>Welcome</html>")

        assertEquals(Invitation.RouterShut(4000, "127.0.0.1"), whyNot())
    }

    @Test
    fun aRouterThatDescribesItselfWronglyIsShut() {
        plugIn(described("http://["))

        assertEquals(Invitation.RouterShut(4000, "127.0.0.1"), whyNot())
    }
}
