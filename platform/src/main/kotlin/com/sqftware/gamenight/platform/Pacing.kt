package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.withTimeoutOrNull

/** How long a view that was slow to come is still waited for, and how much longer than the quickest that is at most. */
private val LATELY = 10.seconds
private val MOST_HELD = 500.milliseconds

/** How much quicker than the host made them views are shown, while those held catch up once the line is quicker again: too little for what moves to be seen to hurry. */
private const val EASING = 0.06

/**
 * How long to hold, over one line, each view that the host says when it made, for them to be seen at the pace they were made however
 * unevenly the line brings them, as the page's `pacing.js` works out too: each as long after it was made as any lately took to come, but no
 * more than [MOST_HELD] longer than the quickest. One that took longer is shown as it comes, and those after it as late, which is made up a
 * little at a time. A race holds up nothing, nor is held up.
 */
class Pacing(clock: TimeSource) {
    private val start = clock.markNow()

    // When each view came lately, and how long after it was made, as far as the two clocks tell
    private val lately = ArrayDeque<Pair<Duration, Duration>>()
    private var behind = -Duration.INFINITE
    private var lastCame = Duration.ZERO
    // When the view before was made, and shown
    private var lastMade: Duration? = null
    private var lastShown = Duration.ZERO
    // How many races have come over the line, as it brings them
    private val races = MutableStateFlow(0)

    /**
     * How long from now to hold a view that the host [made] so many milliseconds into its own time, and that [came] here then. One that its
     * seat [canAct] on is held no longer than that, and only to as long after the one before was shown, or after it came if sooner, as it
     * was made after that one, for its seat not to play later for it. One the host does not say when it made is shown as it comes, and so
     * is the next one its seat can act on.
     */
    fun wait(made: Long?, came: TimeMark, canAct: Boolean): Duration {
        if (made == null) {
            lastMade = null
            return Duration.ZERO
        }

        val now = start.elapsedNow()
        val cameAt = now - came.elapsedNow()
        val at = made.milliseconds
        lately += cameAt to cameAt - at
        while (cameAt - lately.first().first > LATELY) lately.removeFirst()

        behind = minOf(maxOf(lately.maxOf { it.second }, behind - (cameAt - lastCame) * EASING), lately.minOf { it.second } + MOST_HELD)
        lastCame = cameAt

        val due = if (canAct) minOf(minOf(lastShown, cameAt) + at - (lastMade ?: at), at + behind) else at + behind
        lastMade = at
        lastShown = maxOf(due, now)
        return due - now
    }

    /** Counts a view as the line brings it, answering how many races came before it. */
    fun came(isRace: Boolean): Int = races.getAndUpdate { if (isRace) it + 1 else it }

    /** Holds a view as [wait] says, but no longer than until a race comes after the [racesBefore] it. */
    suspend fun hold(made: Long?, came: TimeMark, canAct: Boolean, racesBefore: Int) {
        withTimeoutOrNull(wait(made, came, canAct)) { races.first { it > racesBefore } }
    }
}
