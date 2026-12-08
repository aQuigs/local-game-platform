package com.sqftware.gamenight.platform

/** Newer versions of the app, from wherever this device gets its apps. */
interface Updates {
    /** Whether there is one to get, as far as can be told. */
    suspend fun isAvailable(): Boolean

    /** Takes the player to where they can get it. */
    fun open()
}
