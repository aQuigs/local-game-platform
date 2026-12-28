package com.sqftware.gamenight.table

/** The file at [path] that comes with the app, or null where there is none. */
expect fun fileAt(path: String): ByteArray?

/** The file at [path] that comes with the app. */
fun resource(path: String): ByteArray = checkNotNull(fileAt(path)) { "$path is not in the app" }

internal fun ByteArray.lines(): List<String> = decodeToString().removeSuffix("\n").lines()
