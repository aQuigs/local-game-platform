package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow

class TestMusic : Music {
    var isPlaying = false
        private set

    var timesStarted = 0
        private set
    var volume = 0f
        private set

    override suspend fun play(volume: Flow<Float>) {
        isPlaying = true
        timesStarted++
        try {
            volume.collect { this.volume = it }
            awaitCancellation()
        } finally {
            isPlaying = false
        }
    }
}
