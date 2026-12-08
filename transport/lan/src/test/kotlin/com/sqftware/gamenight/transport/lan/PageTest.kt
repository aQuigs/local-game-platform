package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Countdown
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Wire
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.transport.socket.freePort
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** What a browser gets from a host. How the page then plays is for scripts/browser-night.py to say. */
class PageTest {
    @get:Rule
    val deadline = hardDeadline()

    private fun hosting(browsers: Wire<*, *>?, test: (address: String) -> Unit) = runBlocking(Dispatchers.Default) {
        hostOverLan(Room(Countdown, Countdown.wire, host = "Ann")::serve, freePort(), browsers = browsers) { port -> test(LanAddress("127.0.0.1", port).page) }
    }

    private fun get(address: String) = URI(address).toURL().openConnection() as HttpURLConnection

    private fun HttpURLConnection.text() = inputStream.reader().use { it.readText() }

    @Test
    fun aBrowserIsServedThePageAndEverythingItAsksFor() = hosting(Countdown.wire) { address ->
        val types = mutableMapOf<String, String>()

        fun follow(file: String) {
            val answer = get("$address/$file")
            types[file] = answer.contentType.substringBefore(";")
            assertEquals("$file is fetched afresh", "no-store", answer.getHeaderField("Cache-Control"))

            Regex("""(?:src="|href="|from './)([a-z]+\.[a-z]+)["']""").findAll(answer.text()).map { it.groupValues[1] }.filter { it !in types }.forEach(::follow)
        }
        follow("")

        assertEquals("text/html", types[""])
        assertEquals("text/css", types["style.css"])
        assertTrue("$types", types.keys.containsAll(listOf("main.js", "line.js", "offer.js", "versions.js")))
        assertEquals(setOf("text/javascript"), types.filterKeys { it.endsWith(".js") }.values.toSet())
    }

    @Test
    fun thePageIsToldTheVersionsItsHostSpeaks() = hosting(Wire(7, Countdown.wire.move, Countdown.wire.view)) { address ->
        assertEquals("export const versions = { protocol: $PROTOCOL, wire: 7 };", get("$address/versions.js").text().trim())
    }

    @Test
    fun aHostWithNoWireForBrowsersHasNoPage() {
        hosting(browsers = null) { address -> assertEquals(404, get(address).responseCode) }

        assertNull(thisMachine().pageAt("192.168.1.20"))
    }

    @Test
    fun aBrowserIsGivenTheSameTableThatAPhoneTypes() {
        val neighborhood = LanNeighborhood(TestDirectory(), TestNetwork(), browsers = Countdown.wire)

        assertEquals("http://192.168.1.20:29452", neighborhood.pageAt("192.168.1.20"))
        assertEquals("http://192.168.1.20:4000", neighborhood.pageAt("192.168.1.20.4000"))
    }
}
