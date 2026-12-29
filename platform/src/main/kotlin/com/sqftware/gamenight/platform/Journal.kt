package com.sqftware.gamenight.platform

import kotlin.time.Instant

/** Lines this device keeps between runs of the app, to which adding one takes no longer however many there are. */
interface Journal {
    /** All that were added whole, in order, since it was last cleared. */
    fun read(): List<String>

    /** Answers whether it did, as it cannot on a full device. */
    fun add(line: String): Boolean

    fun clear()

    /** Puts [lines] in place of all there were, whole or not at all, and answers whether it did. */
    fun replace(lines: List<String>): Boolean
}

/** The journals this device keeps, each called by a name of its own. */
interface Journals {
    /** When each that has anything in it was last added to, by its name. */
    val addedTo: Map<String, Instant>

    operator fun get(name: String): Journal
}
