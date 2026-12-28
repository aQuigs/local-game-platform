package com.sqftware.gamenight.platform

import java.util.zip.DeflaterInputStream
import java.util.zip.InflaterInputStream

internal actual fun deflated(bytes: ByteArray): ByteArray = DeflaterInputStream(bytes.inputStream()).use { it.readBytes() }

internal actual fun inflated(bytes: ByteArray, atMost: Int): ByteArray =
    InflaterInputStream(bytes.inputStream()).use { it.readNBytes(atMost + 1) }.also { check(it.size <= atMost) { "It comes to too much" } }
