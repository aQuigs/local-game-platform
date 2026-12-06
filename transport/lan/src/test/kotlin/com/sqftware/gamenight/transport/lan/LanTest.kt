package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Countdown
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Wire
import com.sqftware.gamenight.platform.hostLink
import java.io.DataInputStream
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A host and its guests on this machine's own network: real sockets, with nothing between them but the wire. */
class LanTest {
    private val wire = Wire(version = 1, Int.serializer(), Int.serializer())

    /** What the app's guest says first, for a device a test drives by hand. */
    private val JOIN = """{"type":"join","protocol":1,"wire":1,"name":"Bea"}"""

    // Countdown gives the first turn to the seat its seed names: the host
    private val room = Room(Countdown, wire, host = "Ann", seeds = { 0 })

    private class Visitor(val guest: Guest<Int, Int>, val visiting: Job) {
        suspend fun link(): SeatLink<Int, Int> = guest.visit.first { it.place?.link != null }.place!!.link!!
    }

    // On any free port, never the one the app asks for: a table open on this machine must not change what is tested
    private fun onTheNetwork(test: suspend CoroutineScope.(port: Int) -> Unit) = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) { hostOverLan(room::serve, port = 0) { port -> coroutineScope { test(port) } } }
    }

    /** A guest on a device of its own, once the host has seated it. */
    private suspend fun CoroutineScope.visit(port: Int, name: String, key: String? = null): Visitor {
        val guest = CompletableDeferred<Guest<Int, Int>>()
        val visiting = launch { visitOverLan("127.0.0.1", port) { line -> Guest(line, wire).also(guest::complete).join(name, key) } }

        return Visitor(guest.await(), visiting).also { it.guest.visit.first { visit -> visit.place != null || visit.parted != null } }
    }

    private suspend fun SeatLink<Int, Int>.showing(view: Int) = snapshots.first { it.view == view }

    @Test
    fun aGameIsPlayedToItsEndBetweenDevices() = onTheNetwork { port ->
        val bea = visit(port, "Bea")
        assertEquals(listOf("Ann", "Bea"), room.place.first { it.players.size == 2 }.players)

        room.deal(Rules.DEFAULT.with(Countdown.startOption, 5))
        val ann = room.hostLink()
        val beas = bea.link()

        ann.play(2, seen = ann.showing(5).version)
        beas.play(2, seen = beas.showing(3).version)
        ann.play(1, seen = ann.showing(1).version)

        val over = Outcome(listOf(setOf(Seat(0)), setOf(Seat(1))))
        assertEquals(over, beas.snapshots.first { it.outcome != null }.outcome)

        room.close()
        assertEquals(Parting.ENDED, bea.guest.visit.first { it.parted != null }.parted)
        bea.visiting.join()
    }

    @Test
    fun aGuestWhoseLineIsCutMidGameComesBackToItsSeat() = onTheNetwork { port ->
        val bea = visit(port, "Bea")
        val key = bea.guest.visit.value.key
        room.deal(Rules.DEFAULT)
        val ann = room.hostLink()
        bea.link()

        bea.visiting.cancelAndJoin()
        ann.play(2, seen = 0)
        val back = visit(port, "Bea", key)

        assertEquals(Seat(1), back.guest.visit.value.place?.seat)
        back.link().play(1, seen = back.link().showing(8).version)
        assertEquals(setOf(Seat(0)), ann.showing(7).toAct)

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

        val dee = visit(port, "Dee")

        assertEquals(Parting.FULL, dee.guest.visit.value.parted)
        dee.visiting.join()
        room.close()
    }

    @Test
    fun theHostNoticesAGuestThatHasGoneSilent() = runBlocking(Dispatchers.Default) {
        withTimeout(30_000) {
            hostOverLan(room::serve, port = 0, askEvery = 200.milliseconds) { port ->
                knock(port).use { socket ->
                    socket.say(JOIN)
                    room.place.first { it.players == listOf("Ann", "Bea") }

                    assertEquals(listOf("Ann"), room.place.first { it.players.size == 1 }.players)
                }
            }
        }
    }

    @Test
    fun aGuestNoticesAHostThatHasGoneSilent() = runBlocking(Dispatchers.Default) {
        silentHost().use { door ->
            val guest = CompletableDeferred<Guest<Int, Int>>()

            withTimeout(30_000) {
                // The call must first be taken within twice this, which a busy machine does not manage in a fraction of a second
                visitOverLan("127.0.0.1", door.localPort, askEvery = 1.seconds) { line -> Guest(line, wire).also(guest::complete).join("Bea") }
            }

            assertEquals(Parting.LOST, guest.await().visit.value.parted)
        }
    }

    @Test
    fun aLineTheHostClosesOnADeviceGoneSilentIsDoneWithAtOnce() = runBlocking(Dispatchers.Default) {
        val done = CompletableDeferred<Unit>()

        withTimeout(30_000) {
            hostOverLan({ line -> room.serve(line).also { done.complete(Unit) } }, port = 0) { port ->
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
        ServerSocket(0).use { door ->
            val reached = withTimeout(30_000) { runCatching { visitOverLan("127.0.0.1", door.localPort, askEvery = 200.milliseconds) { } } }

            assertTrue("$reached", reached.exceptionOrNull() is IOException)
        }
    }

    @Test
    fun whatAnswersWithoutBeingATableIsNotReached() = runBlocking(Dispatchers.Default) {
        webServer().use { door ->
            val reached = withTimeout(30_000) { runCatching { visitOverLan("127.0.0.1", door.localPort) { } } }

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

        room.deal(Rules.DEFAULT)
        assertEquals(10, bea.link().snapshots.first().view)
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
    fun thereIsNothingToReachOnceTheTableIsNoLongerOpen() {
        var port = 0
        onTheNetwork { port = it }

        val reached = runBlocking { runCatching { visitOverLan("127.0.0.1", port) { } } }

        assertTrue("$reached", reached.isFailure)
    }

    @Test
    fun aTableOpensOnThePortAskedForAndOnAnotherWhenThatIsTaken() = runBlocking(Dispatchers.Default) {
        val asked = ServerSocket(0).use { it.localPort }

        withTimeout(30_000) {
            hostOverLan(room::serve, port = asked) { first ->
                assertEquals(asked, first)

                hostOverLan(Room(Countdown, wire, host = "Zed")::serve, port = asked) { second ->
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
    private fun knock(port: Int) = Socket("127.0.0.1", port).apply {
        soTimeout = 20_000
        getOutputStream().write(
            ("GET /table HTTP/1.1\r\nHost: localhost\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n\r\n").toByteArray(),
        )
    }

    /** The code the host gives for hanging up, read past its answer to the knock and anything it says before. */
    private fun Socket.closeCode(): Int {
        val heard = DataInputStream(getInputStream())
        var last = 0
        while (last != 0x0D0A0D0A) {
            last = (last shl 8) or heard.readUnsignedByte()
        }

        while (true) {
            val kind = heard.readUnsignedByte() and 0x0F
            val said = ByteArray(heard.readUnsignedByte() and 0x7F).also(heard::readFully)
            if (kind == 0x8) {
                return ((said[0].toInt() and 0xFF) shl 8) or (said[1].toInt() and 0xFF)
            }
        }
    }

    /** Sends one short message as a WebSocket carries it from a guest. */
    private fun Socket.say(message: String) {
        val text = message.toByteArray()
        require(text.size < 126) { "only a short message has a length that fits in one byte" }

        getOutputStream().write(byteArrayOf(0x81.toByte(), (0x80 or text.size).toByte(), 0, 0, 0, 0) + text)
        getOutputStream().flush()
    }

    /** Something else on the network that a device might be pointed at: it hears one request out, and has no such page. */
    private fun webServer() = ServerSocket(0).also { door ->
        thread(isDaemon = true) {
            door.accept().use { socket ->
                val asked = socket.getInputStream().bufferedReader()
                do {
                    val line = asked.readLine()
                } while (!line.isNullOrEmpty())

                socket.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray())
                socket.getOutputStream().flush()
            }
        }
    }

    /** A host that lets one device in and then says nothing more, like a phone gone out of range. */
    private fun silentHost() = ServerSocket(0).also { door ->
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
