package com.sqftware.gamenight.transport.socket

import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.TABLE_WIRE
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.platform.hostLink
import com.sqftware.gamenight.platform.link
import com.sqftware.gamenight.platform.parted
import com.sqftware.gamenight.platform.take
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.left
import com.sqftware.gamenight.table.outcomeOf
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** A host and its guests on this machine's own network: real sockets, with nothing between them but the wire. */
class SocketsTest {
    @get:Rule
    val deadline = hardDeadline()

    /** What the app's guest says first, for a device a test drives by hand. */
    private val JOIN = """{"type":"join","protocol":$PROTOCOL,"wire":$TABLE_WIRE,"name":"Bea"}"""

    /** How a device asks for a line on which what is said may be deflated. */
    private val DEFLATING = "Sec-WebSocket-Extensions: permessage-deflate\r\n"

    // Countdown gives the first turn to the seat its seed names: the host
    private val room = Room(Countdown, host = "Ann", Rules.DEFAULT.with(Countdown.startOption, 5), seeds = { 0 })

    private class Visitor(val guest: Guest, val visiting: Job)

    // On any free port, never the one the app asks for: a table open on this machine must not change what is tested
    private fun onTheNetwork(test: suspend CoroutineScope.(port: Int) -> Unit) = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) { hostOverSocket(room::serve, port = freePort()) { port -> coroutineScope { test(port) } } }
    }

    /** A guest on a device of its own, once the host has seated it. */
    private suspend fun CoroutineScope.visit(port: Int, name: String, key: String? = null): Visitor {
        val guest = Guest()
        val visiting = launch { visitOverSocket("127.0.0.1", port) { line -> guest.join(line, name, key) } }
        guest.visit.first { it.place != null || it.parted != null }

        return Visitor(guest, visiting)
    }

    private suspend fun SeatLink.showing(left: Int) = snapshots.first { it.left == left }

    @Test
    fun aGameIsPlayedToItsEndBetweenDevices() = onTheNetwork { port ->
        val bea = visit(port, "Bea")
        assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)

        room.deal()
        val ann = room.hostLink()
        val beas = bea.guest.link()

        ann.take(2, seen = ann.showing(5).version)
        beas.take(2, seen = beas.showing(3).version)
        ann.take(1, seen = ann.showing(1).version)

        val over = outcomeOf(listOf(setOf(Seat(0)), setOf(Seat(1))))
        assertEquals(over, beas.snapshots.first { it.outcome != null }.outcome)

        room.close()
        assertEquals(Parting.ENDED, bea.guest.parted())
        bea.visiting.join()
    }

    @Test
    fun aGuestWhoseLineIsCutMidGameComesBackToItsSeat() = onTheNetwork { port ->
        val bea = visit(port, "Bea")
        val key = bea.guest.visit.value.key
        room.deal()
        val ann = room.hostLink()
        bea.guest.link()

        bea.visiting.cancelAndJoin()
        ann.take(2, seen = 0)
        val back = visit(port, "Bea", key)

        assertEquals(Seat(1), back.guest.visit.value.place?.seat)
        back.guest.link().take(1, seen = back.guest.link().showing(3).version)
        assertEquals(setOf(Seat(0)), ann.showing(2).toAct)

        room.close()
        back.visiting.join()
    }

    @Test
    fun aGuestWhoLeavesBeforeTheDealIsSeenToHaveGone() = onTheNetwork { port ->
        val bea = visit(port, "Bea")
        visit(port, "Cy")
        room.place.first { it.players == listOf("Ann", "Bea", "Cy") }

        bea.visiting.cancelAndJoin()

        assertEquals(listOf("Ann", "Cy"), room.place.first { it.players.size == 2 }.players)
        room.close()
    }

    @Test
    fun aGuestTurnedAwayHearsWhyBeforeItsLineCloses() = onTheNetwork { port ->
        visit(port, "Bea")
        visit(port, "Cy")

        // Anyone else would watch, but not by a name already at the table
        val another = visit(port, "Cy")

        assertEquals(Parting.FULL, another.guest.visit.value.parted)
        another.visiting.join()
        room.close()
    }

    @Test
    fun theHostNoticesAGuestThatHasGoneSilent() = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) {
            hostOverSocket(room::serve, port = freePort(), askEvery = 200.milliseconds) { port ->
                knock(port).use { socket ->
                    socket.say(JOIN)
                    room.place.first { it.players == listOf("Ann", "Bea") }

                    assertEquals(listOf("Ann"), room.place.first { it.players.size == 1 }.players)
                }
            }
        }
    }

    @Test
    fun aGuestThatAnswersNothingIsThereForAsLongAsItSaysAnything() = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) {
            hostOverSocket(room::serve, port = freePort(), askEvery = 500.milliseconds) { port ->
                knock(port).use { socket ->
                    delay(2.seconds)
                    socket.say(JOIN)
                    room.place.first { it.players == listOf("Ann", "Bea") }

                    val saying = launch { while (true) socket.say("").also { delay(300.milliseconds) } }
                    assertNull("its word was not taken for a sign of life", withTimeoutOrNull(3.seconds) { room.place.first { it.players.size == 1 } })
                    saying.cancelAndJoin()
                }
            }
        }
    }

    @Test
    fun aGuestNoticesAHostThatHasGoneSilent() = runBlocking(Dispatchers.Default) {
        silentHost().use { door ->
            val guest = Guest()

            withTimeout(30_000) {
                // The call must first be taken within twice this, which a busy machine does not manage in a fraction of a second
                visitOverSocket("127.0.0.1", door.localPort, askEvery = 1.seconds) { line -> guest.join(line, "Bea") }
            }

            assertEquals(Parting.UNREACHABLE, guest.visit.value.parted)
        }
    }

    @Test
    fun aLineTheHostClosesOnADeviceGoneSilentIsDoneWithAtOnce() = runBlocking(Dispatchers.Default) {
        val done = CompletableDeferred<Unit>()

        withTimeout(30_000) {
            hostOverSocket({ line -> room.serve(line).also { done.complete(Unit) } }, port = freePort()) { port ->
                knock(port).use { socket ->
                    socket.say(JOIN)
                    room.place.first { it.players == listOf("Ann", "Bea") }

                    // Told the table has ended, the device never answers, and the host stops asking after it once it has said goodbye
                    room.close()

                    withTimeout(2_000) { done.await() }
                }
            }
        }
    }

    @Test
    fun aDeviceThatTakesTheCallAndNeverAnswersIsGivenUpOn() = runBlocking(Dispatchers.Default) {
        ServerSocket(freePort()).use { door ->
            val reached = withTimeout(30_000) { runCatching { visitOverSocket("127.0.0.1", door.localPort, askEvery = 200.milliseconds) { } } }

            assertTrue("$reached", reached.exceptionOrNull() is IOException)
        }
    }

    @Test
    fun aGuestIsNotSentOnToAnotherAddressByTheOneItWasGiven() = runBlocking(Dispatchers.Default) {
        silentHost().use { elsewhere ->
            webServer("302 Found\r\nLocation: ws://127.0.0.1:${elsewhere.localPort}/").use { door ->
                val reached = withTimeout(30_000) { runCatching { visitOverSocket("127.0.0.1", door.localPort) { } } }

                assertTrue("$reached", reached.exceptionOrNull() is IOException)
            }
        }
    }

    @Test
    fun whatAnswersWithoutBeingATableIsNotReached() = runBlocking(Dispatchers.Default) {
        webServer().use { door ->
            val reached = withTimeout(30_000) { runCatching { visitOverSocket("127.0.0.1", door.localPort) { } } }

            assertTrue("$reached", reached.exceptionOrNull() is IOException)
        }
    }

    @Test
    fun aMessageTooLargeToBeFromTheAppCutsOnlyTheLineItCameOn() = onTheNetwork { port ->
        val bea = visit(port, "Bea")

        knock(port).use { socket ->
            // The start of a message a little over the largest allowed, which is as much of it as the host should wait to hear
            socket.getOutputStream().write(byteArrayOf(0x81.toByte(), 0xFF.toByte(), 0, 0, 0, 0, 0, 0x04, 0x93.toByte(), 0xE0.toByte(), 0, 0, 0, 0))
            socket.getOutputStream().flush()

            assertEquals("the host hangs up, saying the message was too big", 1009, socket.closeCode())
        }

        room.deal()
        assertEquals(5, bea.guest.link().snapshots.first().left)
        room.close()
    }

    /** As Safari needs it: whole in one frame, and with no block marked as the last, after either of which it has hung up. */
    @Test
    fun aDeviceThatCanInflateIsSentLessAndAnyOtherTheWordsThemselves() = runBlocking(Dispatchers.Default) {
        val views = List(3) { view -> List(500) { "card ${it % 52} of view $view" }.joinToString() }

        withTimeout(30_000) {
            hostOverSocket({ line -> views.forEach { line.send(it) } }, port = freePort()) { port ->
                knock(port, DEFLATING).use { socket ->
                    val heard = socket.pastTheAnswer()
                    val inflater = Inflater(true)

                    for (view in views) {
                        val (start, said) = heard.frame()
                        assertEquals("one frame of text, deflated", 0xC1, start)
                        assertEquals("the last block", 0, said[0].toInt() and 1)
                        assertTrue("${said.size} bytes of ${view.length}", said.size < view.length / 8)

                        val inflated = ByteArray(view.length)
                        inflater.setInput(said + byteArrayOf(0, 0, -1, -1))
                        assertEquals(view.length, inflater.inflate(inflated))
                        assertEquals(view, inflated.decodeToString())
                    }
                }

                knock(port).use { socket ->
                    val heard = socket.pastTheAnswer()

                    for (view in views) {
                        val (start, said) = heard.frame()
                        assertEquals("one frame of text", 0x81, start)
                        assertEquals(view, said.decodeToString())
                    }
                }
            }
        }
    }

    @Test
    fun aGuestInTheAppIsSentLessToo() = runBlocking(Dispatchers.Default) {
        val view = List(5_000) { "card ${it % 52}" }.joinToString()
        val crossed = AtomicInteger()

        withTimeout(30_000) {
            hostOverSocket({ line -> line.send(view) }, port = freePort()) { port ->
                between(port, crossed).use { door ->
                    assertEquals(view, visitOverSocket("127.0.0.1", door.localPort) { line -> line.incoming.first() })
                }
            }
        }

        assertTrue("$crossed bytes of ${view.length}", crossed.get() < view.length / 8)
    }

    @Test
    fun aFewLettersThatInflateToMoreThanTheAppSaysAreNeverTakenIn() = runBlocking(Dispatchers.Default) {
        val heard = CompletableDeferred<List<String>>()
        val bomb = ByteArrayOutputStream().also { DeflaterOutputStream(it, Deflater(9, true)).use { zip -> zip.write(ByteArray(10_000_000)) } }.toByteArray()
        require(bomb.size < 16 * 1024) { "it is to be refused for what it inflates to" }

        withTimeout(30_000) {
            hostOverSocket({ line -> heard.complete(line.incoming.toList()) }, port = freePort()) { port ->
                knock(port, DEFLATING).use { socket ->
                    socket.getOutputStream().write(byteArrayOf(0xC1.toByte(), 0xFE.toByte(), (bomb.size shr 8).toByte(), bomb.size.toByte(), 0, 0, 0, 0) + bomb)

                    assertEquals("its line is cut", emptyList<String>(), heard.await())
                }
            }
        }
    }

    @Test
    fun aBrowserGetsALineFromTheHostsOwnPageAndNoOtherSite() = onTheNetwork { port ->
        knock(port, "Origin: http://elsewhere.example\r\n").use { socket -> assertEquals("turned away by policy", 1008, socket.closeCode()) }

        knock(port, "Origin: http://localhost\r\n").use { socket ->
            socket.say(JOIN)
            assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)
        }

        room.close()
    }

    @Test
    fun aDeviceThatAsksAndAsksWithoutReadingTheAnswersIsCutOff() = onTheNetwork { port ->
        knock(port).use { socket ->
            // Each ping must be answered with its own 125 bytes, and the answers nobody reads pile up at the host
            val ping = byteArrayOf(0x89.toByte(), (0x80 or 125).toByte(), 0, 0, 0, 0) + ByteArray(125)
            val out = socket.getOutputStream().buffered()

            val sent = runCatching { repeat(200_000) { out.write(ping) } }

            assertTrue("the host went on answering, and holding the answers, without end", sent.exceptionOrNull() is IOException)
        }

        room.close()
    }

    @Test
    fun aDeviceTheHostIsDoneWithCannotGoOnSending() = runBlocking(Dispatchers.Default) {
        hostOverSocket({ line -> line.close() }, port = freePort()) { port ->
            knock(port).use { socket ->
                val message = byteArrayOf(0x82.toByte(), 0xFE.toByte(), 0x20, 0, 0, 0, 0, 0) + ByteArray(0x2000)

                val sent = runCatching { repeat(10_000) { socket.getOutputStream().write(message) } }

                assertTrue("the host went on taking what it sent", sent.exceptionOrNull() is IOException)
            }
        }
    }

    @Test
    fun thereIsNothingToReachOnceTheTableIsNoLongerOpen() {
        var port = 0
        onTheNetwork { port = it }

        val reached = runBlocking { runCatching { visitOverSocket("127.0.0.1", port) { } } }

        assertTrue("$reached", reached.isFailure)
    }

    @Test
    fun aTableOpensOnThePortAskedForAndOnAnotherWhenThatIsTaken() = runBlocking(Dispatchers.Default) {
        val asked = freePort()

        withTimeout(30_000) {
            hostOverSocket(room::serve, port = asked) { first ->
                assertEquals(asked, first)

                hostOverSocket(Room(Countdown, host = "Zed")::serve, port = asked) { second ->
                    assertNotEquals(asked, second)

                    coroutineScope {
                        assertEquals(listOf("Ann", "Bea"), visit(first, "Bea").guest.visit.value.place?.players)
                        assertEquals(listOf("Zed", "Cy"), visit(second, "Cy").guest.visit.value.place?.players)
                        coroutineContext.cancelChildren()
                    }
                }
            }
        }
    }

    /** A device that asks for the table the way the app does, and from then on does only what a test makes it do. */
    private fun knock(port: Int, header: String = "") = Socket("127.0.0.1", port).apply {
        soTimeout = 20_000
        getOutputStream().write(
            ("GET /table HTTP/1.1\r\nHost: localhost\r\n${header}Upgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n\r\n").toByteArray(),
        )
    }

    /** What the host says once it has answered the knock. */
    private fun Socket.pastTheAnswer() = DataInputStream(getInputStream()).also { heard ->
        var last = 0
        while (last != 0x0D0A0D0A) {
            last = (last shl 8) or heard.readUnsignedByte()
        }
    }

    /** The first byte of the next frame, which says what kind it is, and what is in it. */
    private fun DataInputStream.frame(): Pair<Int, ByteArray> {
        val start = readUnsignedByte()
        val size = readUnsignedByte().let { if (it == 126) readUnsignedShort() else it }

        return start to ByteArray(size).also(::readFully)
    }

    /** The code the host gives for hanging up, read past its answer to the knock and anything it says before. */
    private fun Socket.closeCode(): Int {
        val heard = pastTheAnswer()
        val (_, said) = generateSequence { heard.frame() }.first { (start, _) -> start and 0x0F == 0x8 }

        return ((said[0].toInt() and 0xFF) shl 8) or (said[1].toInt() and 0xFF)
    }

    /** Sends one short message as a WebSocket carries it from a guest. */
    private fun Socket.say(message: String) {
        val text = message.toByteArray()
        require(text.size < 126) { "only a short message has a length that fits in one byte" }

        getOutputStream().write(byteArrayOf(0x81.toByte(), (0x80 or text.size).toByte(), 0, 0, 0, 0) + text)
        getOutputStream().flush()
    }

    /** Something else on the network that a device might be pointed at: it hears one request out, and as a rule has no such page. */
    private fun webServer(answer: String = "404 Not Found") = ServerSocket(freePort()).also { door ->
        thread(isDaemon = true) {
            door.accept().use { socket ->
                val asked = socket.getInputStream().bufferedReader()
                do {
                    val line = asked.readLine()
                } while (!line.isNullOrEmpty())

                socket.getOutputStream().write("HTTP/1.1 $answer\r\nContent-Length: 0\r\n\r\n".toByteArray())
                socket.getOutputStream().flush()
            }
        }
    }

    /** Hands one device on to the host at [port], counting the bytes that [crossed] to it. */
    private fun between(port: Int, crossed: AtomicInteger) = ServerSocket(freePort()).also { door ->
        thread(isDaemon = true) {
            val guest = door.accept()
            val host = Socket("127.0.0.1", port)
            thread(isDaemon = true) { runCatching { guest.getInputStream().copyTo(host.getOutputStream()) } }

            runCatching {
                val some = ByteArray(1024)
                while (true) {
                    val size = host.getInputStream().read(some)
                    if (size < 0) break
                    crossed.addAndGet(size)
                    guest.getOutputStream().write(some, 0, size)
                }
            }

            host.close()
            guest.close()
        }
    }

    /** A host that lets one device in and then says nothing more, like a phone gone out of range. */
    private fun silentHost() = ServerSocket(freePort()).also { door ->
        thread(isDaemon = true) {
            val socket = door.accept()
            val asked = socket.getInputStream().bufferedReader()
            val key = generateSequence { asked.readLine() }.first { it.startsWith("Sec-WebSocket-Key", ignoreCase = true) }.substringAfter(":").trim()
            val accepted = Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-1").digest("${key}258EAFA5-E914-47DA-95CA-C5AB0DC85B11".toByteArray()),
            )

            socket.getOutputStream().write(
                "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accepted\r\n\r\n".toByteArray(),
            )
            // Held open, saying nothing, until the test closes the door and so ends this wait at it
            try {
                door.accept()
            } catch (closed: IOException) {
                socket.close()
            }
        }
    }
}
