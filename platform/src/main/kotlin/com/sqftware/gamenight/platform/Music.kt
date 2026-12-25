package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow

/** What music there is to play games to. */
enum class Mood { CALM, INTENSE }

/** Something to play games to. */
interface Music {
    /** Plays music of this [mood] until this is canceled, except while the device has something else to be listened to, as loud as [volume] has it, up to 1. */
    suspend fun play(mood: Mood, volume: Flow<Float>)
}
