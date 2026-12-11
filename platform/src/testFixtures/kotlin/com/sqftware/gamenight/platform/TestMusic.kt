package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation

class TestMusic : Music {
    var isPlaying = false
        private set

    override suspend fun play() {
        isPlaying = true
        try {
            awaitCancellation()
        } finally {
            isPlaying = false
        }
    }
}
