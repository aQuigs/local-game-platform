package com.sqftware.gamenight.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The version of the app that is installed, which is the one that runs: Android restarts an app that it updates. */
val Context.appVersion: String get() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

fun Context.share(text: String) = send(Intent().putExtra(Intent.EXTRA_TEXT, text))

/** As a text file called [name], for what is too long to send as a message. */
suspend fun Context.share(name: String, lines: Sequence<String>) {
    val file = withContext(Dispatchers.IO) {
        // The folder that shared_files.xml opens to others
        File(cacheDir, "shared").apply { mkdirs() }.resolve(name).also { file -> file.bufferedWriter().use { lines.forEach(it::appendLine) } }
    }

    send(Intent().putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(this, "$packageName.shared", file)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}

private fun Context.send(what: Intent) = startActivity(Intent.createChooser(what.setAction(Intent.ACTION_SEND).setType("text/plain"), null))
