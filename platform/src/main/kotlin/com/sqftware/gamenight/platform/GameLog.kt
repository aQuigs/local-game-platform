package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match

private const val MOST_STATES = 30

// Of the changes, and of the states: Android copies about a million at once
private const val MOST_WRITTEN = 100_000

/**
 * How a match [dealt] like this has gone, with all that is hidden in it, to find out later what went wrong. Only the latest states are
 * kept: playing every change again from the deal gives the others.
 */
internal class GameLog(private val dealt: Match<*>) {
    private val changes = StringBuilder()
    private val states = ArrayDeque<Pair<Int, Any?>>()

    @Synchronized
    fun add(cause: String, match: Match<*>) {
        changes.append("${match.version} $cause\n")
        states += match.version to match.state
        if (states.size > MOST_STATES) states.removeFirst()
    }

    @Synchronized
    fun written(): String {
        val latest = states.joinToString("\n") { (version, state) -> "$version: $state" }

        return "0: ${dealt.state}\n\n${changes.takeLast(MOST_WRITTEN)}\n${latest.takeLast(MOST_WRITTEN)}"
    }
}
