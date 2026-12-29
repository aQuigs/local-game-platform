package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Match
import kotlin.time.Duration
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/** How many points are drawn before they are kept without another state, for a game cut short to have lost no more than about a second of them. */
private const val MANY = 30

/**
 * Every state a match has come to since it was [dealt] and what led to it, with all that is hidden in it, to find out later what went
 * wrong. Each that comes while it is played is for someone to [keep] too, with what was drawn on each sketch since that was last kept, as is
 * what was [drawn][keepDrawn] meanwhile once it is much, since a game may go on for long without another state.
 */
internal class GameLog(
    dealt: Match<*>,
    private val keepDrawn: (drew: Map<Int, List<Int>>) -> Unit = {},
    private val keep: (Step, Match<*>, after: Duration, drew: Map<Int, List<Int>>) -> Unit = { _, _, _, _ -> },
) {
    private class Entry(val version: Int, val cause: Any, val state: Any?, val after: Duration = Duration.ZERO)

    private val lock = SynchronizedObject()
    private val entries = mutableListOf(Entry(dealt.version, "Dealt", dealt.state))

    /** What was drawn that is kept. */
    var drawn: Map<Int, Drawing> = emptyMap()
        private set

    /** How long each version but the last was the latest, leaving out any time that the game was cut short for. */
    val lasted: List<Duration> get() = synchronized(lock) { entries.drop(1).map { it.after } }

    /** One for each state, up to the one the match is in as they are read. Each is written out only then. */
    val lines: Sequence<String> = Sequence { synchronized(lock) { entries.toList() }.iterator() }.map { "${it.version} ${it.cause}: ${it.state}" }

    /** The [match] that a [step] led to so long [after] the one before, with all that is [drawn] by then. */
    fun add(step: Step, match: Match<*>, after: Duration, drawn: Map<Int, Drawing>) {
        val drew = since(drawn)

        note(step, match, after, drew)
        keep(step, match, after, drew)
    }

    /** As [add], for what is already kept. */
    fun note(step: Step, match: Match<*>, after: Duration, drew: Map<Int, List<Int>>) = synchronized(lock) {
        entries += Entry(match.version, step, match.state, after)
        note(drew)
    }

    /** Keeps what is [drawn] by now, once that is much more than what was kept. */
    fun keep(drawn: Map<Int, Drawing>) {
        val drew = since(drawn)

        if (drew.values.sumOf { it.size } >= MANY) {
            note(drew)
            keepDrawn(drew)
        }
    }

    /** As [keep], for what is already kept. */
    fun note(drew: Map<Int, List<Int>>) {
        drawn += drew.mapValues { (sketch, more) -> (drawn[sketch] ?: Drawing()) + more }
    }

    private fun since(drawn: Map<Int, Drawing>) = drawn.mapValues { (sketch, drawing) -> drawing.done.drop(this.drawn[sketch]?.size ?: 0) }.filterValues { it.isNotEmpty() }
}
