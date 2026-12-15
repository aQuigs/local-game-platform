package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation

/** Makes no sound, and tells a test what its player would have heard and felt. */
class TestCues : Cues {
    val heard = mutableListOf<Heard>()
    val felt = mutableListOf<Cue>()

    /** Those of [felt] that are felt even with the game in sight. */
    val feltInSight = mutableListOf<Cue>()
    var calls = 0
        private set
    var isCalling = false
        private set
    val volumes = mutableListOf<Float>()
    var isStandingBy = false
        private set
    var isAwake = false
        private set

    override fun sound(heard: Heard, volume: Float) {
        this.heard += heard
        volumes += volume
    }

    override fun vibrate(cue: Cue, evenInSight: Boolean) {
        felt += cue
        if (evenInSight) {
            feltInSight += cue
        }
    }

    override fun call() {
        calls++
        isCalling = true
    }

    override fun callOff() {
        isCalling = false
    }

    override suspend fun standBy(): Nothing {
        isStandingBy = true
        try {
            awaitCancellation()
        } finally {
            isStandingBy = false
        }
    }

    override suspend fun stayAwake(wait: suspend () -> Unit) {
        isAwake = true
        try {
            wait()
        } finally {
            isAwake = false
        }
    }
}
