package com.sqftware.gamenight.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.value
import platform.zlib.Z_OK
import platform.zlib.compress
import platform.zlib.compressBound
import platform.zlib.uLongfVar
import platform.zlib.uncompress

@OptIn(ExperimentalForeignApi::class)
internal actual fun deflated(bytes: ByteArray): ByteArray = memScoped {
    val made = UByteArray(compressBound(bytes.size.toULong()).toInt())
    val size = alloc<uLongfVar>().apply { value = made.size.toULong() }
    check(compress(made.refTo(0), size.ptr, bytes.asUByteArray().refTo(0), bytes.size.toULong()) == Z_OK)

    made.asByteArray().copyOf(size.value.toInt())
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun inflated(bytes: ByteArray, atMost: Int): ByteArray = memScoped {
    val made = UByteArray(atMost)
    val size = alloc<uLongfVar>().apply { value = atMost.toULong() }
    check(uncompress(made.refTo(0), size.ptr, bytes.asUByteArray().refTo(0), bytes.size.toULong()) == Z_OK) { "It was never deflated, or comes to too much" }

    made.asByteArray().copyOf(size.value.toInt())
}
