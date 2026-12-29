package com.sqftware.gamenight.transport.internet

import io.ktor.util.sha256
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.readByteArray
import io.ktor.utils.io.readLineStrict
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.readByteArray

private const val VERSION = "SSH-2.0-GameNight"

// Of RFC 4253, but for the last two, of RFC 5656
private const val DISCONNECT = 1
private const val IGNORE = 2
private const val UNIMPLEMENTED = 3
private const val DEBUG = 4
private const val KEYS_OFFERED = 20
private const val NEW_KEYS = 21
private const val AGREE = 30
private const val AGREED = 31

private const val AGREEMENT = "ecdh-sha2-nistp256"
private const val CIPHER = "aes256-gcm@openssh.com"
private const val SIGNATURES = "rsa-sha2-512,rsa-sha2-256,ecdsa-sha2-nistp256,ecdsa-sha2-nistp384,ecdsa-sha2-nistp521,ssh-ed25519"

private const val BLOCK = 16
private const val TAG = 16
private const val LEAST_PADDING = 4

/** More than any server may send at once, as its first words could be of anything. */
private const val MOST = 256 * 1024
private const val LONGEST_LINE = 255L
private const val MOST_LINES = 50

/** Something said over SSH: which [type] of message it is, and the [rest] of it. */
internal class Message(val type: Int, val rest: Buffer = Buffer()) {
    constructor(type: Int, write: Buffer.() -> Unit) : this(type, Buffer().apply(write))
}

/**
 * A line to an SSH server, sealed once both ends [greet]: RFC 4253, with the one way that each thing may be done here that every
 * server knows. Whose key the server has is not looked at, so this keeps out only who listens in, not who takes its place.
 */
internal class SshLine(private val from: ByteReadChannel, private val to: ByteWriteChannel) {
    /** Held for a whole message, and while new keys are agreed on, when nothing else may be said. */
    private val sending = Mutex()

    private var sealed: Keys? = null
    private var opened: Keys? = null

    private lateinit var server: String

    /** Of the first keys, which all later ones are made with too. */
    private var session: ByteArray? = null

    suspend fun greet() {
        to.writeFully("$VERSION\r\n".encodeToByteArray())
        to.flush()

        // It may say other things first
        server = (1..MOST_LINES).firstNotNullOfOrNull { from.readLineStrict(LONGEST_LINE)?.takeIf { it.startsWith("SSH-") } } ?: throw IOException("Not an SSH server")
        agree()
    }

    /** Ends by [cause] whatever is said or heard, even what waits for the other end to take more. */
    fun hangUp(cause: IOException) {
        from.cancel(cause)
        to.cancel(cause)
    }

    suspend fun send(message: Message) = sending.withLock { write(message.bytes()) }

    /** The next message that is not about the line itself. */
    suspend fun hear(): Message {
        while (true) {
            val bytes = read()
            if (bytes.first().toInt() == KEYS_OFFERED) agree(bytes) else return bytes.message()
        }
    }

    /** Agrees on keys, as the server [asked] for or at first. */
    private suspend fun agree(asked: ByteArray? = null) = sending.withLock {
        val mine = offer()
        write(mine)
        val theirs = asked ?: hear(KEYS_OFFERED)

        val agreement = newAgreement()
        write(Message(AGREE) { put(agreement.said) }.bytes())
        val (key, said) = hear(AGREED).message().rest.run { take() to take() }

        val secret = Buffer().apply { putNumber(agreement.secret(said)) }.readByteArray()
        val hash = sha256(Buffer().apply { listOf(VERSION.encodeToByteArray(), server.encodeToByteArray(), mine, theirs, key, agreement.said, said).forEach { put(it) } }.readByteArray() + secret)
        val first = session ?: hash.also { session = it }
        fun made(letter: Char) = sha256(secret + hash + letter.code.toByte() + first)

        write(Message(NEW_KEYS).bytes())
        sealed = Keys(made('C'), made('A'))
        hear(NEW_KEYS)
        opened = Keys(made('D'), made('B'))
    }

    private fun offer() = Message(KEYS_OFFERED) {
        write(randomBytes(16))
        // The same for each direction. The one after the ciphers goes unused, as the cipher sees to that too
        for (names in listOf(AGREEMENT, SIGNATURES, CIPHER, CIPHER, "hmac-sha2-256", "hmac-sha2-256", "none", "none", "", "")) put(names)
        writeByte(0)
        writeInt(0)
    }.bytes()

    private suspend fun hear(type: Int) = read().also { if (it.first().toInt() != type) throw IOException("Said ${it.first()} in place of $type") }

    // To its end once begun, as what follows half a message could not be read
    private suspend fun write(message: ByteArray) = withContext(NonCancellable) {
        val keys = sealed
        // The length counts for this only while it can be read
        val over = (message.size + 1 + if (keys == null) Int.SIZE_BYTES else 0) % BLOCK
        val padding = (BLOCK - over).let { if (it < LEAST_PADDING) it + BLOCK else it }
        val body = byteArrayOf(padding.toByte()) + message + randomBytes(padding)
        val length = Buffer().apply { writeInt(body.size) }.readByteArray()

        to.writeFully(length + if (keys == null) body else encrypted(keys.key, keys.nonce(), body, beside = length))
        to.flush()
    }

    private suspend fun read(): ByteArray {
        while (true) {
            val length = from.readByteArray(Int.SIZE_BYTES)
            val size = Buffer().apply { write(length) }.readInt()
            if (size !in 2..MOST) throw IOException("Said $size bytes at once")

            val body = opened?.let { decrypted(it.key, it.nonce(), from.readByteArray(size + TAG), beside = length) ?: throw IOException("Garbled") } ?: from.readByteArray(size)
            val end = size - body.first().toUByte().toInt()
            if (end < 2) throw IOException("Said nothing")
            val message = body.copyOfRange(1, end)

            when (message.first().toInt()) {
                IGNORE, UNIMPLEMENTED, DEBUG -> continue
                DISCONNECT -> throw IOException(message.message().rest.apply { readInt() }.take().decodeToString())
                else -> return message
            }
        }
    }
}

/** What seals one direction, or opens the other, from the [first] nonce on, which counts up. */
private class Keys(val key: ByteArray, first: ByteArray) {
    private val start = Buffer().apply { write(first) }
    private val fixed = start.readInt()
    private var next = start.readLong()

    fun nonce() = nonceOf(fixed, next++)
}

private fun Message.bytes() = byteArrayOf(type.toByte()) + rest.readByteArray()

private fun ByteArray.message() = Message(first().toInt() and 0xFF, Buffer().also { it.write(this, 1) })

/** The first [count] of [bytes], after how many those are. */
internal fun Buffer.put(bytes: ByteArray, count: Int = bytes.size) {
    writeInt(count)
    write(bytes, 0, count)
}

internal fun Buffer.put(text: String) = put(text.encodeToByteArray())

/** One above zero, as short as it can be without looking to be below. */
private fun Buffer.putNumber(number: ByteArray) {
    val short = number.copyOfRange(number.indexOfFirst { it != 0.toByte() }, number.size)

    put(if (short.first() < 0) byteArrayOf(0) + short else short)
}

internal fun Buffer.take(): ByteArray {
    val count = readInt()
    if (count !in 0..size) throw IOException("Cut short")

    return readByteArray(count)
}
