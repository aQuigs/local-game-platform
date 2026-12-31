package com.sqftware.gamenight.platform

import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** Keep what they are given only as long as the test. */
class TestJournals : Journals {
    val lines = mutableMapOf<String, MutableList<String>>()

    override val addedTo = mutableMapOf<String, Instant>()

    fun copy() = TestJournals().also {
        lines.mapValuesTo(it.lines) { (_, lines) -> lines.toMutableList() }
        it.addedTo += addedTo
    }

    override fun get(name: String) = object : Journal {
        override fun read() = lines[name].orEmpty().toList()

        override fun add(line: String): Boolean {
            lines.getOrPut(name, ::mutableListOf) += line
            // A millisecond apart at least, however fast the test is
            addedTo[name] = addedTo.values.maxOrNull()?.plus(1.milliseconds)?.coerceAtLeast(Clock.System.now()) ?: Clock.System.now()

            return true
        }

        override fun replace(lines: List<String>): Boolean {
            clear()
            lines.forEach { add(it) }

            return true
        }

        override fun clear() {
            lines -= name
            addedTo -= name
        }
    }
}
