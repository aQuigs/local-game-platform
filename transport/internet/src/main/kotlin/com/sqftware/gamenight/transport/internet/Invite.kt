package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.shown
import io.ktor.http.encodeURLParameter
import kotlin.io.encoding.Base64
import kotlin.time.Duration
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.readByteArray
import kotlinx.io.readUShort
import kotlinx.io.writeUByte
import kotlinx.io.writeUShort

private const val VERSION = 1
private const val SECRET_BYTES = 16

// Found anywhere in what is pasted: a friend is sent the code in a message, and is likely to copy all of it
private val CODE = Regex("gamenight:([A-Za-z0-9_-]+)")

// None where there are several, as in a message to everyone: whose it is cannot be told
private val PASS = Regex("&seat=([A-Za-z0-9-]+)")

/** This link to an invite with a [pass] to the seat of [player], which the page reads too. */
internal fun String.withPass(player: String, pass: String) = "$this&seat=$pass&name=${player.encodeURLParameter(spaceToPlus = true)}"

internal fun passIn(text: String): String? = PASS.findAll(text).map { it.groupValues[1] }.distinct().singleOrNull()

/** Where on the internet a table is reached, for as long as that [lasts]. */
data class Door(val host: String, val port: Int, val lasts: Duration = Duration.INFINITE)

/**
 * What gets a friend in at a table: where it is, the [secret] that both ends of a line to it prove they know, and whose it is, but not the
 * game, which the table may change. Its [code], whose secret `seal.js` reads too, is kept as it came when read, game and all from an older app.
 */
internal class Invite(val door: Door, val secret: ByteArray, val host: String, val code: String = encoded(door, secret, host)) {
    /** This invite as a friend is sent it, to open in a browser or paste in the app. A browser keeps what follows the # to itself. */
    val link: String get() = "http://${door.host}:${door.port}/#$code"

    companion object {
        fun newSecret() = randomBytes(SECRET_BYTES)

        fun read(text: String): Invite? = try {
            CODE.find(text)?.let { found -> read(found.value, Buffer().apply { write(WRITTEN.decode(found.groupValues[1])) }) }
        } catch (garbled: IOException) {
            null
        } catch (notBase64: IllegalArgumentException) {
            null
        }

        private fun read(code: String, from: Buffer): Invite? {
            if (from.readByte().toInt() != VERSION) return null

            val door = Door(from.readByteArray(4).joinToString(".") { "${it.toUByte()}" }, from.readUShort().toInt())
            val invite = Invite(door, from.readByteArray(SECRET_BYTES), from.readText().shown(), code)
            // The game, which only an older app names
            from.readText()

            return invite.takeIf { from.exhausted() }
        }
    }
}

private fun encoded(door: Door, secret: ByteArray, host: String): String {
    val bytes = Buffer().apply {
        writeByte(VERSION.toByte())
        door.host.split('.').forEach { writeUByte(it.toUByte()) }
        writeUShort(door.port.toUShort())
        write(secret)
        writeText(host)
        // What an older app shows as the game, which it would show as ? were it empty
        writeText("Game Night")
    }

    return "gamenight:" + WRITTEN.encode(bytes.readByteArray())
}

private val WRITTEN = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

// Each half of a pair by itself, as Java's writeUTF has it, which the first apps read this with
private fun Buffer.writeText(text: String) {
    val bytes = Buffer()

    for (char in text) {
        val code = char.code

        when {
            code in 1..0x7F -> bytes.writeByte(code.toByte())
            code <= 0x7FF -> listOf(0xC0 or (code shr 6), 0x80 or (code and 0x3F)).forEach { bytes.writeByte(it.toByte()) }
            else -> listOf(0xE0 or (code shr 12), 0x80 or (code shr 6 and 0x3F), 0x80 or (code and 0x3F)).forEach { bytes.writeByte(it.toByte()) }
        }
    }
    writeUShort(bytes.size.toUShort())
    write(bytes, bytes.size)
}

private fun Buffer.readText(): String {
    val bytes = Buffer().also { readTo(it, readUShort().toLong()) }
    fun more() = bytes.readByte().toInt().also { if (it and 0xC0 != 0x80) throw IOException("Not text") } and 0x3F

    return buildString {
        while (!bytes.exhausted()) {
            val first = bytes.readByte().toInt() and 0xFF

            append(
                when (first shr 4) {
                    in 0..7 -> first
                    12, 13 -> (first and 0x1F shl 6) or more()
                    14 -> (first and 0x0F shl 12) or (more() shl 6) or more()
                    else -> throw IOException("Not text")
                }.toChar(),
            )
        }
    }
}
