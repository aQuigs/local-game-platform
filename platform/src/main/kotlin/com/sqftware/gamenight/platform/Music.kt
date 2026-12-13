package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow

/** Something quiet to play games to. */
interface Music {
    /** Plays until this is canceled, except while the device has something else to be listened to, as loud as [volume] has it, up to 1. */
    suspend fun play(volume: Flow<Float>)
}
