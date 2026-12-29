package com.sqftware.gamenight.platform

import kotlin.time.Instant
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString

/** The folder beside the journals for those being written. */
private const val UNFINISHED = "unfinished"

/** Each kept in a file of its own in [folder]. */
class JournalFolder(private val folder: Path) : Journals {
    override val addedTo: Map<String, Instant>
        get() = if (SystemFileSystem.exists(folder)) SystemFileSystem.list(folder).filter { it.name != UNFINISHED }.associate { it.name to it.changed } else emptyMap()

    override fun get(name: String): Journal = FileJournal(folder, name)
}

/** Kept in a file called [name], where a line is safe from the app being killed as soon as it is added. */
private class FileJournal(private val folder: Path, private val name: String) : Journal {
    private val file = Path(folder, name)

    override fun read(): List<String> {
        val lines = if (SystemFileSystem.exists(file)) SystemFileSystem.source(file).buffered().use { it.readString() }.split("\n") else return emptyList()

        // Or the next line would be added to one that was cut off
        if (lines.last().isNotEmpty()) replace(lines.dropLast(1))

        return lines.dropLast(1)
    }

    override fun add(line: String): Boolean {
        val length = SystemFileSystem.metadataOrNull(file)?.size ?: 0

        return try {
            SystemFileSystem.createDirectories(folder)
            write(file, listOf(line), append = true)
            true
        } catch (full: IOException) {
            // Nor any part of it, which the next would be added to
            file.cutTo(length)
            false
        }
    }

    override fun replace(lines: List<String>): Boolean = try {
        // In a folder of its own, for no file that was cut off to be taken for a journal
        val whole = Path(folder, UNFINISHED, name)

        SystemFileSystem.createDirectories(whole.parent!!)
        write(whole, lines, append = false)
        // Or a phone that went off just then could have the new file by its name, and nothing in it
        whole.reachTheDisk()
        SystemFileSystem.atomicMove(whole, file)
        true
    } catch (full: IOException) {
        false
    }

    private fun write(file: Path, lines: List<String>, append: Boolean) = SystemFileSystem.sink(file, append).buffered().use { sink ->
        for (line in lines) sink.writeString("$line\n")
        // Closed without it, an iPhone would not say that it was full
        sink.flush()
    }

    override fun clear() {
        // One that cannot be deleted is no reason to stop
        runCatching { SystemFileSystem.delete(file, mustExist = false) }
    }
}

/** When it was last written to. */
internal expect val Path.changed: Instant

/** Leaves no more of it than so many bytes, where that can be done at all. */
internal expect fun Path.cutTo(length: Long)

/** Has all of it on the disk, not only in memory on its way there. */
internal expect fun Path.reachTheDisk()
