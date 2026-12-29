package com.sqftware.gamenight.device

import android.annotation.SuppressLint
import android.content.Context
import android.util.TypedValue
import com.sqftware.gamenight.transport.lan.Media

private val TYPES = mapOf("webp" to "drawable", "svg" to "raw", "ttf" to "font", "ogg" to "raw")

/** From the app's own resources, or it would hold each of them twice. */
class DeviceMedia(private val context: Context) : Media {
    override fun read(file: String): ByteArray? {
        val id = context.resourceAt("${TYPES.getValue(file.substringAfter('.'))}/${file.substringBefore('.')}")

        // Drawings lie among the recordings, which are not to be had by the name of one
        return if (id == 0 || !pathOf(id).endsWith(".${file.substringAfter('.')}")) null else context.resources.openRawResource(id).use { it.readBytes() }
    }

    private fun pathOf(id: Int) = TypedValue().also { context.resources.getValue(id, it, true) }.string
}

/** The one that a page or a shared list knows by no more than its name, or 0. It goes by its whole name, as Android takes one that is a number for the file of that number. */
@SuppressLint("DiscouragedApi")
private fun Context.resourceAt(path: String) = resources.getIdentifier("$packageName:$path", null, null)

internal fun Context.recording(name: String) = resourceAt("raw/$name").also { check(it != 0) { "No recording $name" } }
