package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.table.fileAt
import com.sqftware.gamenight.transport.lan.Media

private val FOLDERS = mapOf("webp" to "drawable-nodpi", "svg" to "raw", "ttf" to "font", "ogg" to "raw")

/** From the app's own files, or it would hold each of them twice. */
object AppMedia : Media {
    override fun read(file: String): ByteArray? = fileAt("res/${FOLDERS.getValue(file.substringAfter('.'))}/$file")
}
