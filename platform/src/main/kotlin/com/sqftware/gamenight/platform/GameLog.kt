package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match

/** Every state a match has come to and what led to it, with all that is hidden in it, to find out later what went wrong. */
internal class GameLog {
    private class Entry(val version: Int, val cause: String, val state: Any?)

    private val entries = mutableListOf<Entry>()

    /** One for each state, up to the one the match is in as they are read. Each is written out only then. */
    val lines: Sequence<String> = Sequence { synchronized(entries) { entries.toList() }.iterator() }.map { "${it.version} ${it.cause}: ${it.state}" }

    fun add(cause: String, match: Match<*>) {
        synchronized(entries) { entries += Entry(match.version, cause, match.state) }
    }
}
