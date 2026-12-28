package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.transport.socket.visitOverSocket
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Run on Java and on iOS, whichever phone hosts. `PageTest` and `LanNeighborhoodTest` have the rest, on Java alone. */
class HostedAlikeTest {
    private val picture = ByteArray(5_000) { (it / 7).toByte() }
    private val browsers = Browsers(pictures = "<svg/>", { file -> picture.takeIf { file == "desk.webp" } }, appId = "com.example.cards", scheme = "cards")

    private fun hosting(test: suspend (port: Int) -> Unit) = runBlocking(Dispatchers.Default) {
        withTimeout(30.seconds) {
            hostOverLan(serve = { line -> line.send("heard ${line.incoming.first()}") }, port = 0, browsers) { test(it) }
        }
    }

    @Test
    fun aGuestIsHeardAndAnswered() = hosting { port ->
        val answer = visitOverSocket("127.0.0.1", port) { line ->
            line.send("a move")
            line.incoming.first()
        }

        assertEquals("heard a move", answer)
    }

    /** An iPhone holds on to the port of a line that its own end hung up, unless told not to. */
    @Test
    fun aTableOpenedAgainAtOnceHasThePortItHad() = runBlocking(Dispatchers.Default) {
        suspend fun open(port: Int) = hostOverLan(serve = { line -> line.send("welcome") }, port) { opened ->
            visitOverSocket("127.0.0.1", opened) { it.incoming.first() }
            opened
        }

        withTimeout(30.seconds) {
            val port = open(port = 0)

            assertEquals(port, open(port))
        }
    }

    @Test
    fun aBrowserIsServedThePageAndWhatItStartsWith() = hosting { port ->
        suspend fun get(file: String): HttpResponse = HttpClient(CIO).use { it.get("http://127.0.0.1:$port/$file") }

        val types = mapOf("" to "text/html", "scripts" to "application/json", "style.css" to "text/css", "desk.webp" to "image/webp")
        assertEquals(types, types.mapValues { (file) -> get(file).contentType()?.withoutParameters().toString() })
        assertEquals(404, get("nothing.webp").status.value)

        val zipped = get("desk.webp")
        assertEquals("gzip", zipped.headers[HttpHeaders.ContentEncoding])
        assertEquals("${picture.size}", zipped.headers["Unzipped-Length"])
        assertContentEquals(picture.zipped(), zipped.bodyAsBytes())
    }
}
