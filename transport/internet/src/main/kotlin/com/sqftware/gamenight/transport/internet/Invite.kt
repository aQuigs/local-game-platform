package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.shown
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import kotlin.time.Duration

private const val VERSION = 1
private const val SECRET_BYTES = 16

// Found anywhere in what is pasted: a friend is sent the code in a message, and is likely to copy all of it
private val CODE = Regex("gamenight:([A-Za-z0-9_-]+)")

// None where there are several, as in a message to everyone: whose it is cannot be told
private val PASS = Regex("&seat=([A-Za-z0-9-]+)")

/** This link to an invite with a [pass] to the seat of [player], which the page reads too. */
internal fun String.withPass(player: String, pass: String) = "$this&seat=$pass&name=${URLEncoder.encode(player, Charsets.UTF_8)}"

internal fun passIn(text: String): String? = PASS.findAll(text).map { it.groupValues[1] }.distinct().singleOrNull()

/** Where on the internet a table is reached, for as long as that [lasts]. */
data class Door(val host: String, val port: Int, val lasts: Duration = Duration.INFINITE)

/** The address of the computer called [name], of the only kind that an invite has room for. */
internal fun ipv4(name: String): String = InetAddress.getAllByName(name).firstNotNullOfOrNull { (it as? Inet4Address)?.hostAddress }
    ?: throw IOException("$name has no IPv4 address")

/** What gets a friend in at a table: where it is, the [secret] that both ends of a line to it prove they know, and its sign. */
internal class Invite(val door: Door, val secret: ByteArray, val sign: Sign) {
    /** This invite as a friend is sent it, to open in a browser or paste in the app. A browser keeps what follows the # to itself. */
    val link: String get() = "http://${door.host}:${door.port}/#$code"

    /** All that is in this invite, whose secret `seal.js` reads too. */
    val code: String get() {
        val bytes = ByteArrayOutputStream()

        DataOutputStream(bytes).run {
            writeByte(VERSION)
            write(InetAddress.getByName(door.host).address)
            writeShort(door.port)
            write(secret)
            writeUTF(sign.host)
            writeUTF(sign.game)
        }

        return "gamenight:" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray())
    }

    companion object {
        fun newSecret() = randomBytes(SECRET_BYTES)

        fun secretOf(key: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).copyOf(SECRET_BYTES)

        fun read(text: String): Invite? = try {
            CODE.find(text)?.let { read(DataInputStream(Base64.getUrlDecoder().decode(it.groupValues[1]).inputStream())) }
        } catch (garbled: IOException) {
            null
        } catch (notBase64: IllegalArgumentException) {
            null
        }

        private fun read(from: DataInputStream): Invite? {
            fun bytes(count: Int) = ByteArray(count).also(from::readFully)

            if (from.readByte().toInt() != VERSION) return null

            val door = Door(checkNotNull(InetAddress.getByAddress(bytes(4)).hostAddress), from.readUnsignedShort())
            val invite = Invite(door, bytes(SECRET_BYTES), Sign(from.readUTF().shown(), from.readUTF().shown()))

            return invite.takeIf { from.read() == -1 }
        }
    }
}
