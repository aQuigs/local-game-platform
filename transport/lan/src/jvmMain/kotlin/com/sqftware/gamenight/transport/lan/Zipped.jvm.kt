package com.sqftware.gamenight.transport.lan

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

internal actual fun ByteArray.zipped(): ByteArray = ByteArrayOutputStream().also { zipped -> GZIPOutputStream(zipped).use { it.write(this) } }.toByteArray()
