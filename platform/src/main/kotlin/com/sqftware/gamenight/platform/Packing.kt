package com.sqftware.gamenight.platform

import java.util.Base64
import java.util.zip.DeflaterInputStream
import java.util.zip.InflaterInputStream

// Several times the longest that any game comes to
private const val MOST_UNPACKED = 2 * 1024 * 1024

/** [text] deflated and in base64: a small part of its size where it says much the same again and again, as the tables that balls roll over. */
internal fun packed(text: String): String = Base64.getEncoder().encodeToString(DeflaterInputStream(text.byteInputStream()).use { it.readBytes() })

/** What was [packed] by another device, or null where it was not, or comes to more than a game would. */
internal fun unpacked(packed: String): String? = runCatching {
    InflaterInputStream(Base64.getDecoder().decode(packed).inputStream()).use { it.readNBytes(MOST_UNPACKED + 1) }.takeIf { it.size <= MOST_UNPACKED }?.decodeToString()
}.getOrNull()
