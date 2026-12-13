package com.sqftware.gamenight.platform

/** Lines this device keeps between runs of the app, to which adding one takes no longer however many there are. */
interface Journal {
    /** All that were added whole, in order, since it was last cleared. */
    fun read(): List<String>

    fun add(line: String)

    fun clear()
}
