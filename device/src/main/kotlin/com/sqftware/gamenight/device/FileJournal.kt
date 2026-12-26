package com.sqftware.gamenight.device

import com.sqftware.gamenight.platform.Journal
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** The folder beside the journals for those being written. */
internal const val UNFINISHED = "unfinished"

/** Kept in [file], where a line is safe from the app being killed as soon as it is added. */
class FileJournal(private val file: File) : Journal {
    override fun read(): List<String> {
        val lines = if (file.exists()) file.readText().split("\n") else return emptyList()

        // Or the next line would be added to one that was cut off
        if (lines.last().isNotEmpty()) replace(lines.dropLast(1))

        return lines.dropLast(1)
    }

    override fun add(line: String): Boolean {
        val length = file.length()

        return try {
            file.appendText("$line\n")
            true
        } catch (full: IOException) {
            // Nor any part of it, which the next would be added to
            runCatching { FileOutputStream(file, true).use { it.channel.truncate(length) } }
            false
        }
    }

    override fun replace(lines: List<String>): Boolean = try {
        // In a folder of its own, for no file that was cut off to be taken for a journal
        val whole = file.resolveSibling("$UNFINISHED/${file.name}").also { it.parentFile?.mkdirs() }

        FileOutputStream(whole).use {
            it.write(lines.joinToString("") { line -> "$line\n" }.toByteArray())
            it.fd.sync()
        }
        Files.move(whole.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        true
    } catch (full: IOException) {
        false
    }

    override fun clear() {
        file.delete()
    }
}
