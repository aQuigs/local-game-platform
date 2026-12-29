package com.sqftware.gamenight.platform

import kotlin.time.Instant
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.io.IOException
import kotlinx.io.files.Path
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.timeIntervalSince1970
import platform.posix.F_FULLFSYNC
import platform.posix.O_RDWR
import platform.posix.close
import platform.posix.fcntl
import platform.posix.open
import platform.posix.truncate

@OptIn(ExperimentalForeignApi::class)
internal actual val Path.changed: Instant get() {
    val date = NSFileManager.defaultManager.attributesOfItemAtPath("$this", null)?.get(NSFileModificationDate) as? NSDate

    return Instant.fromEpochMilliseconds(((date?.timeIntervalSince1970 ?: 0.0) * 1000).toLong())
}

internal actual fun Path.cutTo(length: Long) {
    truncate("$this", length)
}

internal actual fun Path.reachTheDisk() {
    val opened = open("$this", O_RDWR)

    if (opened < 0) throw IOException("$this cannot be opened")
    val isThere = fcntl(opened, F_FULLFSYNC) != -1
    close(opened)
    if (!isThere) throw IOException("$this did not reach the disk")
}
