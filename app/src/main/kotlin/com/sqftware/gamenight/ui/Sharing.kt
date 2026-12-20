package com.sqftware.gamenight.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.sqftware.gamenight.R
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The version of the app that is installed, which is the one that runs: Android restarts an app that it updates. */
val Context.appVersion: String get() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

fun Context.share(text: String) = send(Intent().putExtra(Intent.EXTRA_TEXT, text))

/** As a text file called [name], for what is too long to send as a message. */
suspend fun Context.share(name: String, lines: Sequence<String>) {
    val file = try {
        withContext(Dispatchers.IO) {
            // The folder that shared_files.xml opens to others
            File(cacheDir, "shared").apply { mkdirs() }.resolve(name).also { file -> file.bufferedWriter().use { lines.forEach(it::appendLine) } }
        }
    } catch (_: IOException) {
        // As on a phone that is full, where it must not end the game
        return Toast.makeText(this, R.string.share_failed, Toast.LENGTH_LONG).show()
    }

    send(Intent().putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(this, "$packageName.shared", file)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

private fun Context.send(what: Intent) = startActivity(Intent.createChooser(what.setAction(Intent.ACTION_SEND).setType("text/plain"), null))
