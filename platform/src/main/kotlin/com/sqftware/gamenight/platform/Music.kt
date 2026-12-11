package com.sqftware.gamenight.platform

/** Something quiet to play games to. */
interface Music {
    /** Plays until this is canceled, except while the device has something else to be listened to. */
    suspend fun play()
}
