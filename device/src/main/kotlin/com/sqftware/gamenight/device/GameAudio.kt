package com.sqftware.gamenight.device

import android.media.AudioAttributes

/** Has all that the app plays known to the device for a game's, which is how [DeviceMusic] tells it from what others play. */
internal fun gameAudio(contentType: Int): AudioAttributes =
    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(contentType).build()
