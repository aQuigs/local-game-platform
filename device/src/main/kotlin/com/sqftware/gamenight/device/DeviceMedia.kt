package com.sqftware.gamenight.device

import android.annotation.SuppressLint
import android.content.Context
import com.sqftware.gamenight.transport.lan.Media

private val TYPES = mapOf("webp" to "drawable", "ttf" to "font", "ogg" to "raw")

/** From the app's own resources, or it would hold each of them twice. */
class DeviceMedia(private val context: Context) : Media {
    // By name, since that is all a page knows them by
    @SuppressLint("DiscouragedApi")
    override fun read(file: String): ByteArray {
        val id = context.resources.getIdentifier(file.substringBefore('.'), TYPES.getValue(file.substringAfter('.')), context.packageName)

        return context.resources.openRawResource(id).use { it.readBytes() }
    }
}
