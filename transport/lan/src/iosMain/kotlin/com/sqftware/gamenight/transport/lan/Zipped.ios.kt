package com.sqftware.gamenight.transport.lan

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import platform.zlib.Z_DEFAULT_COMPRESSION
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.deflate
import platform.zlib.deflateBound
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2
import platform.zlib.z_stream

// What zlib takes for as large a window as there is, around which it is to write as gzip does
private const val GZIP = 15 + 16
private const val USUAL_MEMORY = 8

@OptIn(ExperimentalForeignApi::class)
internal actual fun ByteArray.zipped(): ByteArray = memScoped {
    val stream = alloc<z_stream> {
        zalloc = null
        zfree = null
        opaque = null
    }
    check(deflateInit2(stream.ptr, Z_DEFAULT_COMPRESSION, Z_DEFLATED, GZIP, USUAL_MEMORY, Z_DEFAULT_STRATEGY) == Z_OK)
    val made = UByteArray(deflateBound(stream.ptr, size.toULong()).toInt())

    asUByteArray().usePinned { from ->
        made.usePinned { to ->
            stream.next_in = from.addressOf(0)
            stream.avail_in = size.toUInt()
            stream.next_out = to.addressOf(0)
            stream.avail_out = made.size.toUInt()
            check(deflate(stream.ptr, Z_FINISH) == Z_STREAM_END)
        }
    }
    deflateEnd(stream.ptr)

    made.asByteArray().copyOf(stream.total_out.toInt())
}
