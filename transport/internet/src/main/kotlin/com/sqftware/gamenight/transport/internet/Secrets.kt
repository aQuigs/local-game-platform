package com.sqftware.gamenight.transport.internet

import kotlinx.io.Buffer
import kotlinx.io.readByteArray

/** So many bytes that nobody can guess. */
internal expect fun randomBytes(count: Int): ByteArray

/** HMAC with SHA-256, which only who has the [key] can make. */
internal expect fun signature(key: ByteArray, bytes: ByteArray): ByteArray

/** AES-GCM, with what shows that it was not changed at the end, nor was what goes [beside] it unsealed. No [key] may ever have the same [nonce] twice. */
internal expect fun encrypted(key: ByteArray, nonce: ByteArray, bytes: ByteArray, beside: ByteArray = ByteArray(0)): ByteArray

/** What was [encrypted], or null if that was not with this [key], or was changed since. */
internal expect fun decrypted(key: ByteArray, nonce: ByteArray, bytes: ByteArray, beside: ByteArray = ByteArray(0)): ByteArray?

/** What no two messages under one key may share: [fixed] for a whole line, and the [number] of the message. */
internal fun nonceOf(fixed: Int, number: Long): ByteArray = Buffer().apply {
    writeInt(fixed)
    writeLong(number)
}.readByteArray()

/** One end's part in agreeing on a secret over a line that anyone may read, by ECDH on the curve P-256. */
internal interface Agreement {
    /** What the other end is told: a point on the curve, not compressed. */
    val said: ByteArray

    /** The secret, once the [other] end has said its own. */
    fun secret(other: ByteArray): ByteArray
}

internal expect fun newAgreement(): Agreement
