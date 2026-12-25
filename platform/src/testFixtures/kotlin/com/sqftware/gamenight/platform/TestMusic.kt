package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow

class TestMusic : Music {
    var playing: Mood? = null
        private set
    val isPlaying get() = playing != null

    var timesStarted = 0
        private set
    var volume = 0f
        private set

    override suspend fun play(mood: Mood, volume: Flow<Float>) {
        playing = mood
        timesStarted++
        try {
            volume.collect { this.volume = it }
            awaitCancellation()
        } finally {
            playing = null
        }
    }
}
