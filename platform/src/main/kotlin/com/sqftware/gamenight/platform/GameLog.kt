package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Match
import kotlin.time.Duration

/**
 * Every state a match has come to since it was [dealt] and what led to it, with all that is hidden in it, to find out later what went
 * wrong. Each that comes while it is played is for someone to [keep] too, with what was drawn on each sketch since the one before.
 */
internal class GameLog(dealt: Match<*>, private val keep: (Step, Match<*>, after: Duration, drew: Map<Int, List<Int>>) -> Unit = { _, _, _, _ -> }) {
    private class Entry(val version: Int, val cause: Any, val state: Any?, val after: Duration = Duration.ZERO)

    private val entries = mutableListOf(Entry(dealt.version, "Dealt", dealt.state))

    /** What was drawn up to the last state. */
    var drawn: Map<Int, Drawing> = emptyMap()
        private set

    /** How long each version but the last was the latest, leaving out any time that the game was cut short for. */
    val lasted: List<Duration> get() = synchronized(entries) { entries.drop(1).map { it.after } }

    /** One for each state, up to the one the match is in as they are read. Each is written out only then. */
    val lines: Sequence<String> = Sequence { synchronized(entries) { entries.toList() }.iterator() }.map { "${it.version} ${it.cause}: ${it.state}" }

    /** The [match] that a [step] led to so long [after] the one before, with all that is [drawn] by then. */
    fun add(step: Step, match: Match<*>, after: Duration, drawn: Map<Int, Drawing>) {
        val drew = drawn.mapValues { (sketch, drawing) -> drawing.done.drop(this.drawn[sketch]?.size ?: 0) }.filterValues { it.isNotEmpty() }

        note(step, match, after, drew)
        keep(step, match, after, drew)
    }

    /** As [add], for what is already kept. */
    fun note(step: Step, match: Match<*>, after: Duration, drew: Map<Int, List<Int>>) = synchronized(entries) {
        entries += Entry(match.version, step, match.state, after)
        drawn += drew.mapValues { (sketch, more) -> (drawn[sketch] ?: Drawing()) + more }
    }
}
