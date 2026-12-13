package com.sqftware.gamenight.device

import com.sqftware.gamenight.platform.Journal
import java.io.File
import java.io.IOException

/** Kept in [file], where a line is safe from the app being killed as soon as it is added. */
class FileJournal(private val file: File) : Journal {
    override fun read(): List<String> {
        val lines = if (file.exists()) file.readText().split("\n") else return emptyList()

        // Or the next line would be added to one that was cut off
        if (lines.last().isNotEmpty()) file.writeText(lines.dropLast(1).joinToString("") { "$it\n" })

        return lines.dropLast(1)
    }

    override fun add(line: String) {
        try {
            file.appendText("$line\n")
        } catch (full: IOException) {
            // What is being written down goes on without it
        }
    }

    override fun clear() {
        file.delete()
    }
}
