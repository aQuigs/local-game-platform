package com.sqftware.gamenight.platform

import java.io.File
import java.io.FileOutputStream
import kotlin.time.Instant
import kotlinx.io.files.Path

internal actual val Path.changed: Instant get() = Instant.fromEpochMilliseconds(File("$this").lastModified())

internal actual fun Path.cutTo(length: Long) {
    runCatching { FileOutputStream("$this", true).use { it.channel.truncate(length) } }
}

internal actual fun Path.reachTheDisk() = FileOutputStream("$this", true).use { it.fd.sync() }
