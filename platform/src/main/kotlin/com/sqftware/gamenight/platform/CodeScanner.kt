package com.sqftware.gamenight.platform

/** Reads the code on another screen, as a host's lobby shows one. */
interface CodeScanner {
    /** What the code says, or null where the player gave up or this device cannot scan. */
    suspend fun scan(): String?
}
