package com.sqftware.gamenight.platform

import kotlin.io.encoding.Base64

// Over twice the longest that any game comes to
private const val MOST_UNPACKED = 2 * 1024 * 1024

/** [text] deflated and in base64: a small part of its size where it says much the same again and again, as the tables that balls roll over. */
internal fun packed(text: String): String = Base64.encode(deflated(text.encodeToByteArray()))

/** What was [packed] by another device, or null where it was not, or comes to more than a game would. */
internal fun unpacked(packed: String): String? = runCatching { inflated(Base64.decode(packed), MOST_UNPACKED).decodeToString() }.getOrNull()

/** [bytes] as zlib makes them smaller. */
internal expect fun deflated(bytes: ByteArray): ByteArray

/** What was [deflated]. Fails where it never was, or comes to more than so many bytes. */
internal expect fun inflated(bytes: ByteArray, atMost: Int): ByteArray
