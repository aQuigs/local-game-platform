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
    private val versions = mutableListOf<Int>()
    private val marks = mutableListOf<TimeMark>()

    fun shows(version: Int) = synchronized(lock) {
        val at = versions.binarySearch(version)

        if (at < 0) {
            versions.add(-at - 1, version)
            marks.add(-at - 1, clock.markNow())
        }
    }

    /** As if each had come up so much later, but none after now. */
    fun stoodStillFor(held: Duration) = retimed { if (it.elapsedNow() > held) it + held else clock.markNow() }

    /** As if all came up now, with whatever came before them. */
    fun afresh() {
        shows(0)
        retimed { clock.markNow() }
    }

    fun clear() = synchronized(lock) {
        versions.clear()
        marks.clear()
    }

    /**
     * A version this device was never shown, since another soon followed it, was as good as shown with the next. Null for one
     * that came up while this device was away, where the host is too old to have it timed from then.
     */
    fun shownFor(version: Int): Duration? = synchronized(lock) {
        val first = versions.firstOrNull()
        val at = versions.binarySearch(version).let { if (it < 0) -it - 1 else it }

        if (first == null || first > 0 && version <= first) null else marks.getOrNull(at)?.elapsedNow() ?: Duration.ZERO
    }

    private fun retimed(time: (TimeMark) -> TimeMark) = synchronized(lock) { for (at in marks.indices) marks[at] = time(marks[at]) }
}
