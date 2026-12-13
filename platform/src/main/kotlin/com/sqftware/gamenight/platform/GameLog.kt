package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match

/**
 * Every state a match has come to since it was [dealt] and what led to it, with all that is hidden in it, to find out later what went
 * wrong. Each that comes while it is played is for someone to [keep] too.
 */
internal class GameLog(dealt: Match<*>, private val keep: (Step, Match<*>) -> Unit = { _, _ -> }) {
    private class Entry(val version: Int, val cause: Any, val state: Any?)

    private val entries = mutableListOf(Entry(dealt.version, "Dealt", dealt.state))

    /** One for each state, up to the one the match is in as they are read. Each is written out only then. */
    val lines: Sequence<String> = Sequence { synchronized(entries) { entries.toList() }.iterator() }.map { "${it.version} ${it.cause}: ${it.state}" }

    fun add(step: Step, match: Match<*>) {
        note(step, match)
        keep(step, match)
    }

    /** As [add], for what is already kept. */
    fun note(step: Step, match: Match<*>) = synchronized(entries) { entries += Entry(match.version, step, match.state) }
}
