package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/** When each version of a table first came up on this device, by its [clock], on whatever threads it comes and is asked for. */
internal class FirstShown(private val clock: TimeSource) {
    private val lock = SynchronizedObject()

    // In the order of the versions, each with when it came up
    private val shown = mutableListOf<Pair<Int, TimeMark>>()

    fun shows(version: Int) = synchronized(lock) {
        val at = placeOf(version)

        if (at < 0) shown.add(-at - 1, version to clock.markNow())
    }

    /** As if each had come up so much later, but none after now. */
    fun stoodStillFor(held: Duration) = retimed { if (it.elapsedNow() > held) it + held else clock.markNow() }

    /** As if all came up now, with whatever came before them. */
    fun afresh() {
        shows(0)
        retimed { clock.markNow() }
    }

    fun clear() = synchronized(lock) { shown.clear() }

    /**
     * A version this device was never shown, since another soon followed it, was as good as shown with the next. Null for one
     * that came up while this device was away, where the host is too old to have it timed from then.
     */
    fun shownFor(version: Int): Duration? = synchronized(lock) {
        val first = shown.firstOrNull()?.first
        val at = placeOf(version).let { if (it < 0) -it - 1 else it }

        if (first == null || first > 0 && version <= first) null else shown.getOrNull(at)?.second?.elapsedNow() ?: Duration.ZERO
    }

    private fun placeOf(version: Int) = shown.binarySearchBy(version) { it.first }

    private fun retimed(time: (TimeMark) -> TimeMark) = synchronized(lock) { for ((at, each) in shown.withIndex()) shown[at] = each.copy(second = time(each.second)) }
}
