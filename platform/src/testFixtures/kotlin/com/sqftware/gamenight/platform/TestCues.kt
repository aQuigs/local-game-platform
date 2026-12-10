package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation

/** Makes no sound, and tells a test what its player would have heard and felt. */
class TestCues : Cues {
    val heard = mutableListOf<Cue>()
    val felt = mutableListOf<Cue>()
    var isStandingBy = false
        private set

    override fun sound(cue: Cue) {
        heard += cue
    }

    override fun vibrate(cue: Cue) {
        felt += cue
    }

    override suspend fun standBy(): Nothing {
        isStandingBy = true
        try {
            awaitCancellation()
        } finally {
            isStandingBy = false
        }
    }
}
