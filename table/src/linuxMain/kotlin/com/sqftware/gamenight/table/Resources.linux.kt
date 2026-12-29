package com.sqftware.gamenight.table

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.SEEK_END
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fseek
import platform.posix.ftell
import platform.posix.rewind

@OptIn(ExperimentalForeignApi::class)
actual fun fileAt(path: String): ByteArray? {
    val file = fopen(path, "rb") ?: return null

    try {
        fseek(file, 0, SEEK_END)
        val bytes = ByteArray(ftell(file).toInt())
        rewind(file)
        if (bytes.isNotEmpty()) bytes.usePinned { fread(it.addressOf(0), 1.convert(), bytes.size.convert(), file) }

        return bytes
    } finally {
        fclose(file)
    }
}
