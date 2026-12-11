package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.hardDeadline
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Against a server of the test's own on this machine, which answers as the standard has it. */
class StunTest {
    @get:Rule
    val deadline = hardDeadline()

    private val server = DatagramSocket(InetSocketAddress(InetAddress.getLoopbackAddress(), 0))

    private fun bytes(hex: String) = hex.replace(" ", "").hexToByteArray()

    // 192.0.2.1 at port 32853, as in the standard's own example, RFC 5769
    private val address = bytes("0020 0008 0001 a147 e112a643")

    /** What a device is told that asks, and has each of [answers] in turn to the id it asked with, where null is none. */
    private fun told(vararg answers: (id: ByteArray) -> ByteArray?): String? {
        thread(isDaemon = true) {
            for (answer in answers) {
                val question = DatagramPacket(ByteArray(512), 512)
                server.receive(question)
                val said = answer(question.data.copyOfRange(8, 20)) ?: continue
                server.send(DatagramPacket(said, said.size, question.socketAddress))
            }
        }

        return runBlocking { Stun("127.0.0.1", server.localPort).address() }
    }

    private fun answer(id: ByteArray, said: ByteArray) = bytes("0101 %04x 2112a442".format(said.size)) + id + said

    @After
    fun close() = server.close()

    @Test
    fun aDeviceIsToldItsAddress() = assertEquals("192.0.2.1", told({ answer(it, address) }))

    @Test
    fun whatElseIsSaidIsPassedOver() {
        val software = bytes("8022 0005 68656c6c6f 000000")
        val ipv6 = bytes("0020 0014 0002 a147 00000000000000000000000000000000")

        assertEquals("192.0.2.1", told({ answer(it, software + ipv6 + address) }))
    }

    @Test
    fun anAnswerThatComesOnceItIsAskedAgainStillCounts() {
        lateinit var first: ByteArray

        assertEquals("192.0.2.1", told({ id -> null.also { first = id } }, { answer(first, address) }))
    }

    @Test
    fun anAnswerToAnotherQuestionOrOneCutShortSaysNothing() =
        assertNull(told({ answer(ByteArray(12), address) }, { answer(it, address).copyOf(27) }, { answer(it, ByteArray(0)) }))

    @Test
    fun aServerThatIsSilentSaysNothing() = assertNull(told())
}
