package com.sqftware.gamenight.device

import com.sqftware.gamenight.platform.Journals
import java.io.File
import kotlin.time.Instant

/** Each kept in a file of its own in [folder]. */
class JournalFolder(private val folder: File) : Journals {
    init {
        folder.mkdirs()
    }

    override val addedTo get() = folder.listFiles().orEmpty().filter { it.isFile }.associate { it.name to Instant.fromEpochMilliseconds(it.lastModified()) }

    override fun get(name: String) = FileJournal(folder.resolve(name))
}
