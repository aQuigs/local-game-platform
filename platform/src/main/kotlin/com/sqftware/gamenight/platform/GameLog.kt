package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match
import kotlin.time.Duration

/**
 * Every state a match has come to since it was [dealt] and what led to it, with all that is hidden in it, to find out later what went
 * wrong. Each that comes while it is played is for someone to [keep] too.
 */
internal class GameLog(dealt: Match<*>, private val keep: (Step, Match<*>, after: Duration) -> Unit = { _, _, _ -> }) {
    private class Entry(val version: Int, val cause: Any, val state: Any?, val after: Duration = Duration.ZERO)

    private val entries = mutableListOf(Entry(dealt.version, "Dealt", dealt.state))

    /** How long each version but the last was the latest, leaving out any time that the game was cut short for. */
    val lasted: List<Duration> get() = synchronized(entries) { entries.drop(1).map { it.after } }

    /** One for each state, up to the one the match is in as they are read. Each is written out only then. */
    val lines: Sequence<String> = Sequence { synchronized(entries) { entries.toList() }.iterator() }.map { "${it.version} ${it.cause}: ${it.state}" }

    /** The [match] that a [step] led to so long [after] the one before. */
    fun add(step: Step, match: Match<*>, after: Duration) {
        note(step, match, after)
        keep(step, match, after)
    }

    /** As [add], for what is already kept. */
    fun note(step: Step, match: Match<*>, after: Duration) = synchronized(entries) { entries += Entry(match.version, step, match.state, after) }
}
