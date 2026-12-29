package com.sqftware.gamenight.transport.internet

import java.io.DataInputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val QUESTION = 0x00010000
private const val COOKIE = 0x2112A442
private const val ADDRESS: Short = 0x0020
private const val IPV4_LENGTH = 8

// A packet can go missing
private const val TRIES = 3
private const val ANSWERED_WITHIN_MILLIS = 500

/** Something on the internet that says what address it sees this device at. */
fun interface Mirror {
    /** Null if it does not say. */
    suspend fun address(): String?
}

/** A server that says so as STUN has it: RFC 8489. */
class Stun(private val host: String = "stun.cloudflare.com", private val port: Int = 3478) : Mirror {
    override suspend fun address(): String? = withContext(Dispatchers.IO) {
        try {
            DatagramSocket().use { socket ->
                socket.connect(InetSocketAddress(ipv4(host), port))
                socket.soTimeout = ANSWERED_WITHIN_MILLIS

                // The same each time, so that an answer can be late
                val question = ByteBuffer.allocate(20).putInt(QUESTION).putInt(COOKIE).put(randomBytes(12)).array()
                (1..TRIES).firstNotNullOfOrNull { socket.ask(question) }
            }
        } catch (offline: IOException) {
            null
        }
    }

    private fun DatagramSocket.ask(question: ByteArray): String? = try {
        val answer = DatagramPacket(ByteArray(512), 512)

        send(DatagramPacket(question, question.size))
        receive(answer)

        DataInputStream(answer.data.inputStream(0, answer.length)).answerTo(question)
    } catch (silentOrCutShort: IOException) {
        null
    }
}

/** The address in this answer to the [question], which it has the cookie and id of. */
private fun DataInputStream.answerTo(question: ByteArray): String? {
    fun bytes(count: Int) = ByteArray(count).also(::readFully)

    bytes(4)
    if (!bytes(16).contentEquals(question.copyOfRange(4, 20))) return null

    while (true) {
        val about = readShort()
        val length = readUnsignedShort()
        // Padded to a multiple of four
        val said = bytes((length + 3) / 4 * 4)

        if (about == ADDRESS && length == IPV4_LENGTH) {
            val address = ByteBuffer.wrap(said).getInt(4) xor COOKIE

            return InetAddress.getByAddress(ByteBuffer.allocate(4).putInt(address).array()).hostAddress
        }
    }
}
