package com.sqftware.gamenight.platform

import kotlinx.coroutines.awaitCancellation

/** Makes no sound, and tells a test what its player would have heard and felt. */
class TestCues : Cues {
    val heard = mutableListOf<Heard>()
    val felt = mutableListOf<Cue>()

    /** Those of [felt] that are felt even with the game in sight. */
    val feltInSight = mutableListOf<Cue>()
    var calls = 0

    /** Whether the last call was to be heard or felt. */
    var isCallLoud = false
        private set
    var isCalling = false
        private set
    val volumes = mutableListOf<Float>()
    var isStandingBy = false
        private set
    var isAwake = false
        private set

    /** Each time a sound was kept going, or stopped at a volume of 0. */
    val kept = mutableListOf<Kept>()

    /** Each time some were to be ready first. */
    val readied = mutableListOf<List<Heard>>()

    data class Kept(val heard: Heard, val volume: Float, val pace: Float)

    override fun ready(all: List<Heard>) {
        readied += all
    }

    override fun sound(heard: Heard, volume: Float) {
        this.heard += heard
        volumes += volume
    }

    override fun keep(heard: Heard, volume: Float, pace: Float) {
        kept += Kept(heard, volume, pace)
    }

    override fun vibrate(cue: Cue, evenInSight: Boolean) {
        felt += cue
        if (evenInSight) {
            feltInSight += cue
        }
    }

    override fun call(isLoud: Boolean) {
        calls++
        isCallLoud = isLoud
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
