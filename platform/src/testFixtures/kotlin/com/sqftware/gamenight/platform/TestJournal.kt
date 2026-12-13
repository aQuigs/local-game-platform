package com.sqftware.gamenight.platform

/** Keeps what it is given only as long as the test. */
class TestJournal : Journal {
    val lines = mutableListOf<String>()

    override fun read() = lines.toList()

    override fun add(line: String) {
        lines += line
    }

    override fun clear() = lines.clear()
}
